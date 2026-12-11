package bayes.domain.stats;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.market.Market;
import bayes.domain.stats.port.TypeStatCache;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 게이트 1의 "통계 조회 1초 이내" 중 조회 부분을 잰다 (PLAN-56 D3). 분류까지의 시간은 로컬 app-server 실행으로 따로 잰다. 실제 크기(7유형 x 3시장 x 4창 = 84행)의
 * type_stat에서, 시장 표본이 29건이라 ALL로 대체하는 가장 긴 경로를 잰다.
 */
@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-GATE-10")
class TypeStatLookupLatencyIntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(TypeStatLookupLatencyIntegrationTest.class);

    private static final List<String> MARKETS = List.of("KOSPI", "KOSDAQ", "ALL");
    private static final int[] WINDOWS = {0, 1, 5, 20};
    private static final int MARKET_SAMPLE = 29;
    private static final int ALL_SAMPLE = 100;
    private static final int WIN = 5;
    private static final int WARMUP = 50;
    private static final int ROUNDS = 500;
    private static final Duration LIMIT = Duration.ofSeconds(1);
    private static final String SUB = TypeStatRule.ALL_SUB_TYPES;

    private final TypeStatLookup lookup;
    private final TypeStatCache cache;
    private final StringRedisTemplate redis;
    private final JdbcTemplate jdbc;

    TypeStatLookupLatencyIntegrationTest(
            TypeStatLookup lookup,
            TypeStatCache cache,
            StringRedisTemplate redis,
            JdbcTemplate jdbc) {
        this.lookup = lookup;
        this.cache = cache;
        this.redis = redis;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 실제_크기의_통계를_넣는다() {
        지운다();
        for (DisclosureTypeCode type : 대상_유형()) {
            for (String market : MARKETS) {
                for (int win : WINDOWS) {
                    int sample = "ALL".equals(market) ? ALL_SAMPLE : MARKET_SAMPLE;
                    StatsRows.유형_통계(jdbc, type.name(), market, win, 0.01, sample);
                }
            }
        }
    }

    @AfterEach
    void 지운다() {
        StatsRows.비운다(jdbc);
        Set<String> keys = redis.keys("stat:*");
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    @Nested
    @DisplayName("캐시가 비어 있을 때")
    class Miss {

        @Test
        void 조회_p99가_1초_미만이다() {
            // given
            measure(true, WARMUP);

            // when
            long[] nanos = measure(true, ROUNDS);

            // then
            assertThat(p(nanos, 0.99)).isLessThan(LIMIT.toNanos());
            report("캐시 미적중", nanos);
        }
    }

    @Nested
    @DisplayName("캐시가 차 있을 때")
    class Hit {

        @Test
        void 조회_p99가_1초_미만이다() {
            // given
            measure(false, WARMUP);

            // when
            long[] nanos = measure(false, ROUNDS);

            // then
            assertThat(p(nanos, 0.99)).isLessThan(LIMIT.toNanos());
            report("캐시 적중", nanos);
        }
    }

    private long[] measure(boolean evictEachTime, int rounds) {
        List<DisclosureTypeCode> types = 대상_유형();
        long[] nanos = new long[rounds];
        for (int i = 0; i < rounds; i++) {
            if (evictEachTime) {
                cache.evictAll();
            }
            DisclosureTypeCode type = types.get(i % types.size());
            long start = System.nanoTime();
            var choice = lookup.find(type, SUB, Market.KOSDAQ, WIN);
            nanos[i] = System.nanoTime() - start;
            assertThat(choice).hasValueSatisfying(c -> assertThat(c.allMarketBasis()).isTrue());
        }
        return nanos;
    }

    private static List<DisclosureTypeCode> 대상_유형() {
        return Arrays.stream(DisclosureTypeCode.values()).filter(t -> t != DisclosureTypeCode.OTHER).toList();
    }

    private static long p(long[] nanos, double q) {
        long[] sorted = nanos.clone();
        Arrays.sort(sorted);
        return sorted[(int) Math.ceil(q * sorted.length) - 1];
    }

    private static void report(String label, long[] nanos) {
        log.info("GATE-10 {} 조회 {}회: p50 {} ms, p99 {} ms, 최대 {} ms", label, nanos.length,
                ms(p(nanos, 0.5)), ms(p(nanos, 0.99)), ms(Arrays.stream(nanos).max().orElse(0)));
    }

    private static String ms(long nanos) {
        return String.format("%.2f", nanos / 1_000_000.0);
    }
}
