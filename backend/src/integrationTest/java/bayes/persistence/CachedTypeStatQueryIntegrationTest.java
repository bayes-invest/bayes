package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.market.Market;
import bayes.domain.stats.StatChoice;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import bayes.domain.stats.TypeStatLookup;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-STAT-23")
class CachedTypeStatQueryIntegrationTest {

    private static final String KEY_PATTERN = "stat:*";
    private static final String KOSDAQ_KEY = "stat:v2:RIGHTS_ISSUE:-:KOSDAQ";
    private static final String SUB = "-";
    private static final Duration TTL = Duration.ofHours(24);
    private static final int CLOSED_PORT = 1;

    private final CachedTypeStatQuery query;
    private final TypeStatLookup lookup;
    private final StringRedisTemplate redis;
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    CachedTypeStatQueryIntegrationTest(
            CachedTypeStatQuery query,
            TypeStatLookup lookup,
            StringRedisTemplate redis,
            JdbcTemplate jdbc,
            NamedParameterJdbcTemplate namedJdbc) {
        this.query = query;
        this.lookup = lookup;
        this.redis = redis;
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    @BeforeEach
    @AfterEach
    void 통계와_캐시를_지운다() {
        StatsRows.비운다(jdbc);
        Set<String> keys = redis.keys(KEY_PATTERN);
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    @Nested
    @DisplayName("Redis가 정상일 때")
    class Available {

        @Test
        void 캐시가_없으면_DB의_그_키_행을_창_순서로_돌려주고_24시간_만료로_캐시한다() {
            // given
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 20, -0.03, 40);
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 5, -0.02, 50);
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "ALL", 5, -0.01, 120);
            StatsRows.유형_통계(jdbc, "CB_ISSUE", "KOSDAQ", 5, 0.01, 60);

            // when
            List<TypeStat> rows = query.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);

            // then
            assertSoftly(s -> {
                s.assertThat(rows).extracting(TypeStat::win).containsExactly(5, 20);
                s.assertThat(rows.getFirst())
                        .isEqualTo(new TypeStat(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ, 5, -0.02, 0.004, 0.55, 0.08,
                                2.1, 0.015, 0.006, 0.53, List.of(1, 2, 3, 4, 5, 6, 7, 8),
                                List.of(8, 7, 6, 5, 4, 3, 2, 1), 50, LocalDate.of(2021, 1, 4),
                                LocalDate.of(2025, 10, 31), true));
                s.assertThat(redis.hasKey(KOSDAQ_KEY)).isTrue();
                s.assertThat(redis.getExpire(KOSDAQ_KEY)).isBetween(TTL.toSeconds() - 5, TTL.toSeconds());
            });
        }

        @Test
        void 캐시가_있으면_DB가_바뀌어도_캐시한_값을_그대로_돌려준다() {
            // given
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 5, -0.02, 50);
            List<TypeStat> first = query.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);
            jdbc.update("UPDATE type_stat SET mean_car = 0.5, sample_n = 999");

            // when
            List<TypeStat> second = query.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);

            // then
            assertThat(second).isEqualTo(first);
        }

        @Test
        @Tag("REQ-STAT-42")
        void 새_필드가_없는_옛_캐시는_읽지_않는다() {
            // given
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 5, -0.02, 50);
            redis.opsForValue().set("stat:RIGHTS_ISSUE:-:KOSDAQ", "[]");

            // when
            List<TypeStat> rows = query.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);

            // then
            assertThat(rows).hasSize(1);
        }

        @Test
        void 행이_없는_키는_빈_목록을_돌려주고_빈_목록으로_캐시한다() {
            // given
            List<TypeStat> empty = query.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 5, -0.02, 50);

            // when
            List<TypeStat> again = query.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);

            // then
            assertSoftly(s -> {
                s.assertThat(empty).isEmpty();
                s.assertThat(again).isEmpty();
                s.assertThat(redis.hasKey(KOSDAQ_KEY)).isTrue();
            });
        }

        @Test
        void 캐시_값을_읽을_수_없으면_DB에서_읽고_캐시를_다시_쓴다() {
            // given
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 5, -0.02, 50);
            redis.opsForValue().set(KOSDAQ_KEY, "not-json");

            // when
            List<TypeStat> rows = query.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);

            // then
            assertSoftly(s -> {
                s.assertThat(rows).extracting(TypeStat::sampleN).containsExactly(50);
                s.assertThat(redis.opsForValue().get(KOSDAQ_KEY)).isNotEqualTo("not-json");
            });
        }
    }

    @Nested
    @DisplayName("Redis에 붙을 수 없을 때 (PLAN-54 D2)")
    class Unavailable {

        @Test
        void DB에서_읽어_돌려준다() {
            // given
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 5, -0.02, 50);
            LettuceConnectionFactory factory = new LettuceConnectionFactory(
                    new RedisStandaloneConfiguration("localhost", CLOSED_PORT),
                    LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(1)).build());
            factory.afterPropertiesSet();
            factory.start();
            CachedTypeStatQuery down = new CachedTypeStatQuery(namedJdbc, new StringRedisTemplate(factory));

            // when
            List<TypeStat> rows = down.find(RIGHTS_ISSUE, SUB, StatMarket.KOSDAQ);

            // then
            assertThat(rows).extracting(TypeStat::sampleN).containsExactly(50);
        }
    }

    @Nested
    @DisplayName("서버 컨텍스트의 TypeStatLookup으로 조회할 때")
    @Tag("REQ-STAT-24")
    class Lookup {

        @Test
        void 시장_표본이_29건이면_DB의_ALL_통계로_대체한다() {
            // given
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "KOSDAQ", 5, -0.02, 29);
            StatsRows.유형_통계(jdbc, "RIGHTS_ISSUE", "ALL", 5, -0.01, 100);

            // when
            Optional<StatChoice> choice = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, 5);

            // then
            assertSoftly(s -> {
                s.assertThat(choice).isPresent();
                s.assertThat(choice.get().allMarketBasis()).isTrue();
                s.assertThat(choice.get().stat().market()).isEqualTo(StatMarket.ALL);
                s.assertThat(choice.get().stat().sampleN()).isEqualTo(100);
            });
        }
    }
}
