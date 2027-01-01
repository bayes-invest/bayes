package bayes.app.batch.stats;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

// EventReturnJobIntegrationTest와 같은 설정이라 같은 테스트 컨텍스트를 쓴다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@TestPropertySource(properties = "stats-batch.chunk-size=2")
@Tag("REQ-STAT-22")
@Tag("REQ-STAT-29")
class TypeStatJobIntegrationTest {

    private static final String SELECT_STATS = "SELECT * FROM type_stat ORDER BY type_code, sub_type, market, win";
    // 배열 컬럼은 드라이버 객체끼리 같지 않아 글자로 바꿔 비교한다
    private static final String SELECT_STATS_AS_TEXT = "SELECT CAST(to_json(t) AS text) FROM type_stat t ORDER BY type_code, sub_type, market, win";
    private static final LocalDate FIRST_D0 = LocalDate.of(2025, 1, 2);
    private static final String STAT_KEY = "stat:v2:RIGHTS_ISSUE:-:ALL";

    private final JobOperator jobOperator;
    private final Job job;
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;

    TypeStatJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(StatsJobConfig.TYPE_STAT_JOB_NAME) Job job,
            JdbcTemplate jdbc,
            StringRedisTemplate redis) {
        this.jobOperator = jobOperator;
        this.job = job;
        this.jdbc = jdbc;
        this.redis = redis;
    }

    @BeforeEach
    void 이벤트_수익률_35건을_준비한다() {
        StatsRows.비운다(jdbc);
        for (int i = 0; i < 35; i++) {
            String rceptNo = String.format("2025%010d", i + 1);
            LocalDate d0 = FIRST_D0.plusDays(i);
            StatsRows.공시(jdbc, rceptNo, String.format("%06d", i + 1), i < 30 ? "RIGHTS_ISSUE" : "CB_ISSUE",
                    d0.minusDays(1), false, d0);
            StatsRows.이벤트_수익률(jdbc, rceptNo, d0, i % 3 == 0 ? "KOSDAQ" : "KOSPI", 0.002 * (i - 10), 0.001 * i,
                    -0.001 * i, null, null, true);
        }
    }

    @AfterEach
    void 비운다() {
        StatsRows.비운다(jdbc);
        redis.delete(STAT_KEY);
    }

    private JobExecution 실행한다() throws Exception {
        return jobOperator.start(job, new JobParametersBuilder().addString(StatsJobParameters.PARAM_DATE, "2025-12-31")
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters());
    }

    @Test
    void 유형_시장_창별로_집계하고_다시_실행해도_행과_값이_같다() throws Exception {
        // given
        JobExecution first = 실행한다();
        List<Map<String, Object>> rows = jdbc.queryForList(SELECT_STATS);
        List<String> firstValues = jdbc.queryForList(SELECT_STATS_AS_TEXT, String.class);

        // when
        JobExecution second = 실행한다();

        // then
        assertSoftly(s -> {
            s.assertThat(first.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            s.assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            // 두 유형 × (KOSPI, KOSDAQ, ALL) × 창 0, 1, 5. 창 20은 값이 없다
            s.assertThat(rows).hasSize(18);
            s.assertThat(jdbc.queryForList(SELECT_STATS_AS_TEXT, String.class)).isEqualTo(firstValues);
            s.assertThat(rows)
                    .filteredOn(row -> "RIGHTS_ISSUE".equals(row.get("type_code")) && "ALL".equals(row.get("market")))
                    .extracting(row -> row.get("sample_n"), row -> row.get("visible"))
                    .containsOnly(org.assertj.core.groups.Tuple.tuple(30, true));
            s.assertThat(rows)
                    .filteredOn(row -> "CB_ISSUE".equals(row.get("type_code")))
                    .extracting(row -> row.get("visible"))
                    .containsOnly(false);
        });
    }

    @Test
    @Tag("REQ-STAT-25")
    void 집계가_끝나면_통계_캐시를_지운다() throws Exception {
        // given
        redis.opsForValue().set(STAT_KEY, "[]");

        // when
        JobExecution execution = 실행한다();

        // then
        assertSoftly(s -> {
            s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            s.assertThat(redis.hasKey(STAT_KEY)).isFalse();
        });
    }
}
