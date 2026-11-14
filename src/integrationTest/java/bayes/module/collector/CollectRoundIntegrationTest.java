package bayes.module.collector;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.port.DisclosureSource;
import bayes.domain.event.DisclosureCollectedEvent;
import bayes.module.collector.dto.CollectResult;
import bayes.module.collector.scheduler.CollectorPollScheduler;
import bayes.module.collector.service.CollectRoundService;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import({StoppedPollingConfig.class, CollectRoundIntegrationTest.Probes.class})
class CollectRoundIntegrationTest {

    private static final String LIST_PATH = "/api/list.json";

    // ok-page1.json: 2026-11-13 1페이지 100행, 그중 코스피와 코스닥 75행
    private static final int LISTED_ROWS = 75;

    // JUnit 확장은 @Nested 클래스마다 다른 포트로 다시 띄워, 캐시된 컨텍스트의 주소와 어긋난다. 한 번만 띄운다
    private static final WireMockServer dart = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        dart.start();
    }

    private final CollectRoundService collectRoundService;
    private final CollectorPollScheduler scheduler;
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;
    private final Probes probes;

    CollectRoundIntegrationTest(
            CollectRoundService collectRoundService,
            CollectorPollScheduler scheduler,
            JdbcTemplate jdbc,
            StringRedisTemplate redis,
            Probes probes) {
        this.collectRoundService = collectRoundService;
        this.scheduler = scheduler;
        this.jdbc = jdbc;
        this.redis = redis;
        this.probes = probes;
    }

    @DynamicPropertySource
    static void DART_주소를_WireMock으로(DynamicPropertyRegistry registry) {
        registry.add("client.dart.base-url", dart::baseUrl);
    }

    @BeforeEach
    void 저장소와_DART_응답을_준비한다() throws IOException {
        jdbc.update("DELETE FROM disclosure");
        // 잠금 행은 지우지 않고 만료만 시킨다. ShedLock은 한 번 본 잠금 행이 있다고 기억해 이후 UPDATE만 하므로,
        // 행을 지우면 다음 회차가 잠금을 얻지 못한다 (운영에서는 행을 지우지 않는다)
        jdbc.update("UPDATE shedlock SET lock_until = now() - interval '1 second'");
        redis.delete(redis.keys("collector:seen:*"));
        probes.clear();

        dart.resetAll();
        dart.stubFor(get(urlPathEqualTo(LIST_PATH)).willReturn(json(녹화("no-data-013.json"))));
        dart.stubFor(get(urlPathEqualTo(LIST_PATH)).withQueryParam("page_no", equalTo("1"))
                .willReturn(json(녹화("ok-page1.json"))));
    }

    private static String 녹화(String fileName) throws IOException {
        return new ClassPathResource("dart/list/" + fileName).getContentAsString(StandardCharsets.UTF_8);
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder json(String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(body);
    }

    private int 저장된_공시_수() {
        return jdbc.queryForObject("SELECT count(*) FROM disclosure", Integer.class);
    }

    @Nested
    @DisplayName("회차를 거듭할 때")
    @Tag("REQ-COL-14")
    @Tag("REQ-COL-13")
    class Repeat {

        @Test
        void 같은_목록으로_두_번_돌아도_상장사_공시를_한_번씩만_저장하고_이벤트도_한_번씩이다() {
            // when
            CollectResult first = collectRoundService.collectRound();
            CollectResult second = collectRoundService.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(first.registered()).isEqualTo(LISTED_ROWS);
                s.assertThat(second.registered()).isZero();
                s.assertThat(저장된_공시_수()).isEqualTo(LISTED_ROWS);
                s.assertThat(probes.events).hasSize(LISTED_ROWS).doesNotHaveDuplicates();
            });
        }

        @Test
        void 두_회차가_동시에_돌아도_공시마다_이벤트는_한_번이다() throws Exception {
            // given
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch start = new CountDownLatch(1);

            // when
            List<Future<CollectResult>> results = List.of(
                    pool.submit(() -> {
                        start.await();
                        return collectRoundService.collectRound();
                    }),
                    pool.submit(() -> {
                        start.await();
                        return collectRoundService.collectRound();
                    }));
            start.countDown();
            int registered = 0;
            for (Future<CollectResult> result : results) {
                registered += result.get(30, TimeUnit.SECONDS).registered();
            }
            pool.shutdown();

            // then
            int total = registered;
            assertSoftly(s -> {
                s.assertThat(total).isEqualTo(LISTED_ROWS);
                s.assertThat(저장된_공시_수()).isEqualTo(LISTED_ROWS);
                s.assertThat(probes.events).hasSize(LISTED_ROWS).doesNotHaveDuplicates();
            });
        }
    }

    @Nested
    @DisplayName("트랜잭션 경계는")
    @Tag("REQ-COL-15")
    @Tag("REQ-BASE-44")
    class TransactionBoundary {

        @Test
        void DART_호출은_트랜잭션_밖이고_이벤트_발행은_저장과_같은_트랜잭션_안이다() {
            // when
            collectRoundService.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(probes.fetchInTransaction).isNotEmpty().containsOnly(false);
                s.assertThat(probes.publishInTransaction).hasSize(LISTED_ROWS).containsOnly(true);
            });
        }
    }

    @Nested
    @DisplayName("잠금이 걸려 있을 때")
    @Tag("REQ-COL-17")
    class Lock {

        @Test
        void 다른_인스턴스가_잠금을_쥐고_있으면_회차를_돌지_않는다() {
            // given
            jdbc.update("""
                    INSERT INTO shedlock (name, lock_until, locked_at, locked_by)
                    VALUES ('collector-poll', now() + interval '1 hour', now(), 'other-instance')
                    ON CONFLICT (name) DO UPDATE SET lock_until = EXCLUDED.lock_until, locked_by = EXCLUDED.locked_by
                    """);

            // when
            scheduler.pollOnce();

            // then
            assertSoftly(s -> {
                s.assertThat(dart.findAll(getRequestedFor(urlPathEqualTo(LIST_PATH)))).isEmpty();
                s.assertThat(저장된_공시_수()).isZero();
            });
        }

        @Test
        void 잠금이_없으면_회차를_돌고_다음_회차_전까지_잠금을_남긴다() {
            // when
            scheduler.pollOnce();

            // then
            assertSoftly(s -> {
                s.assertThat(저장된_공시_수()).isEqualTo(LISTED_ROWS);
                s.assertThat(jdbc.queryForObject("""
                        SELECT lock_until > now() AND lock_until <= now() + interval '30 minutes'
                        FROM shedlock WHERE name = 'collector-poll'
                        """, Boolean.class)).isTrue();
            });
        }

        @Test
        @Tag("REQ-COL-17")
        void 회차가_끝난_직후_다른_인스턴스가_다시_불러도_같은_주기에는_돌지_않는다() {
            // given
            scheduler.pollOnce();
            int callsAfterFirst = dart.findAll(getRequestedFor(urlPathEqualTo(LIST_PATH))).size();

            // when
            scheduler.pollOnce();

            // then
            assertThat(dart.findAll(getRequestedFor(urlPathEqualTo(LIST_PATH)))).hasSize(callsAfterFirst);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {

        private final Queue<String> events = new ConcurrentLinkedQueue<>();
        private final Queue<Boolean> publishInTransaction = new ConcurrentLinkedQueue<>();
        private final Queue<Boolean> fetchInTransaction = new ConcurrentLinkedQueue<>();

        void clear() {
            events.clear();
            publishInTransaction.clear();
            fetchInTransaction.clear();
        }

        @EventListener
        void on(DisclosureCollectedEvent event) {
            events.add(event.rceptNo());
            publishInTransaction.add(TransactionSynchronizationManager.isActualTransactionActive());
        }

        @Bean
        @Primary
        DisclosureSource transactionProbingSource(@Qualifier("dartDisclosureSource") DisclosureSource dart) {
            return new DisclosureSource() {

                @Override
                public DisclosurePage fetchPage(LocalDate date, int pageNo) {
                    fetchInTransaction.add(TransactionSynchronizationManager.isActualTransactionActive());
                    return dart.fetchPage(date, pageNo);
                }
            };
        }
    }
}
