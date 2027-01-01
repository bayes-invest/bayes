package bayes.module.classifier;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.StubDocumentConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.port.DisclosureClassificationRepository;
import bayes.domain.event.DisclosureClassifiedEvent;
import bayes.domain.event.DisclosureCollectedEvent;
import bayes.fixture.DisclosureFixtureSaver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import({StoppedPollingConfig.class, StubDocumentConfig.class, DisclosureFixtureSaver.class,
        DisclosureClassifyFlowIntegrationTest.Probes.class})
class DisclosureClassifyFlowIntegrationTest {

    private static final String RCEPT_NO = "20261116800001";
    private static final Duration WAIT = Duration.ofSeconds(5);
    private static final Duration QUIET = Duration.ofMillis(800);

    private final DisclosureClassificationRepository disclosures;
    private final DisclosureFixtureSaver saver;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;
    private final Probes probes;

    DisclosureClassifyFlowIntegrationTest(
            DisclosureClassificationRepository disclosures,
            DisclosureFixtureSaver saver,
            ApplicationEventPublisher events,
            TransactionTemplate tx,
            JdbcTemplate jdbc,
            Probes probes) {
        this.disclosures = disclosures;
        this.saver = saver;
        this.events = events;
        this.tx = tx;
        this.jdbc = jdbc;
        this.probes = probes;
    }

    @BeforeEach
    void 공시_원장과_탐침을_비운다() {
        jdbc.update("DELETE FROM disclosure");
        probes.events.clear();
        probes.threads.clear();
    }

    private ProcessingStage 단계() {
        return disclosures.findByRceptNo(RCEPT_NO).orElseThrow().getProcessingStage();
    }

    private static boolean 기다린다(BooleanSupplier condition, Duration timeout) throws InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(50);
        }
        return condition.getAsBoolean();
    }

    @Nested
    @DisplayName("수집 트랜잭션이 커밋되면")
    @Tag("REQ-BASE-40")
    class AfterCommit {

        @Test
        void 다른_스레드에서_분류되어_CLASSIFIED가_되고_분류_이벤트가_한_번_나간다() throws Exception {
            // given
            Thread caller = Thread.currentThread();

            // when
            tx.executeWithoutResult(status -> {
                saver.수집(RCEPT_NO, "주요사항보고서(유상증자결정)");
                events.publishEvent(new DisclosureCollectedEvent(RCEPT_NO));
            });

            // then
            assertThat(기다린다(() -> !probes.events.isEmpty(), WAIT)).isTrue();
            assertSoftly(s -> {
                s.assertThat(단계()).isEqualTo(ProcessingStage.CLASSIFIED);
                s.assertThat(disclosures.findByRceptNo(RCEPT_NO).orElseThrow().getTypeCode())
                        .isEqualTo(DisclosureTypeCode.RIGHTS_ISSUE);
                s.assertThat(probes.events).containsExactly(new DisclosureClassifiedEvent(RCEPT_NO, true));
                s.assertThat(probes.threads).doesNotContain(caller).allMatch(Thread::isVirtual);
            });
        }

        @Test
        @Tag("REQ-CLS-35")
        void 정정_공시는_알리지_않는_분류_이벤트가_나간다() throws Exception {
            // when
            tx.executeWithoutResult(status -> {
                saver.수집(RCEPT_NO, "[기재정정]주요사항보고서(유상증자결정)");
                events.publishEvent(new DisclosureCollectedEvent(RCEPT_NO));
            });

            // then
            assertThat(기다린다(() -> !probes.events.isEmpty(), WAIT)).isTrue();
            assertThat(probes.events).containsExactly(new DisclosureClassifiedEvent(RCEPT_NO, false));
        }
    }

    @Nested
    @DisplayName("커밋되지 않으면")
    @Tag("REQ-BASE-41")
    class NotCommitted {

        @Test
        void 트랜잭션이_롤백되면_분류하지_않는다() throws Exception {
            // given
            saver.수집(RCEPT_NO, "주요사항보고서(유상증자결정)");

            // when
            tx.executeWithoutResult(status -> {
                events.publishEvent(new DisclosureCollectedEvent(RCEPT_NO));
                status.setRollbackOnly();
            });

            // then
            assertThat(기다린다(() -> !probes.events.isEmpty(), QUIET)).isFalse();
            assertThat(단계()).isEqualTo(ProcessingStage.COLLECTED);
        }

        @Test
        void 트랜잭션_밖에서_발행하면_분류하지_않는다() throws Exception {
            // given
            saver.수집(RCEPT_NO, "주요사항보고서(유상증자결정)");

            // when
            events.publishEvent(new DisclosureCollectedEvent(RCEPT_NO));

            // then
            assertThat(기다린다(() -> !probes.events.isEmpty(), QUIET)).isFalse();
            assertThat(단계()).isEqualTo(ProcessingStage.COLLECTED);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {

        private final Queue<DisclosureClassifiedEvent> events = new ConcurrentLinkedQueue<>();
        private final Queue<Thread> threads = new ConcurrentLinkedQueue<>();

        @EventListener
        void on(DisclosureClassifiedEvent event) {
            threads.add(Thread.currentThread());
            events.add(event);
        }
    }
}
