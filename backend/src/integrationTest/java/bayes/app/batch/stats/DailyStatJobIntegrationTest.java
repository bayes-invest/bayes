package bayes.app.batch.stats;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.app.batch.PublicDataStub;
import bayes.app.batch.price.PriceJobConfig;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.UUID;

import static bayes.app.batch.PublicDataStub.Api.KOSDAQ_INDEX;
import static bayes.app.batch.PublicDataStub.Api.KOSDAQ_STOCKS;
import static bayes.app.batch.PublicDataStub.Api.KOSPI_INDEX;
import static bayes.app.batch.PublicDataStub.Api.KOSPI_STOCKS;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 기준일 2025-01-02. 테스트 응답(src/test/resources/publicdata/README.md)으로 가격 스텝이 돈다. 2024-12-30에 접수한 백필 공시의 D0는 2025-01-02다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@TestPropertySource(properties = {"client.public-data.rate-limit.limit-for-period=100",
        "client.public-data.retry.max-attempts=1"})
@Tag("REQ-STAT-27")
class DailyStatJobIntegrationTest {

    private static final String DATE = "2025-01-02";
    private static final String BAS_DT = "20250102";
    private static final String RCEPT_NO = "20241230000001";

    private final JobOperator jobOperator;
    private final Job job;
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;

    DailyStatJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(StatsJobConfig.DAILY_JOB_NAME) Job job,
            JdbcTemplate jdbc,
            StringRedisTemplate redis) {
        this.jobOperator = jobOperator;
        this.job = job;
        this.jdbc = jdbc;
        this.redis = redis;
    }

    @DynamicPropertySource
    static void 포털_주소를_WireMock으로(DynamicPropertyRegistry registry) {
        registry.add("client.public-data.base-url", PublicDataStub::baseUrl);
    }

    @BeforeEach
    void 공시와_포털_응답을_준비한다() {
        StatsRows.비운다(jdbc);
        redis.delete(redis.keys("quota:public_data:*"));
        StatsRows.공시(jdbc, RCEPT_NO, "005930", "RIGHTS_ISSUE", LocalDate.of(2024, 12, 30), false, null);
        PublicDataStub.reset();
        PublicDataStub.녹화(KOSPI_INDEX, BAS_DT, "index/kospi-20250102.json");
        PublicDataStub.녹화(KOSDAQ_INDEX, BAS_DT, "index/kosdaq-20250102.json");
        PublicDataStub.녹화(KOSPI_STOCKS, BAS_DT, "stock/kospi-20250102-normal.json");
        PublicDataStub.녹화(KOSDAQ_STOCKS, BAS_DT, "stock/kosdaq-20250102-normal.json");
    }

    @AfterEach
    void 비운다() {
        jdbc.execute("ALTER TABLE IF EXISTS type_stat_renamed RENAME TO type_stat");
        StatsRows.비운다(jdbc);
    }

    private static JobParameters 파라미터() {
        return new JobParametersBuilder().addString(StatsJobParameters.PARAM_DATE, DATE)
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters();
    }

    private static java.util.List<String> 스텝(JobExecution execution) {
        return execution.getStepExecutions().stream().map(StepExecution::getStepName).toList();
    }

    @Test
    void 가격_적재부터_유형_통계까지_차례로_돈다() throws Exception {
        // when
        JobExecution execution = jobOperator.start(job, 파라미터());

        // then
        assertSoftly(s -> {
            s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            s.assertThat(스텝(execution))
                    .containsExactly(PriceJobConfig.DAILY_STEP_NAME,
                            StatsJobConfig.EVENT_DAY_STEP_NAME, StatsJobConfig.EVENT_RETURN_STEP_NAME,
                            StatsJobConfig.TYPE_STAT_STEP_NAME);
            s.assertThat(jdbc.queryForObject("SELECT d0 FROM disclosure WHERE rcept_no = ?", LocalDate.class, RCEPT_NO))
                    .isEqualTo(LocalDate.of(2025, 1, 2));
            // 달력이 하루뿐이라 추정 구간이 없다
            s.assertThat(jdbc.queryForObject("SELECT excluded_reason FROM event_return WHERE rcept_no = ?",
                    String.class, RCEPT_NO)).isEqualTo("NO_ESTIMATION");
        });
    }

    @Test
    void 가격_적재가_실패하면_뒤_스텝은_돌지_않는다() throws Exception {
        // given
        PublicDataStub.응답(KOSPI_STOCKS, BAS_DT, aResponse().withStatus(401)
                .withHeader("Content-Type", "application/json")
                .withBody(PublicDataStub.read("error/401-no-key.json")));

        // when
        JobExecution execution = jobOperator.start(job, 파라미터());

        // then
        assertSoftly(s -> {
            s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
            s.assertThat(스텝(execution)).containsExactly(PriceJobConfig.DAILY_STEP_NAME);
            s.assertThat(jdbc.queryForObject("SELECT d0 FROM disclosure WHERE rcept_no = ?", LocalDate.class, RCEPT_NO))
                    .isNull();
            s.assertThat(jdbc.queryForObject("SELECT count(*) FROM event_return", Integer.class)).isZero();
        });
    }

    @Test
    void 뒤_스텝이_실패한_뒤_같은_파라미터로_다시_돌리면_실패한_스텝부터_이어간다() throws Exception {
        // given: 유형 통계 테이블이 없어 마지막 스텝이 실패한다
        JobParameters parameters = 파라미터();
        jdbc.execute("ALTER TABLE type_stat RENAME TO type_stat_renamed");
        JobExecution failed = jobOperator.start(job, parameters);
        jdbc.execute("ALTER TABLE type_stat_renamed RENAME TO type_stat");
        int callsBefore = PublicDataStub.요청().size();

        // when
        JobExecution restarted = jobOperator.start(job, parameters);

        // then
        assertSoftly(s -> {
            s.assertThat(failed.getStatus()).isEqualTo(BatchStatus.FAILED);
            s.assertThat(failed.getStepExecutions())
                    .extracting(StepExecution::getStepName, StepExecution::getStatus)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(PriceJobConfig.DAILY_STEP_NAME,
                                    BatchStatus.COMPLETED),
                            org.assertj.core.groups.Tuple.tuple(StatsJobConfig.EVENT_DAY_STEP_NAME,
                                    BatchStatus.COMPLETED),
                            org.assertj.core.groups.Tuple.tuple(StatsJobConfig.EVENT_RETURN_STEP_NAME,
                                    BatchStatus.COMPLETED),
                            org.assertj.core.groups.Tuple.tuple(StatsJobConfig.TYPE_STAT_STEP_NAME,
                                    BatchStatus.FAILED));
            s.assertThat(restarted.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            s.assertThat(스텝(restarted)).containsExactly(StatsJobConfig.TYPE_STAT_STEP_NAME);
            s.assertThat(PublicDataStub.요청()).hasSize(callsBefore);
        });
    }
}
