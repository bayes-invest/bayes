package bayes.app.batch.price;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.app.batch.PublicDataStub;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import static bayes.app.batch.PublicDataStub.Api.KOSDAQ_INDEX;
import static bayes.app.batch.PublicDataStub.Api.KOSDAQ_STOCKS;
import static bayes.app.batch.PublicDataStub.Api.KOSPI_INDEX;
import static bayes.app.batch.PublicDataStub.Api.KOSPI_STOCKS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 2025-09-09(화) ~ 09-10(수). 이화전기(024810)는 09-09가 정리매매 마지막 날이고 09-10 응답에는 없다 (REQ-DATA-06).
// 테스트 응답: 유가 005930, 코스닥 09-09 024810 / 09-10 060310, 지수 코스피와 코스닥. 거래일 하루에 포털을 4번 부른다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Import(PriceBackfillJobIntegrationTest.Probes.class)
@TestPropertySource(properties = "client.public-data.rate-limit.limit-for-period=100")
@Tag("REQ-STAT-34")
class PriceBackfillJobIntegrationTest {

    private static final String QUOTA_KEYS = "quota:public_data:*";
    private static final int CALLS_PER_DAY = 4;

    private final JobOperator jobOperator;
    private final Job priceBackfillJob;
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;
    private final Probes probes;

    PriceBackfillJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(PriceJobConfig.BACKFILL_JOB_NAME) Job priceBackfillJob,
            JdbcTemplate jdbc,
            StringRedisTemplate redis,
            Probes probes) {
        this.jobOperator = jobOperator;
        this.priceBackfillJob = priceBackfillJob;
        this.jdbc = jdbc;
        this.redis = redis;
        this.probes = probes;
    }

    @DynamicPropertySource
    static void 포털_주소를_WireMock으로(DynamicPropertyRegistry registry) {
        registry.add("client.public-data.base-url", PublicDataStub::baseUrl);
    }

    @BeforeEach
    void 가격_테이블과_포털_응답을_준비한다() {
        jdbc.update("DELETE FROM daily_price");
        jdbc.update("DELETE FROM market_index");
        호출_수를_비운다();
        probes.alerts.clear();
        PublicDataStub.reset();
        for (String day : List.of("20250909", "20250910")) {
            PublicDataStub.녹화(KOSPI_INDEX, day, "index/kospi-" + day + ".json");
            PublicDataStub.녹화(KOSDAQ_INDEX, day, "index/kosdaq-" + day + ".json");
            PublicDataStub.녹화(KOSPI_STOCKS, day, "stock/kospi-" + day + "-normal.json");
        }
        PublicDataStub.녹화(KOSDAQ_STOCKS, "20250909", "stock/kosdaq-20250909-delisting-last-day.json");
        PublicDataStub.녹화(KOSDAQ_STOCKS, "20250910", "stock/kosdaq-20250910-after-delisting.json");
    }

    private void 호출_수를_비운다() {
        redis.delete(redis.keys(QUOTA_KEYS));
    }

    private static JobParameters 이틀치() {
        return new JobParametersBuilder().addString("from", "2025-09-09")
                .addString("to", "2025-09-10")
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters();
    }

    private JobExecution 실행한다(JobParameters parameters) throws Exception {
        return jobOperator.start(priceBackfillJob, parameters);
    }

    private List<String> 적재된_종목과_날짜() {
        return jdbc.queryForList(
                "SELECT stock_code || ' ' || trade_date FROM daily_price ORDER BY stock_code, trade_date",
                String.class);
    }

    @Nested
    @DisplayName("기간을 적재하면")
    class Load {

        @Test
        @Tag("REQ-DATA-12")
        void 상장폐지_종목도_폐지_전_날짜의_시세가_들어간다() throws Exception {
            // when
            JobExecution execution = 실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(적재된_종목과_날짜())
                        .containsExactly("005930 2025-09-09", "005930 2025-09-10",
                                "024810 2025-09-09", "060310 2025-09-10");
                s.assertThat(jdbc.queryForList("SELECT trade_date::text FROM market_index WHERE index_code = 'KOSPI' "
                        + "ORDER BY trade_date", String.class)).containsExactly("2025-09-09", "2025-09-10");
            });
        }

        @Test
        @Tag("REQ-STAT-29")
        void 같은_기간을_새로_한_번_더_적재해도_행과_값이_같다() throws Exception {
            // given
            실행한다(이틀치());
            var first = jdbc.queryForList("SELECT * FROM daily_price ORDER BY stock_code, trade_date");

            // when
            실행한다(이틀치());

            // then
            assertThat(jdbc.queryForList("SELECT * FROM daily_price ORDER BY stock_code, trade_date"))
                    .containsExactlyElementsOf(first);
        }

        @Test
        @Tag("REQ-STAT-30")
        void 기간이_틀리면_실행하지_않고_거절한다() {
            // when
            Throwable thrown = catchThrowable(() -> 실행한다(new JobParametersBuilder().addString("from", "2020-01-01")
                    .addString("to", "2025-09-10")
                    .toJobParameters()));

            // then
            assertSoftly(s -> {
                s.assertThat(thrown).isInstanceOf(InvalidJobParametersException.class);
                s.assertThat(PublicDataStub.요청()).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("하루 호출 상한이 하루치뿐이면")
    @TestPropertySource(properties = "client.public-data.daily-limit=" + CALLS_PER_DAY)
    @Tag("REQ-STAT-38")
    class DailyLimit {

        @Test
        void 첫날만_적재하고_멈춘_뒤_관리자에게_알린다() throws Exception {
            // when
            JobExecution execution = 실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.STOPPED);
                s.assertThat(적재된_종목과_날짜()).containsExactly("005930 2025-09-09", "024810 2025-09-09");
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ")
                                .contains("호출 한도")
                                .contains("date=2025-09-10"));
            });
        }

        @Test
        void 상한이_풀린_뒤_같은_파라미터로_다시_실행하면_남은_날부터_이어서_끝낸다() throws Exception {
            // given
            JobParameters parameters = 이틀치();
            실행한다(parameters);
            호출_수를_비운다();

            // when
            JobExecution resumed = 실행한다(parameters);

            // then
            assertSoftly(s -> {
                s.assertThat(resumed.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(적재된_종목과_날짜())
                        .containsExactly("005930 2025-09-09", "005930 2025-09-10",
                                "024810 2025-09-09", "060310 2025-09-10");
                s.assertThat(PublicDataStub.요청())
                        .hasSize(CALLS_PER_DAY * 2)
                        .filteredOn(request -> request.endsWith("20250909"))
                        .hasSize(CALLS_PER_DAY);
            });
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {

        private final Queue<String> alerts = new ConcurrentLinkedQueue<>();

        @Bean
        @Primary
        AdminAlert recordingAdminAlert() {
            return (AlertLevel level, String title, String detail) -> alerts.add(level + " " + title + " " + detail);
        }
    }
}
