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
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import static bayes.app.batch.PublicDataStub.Api.KOSDAQ_INDEX;
import static bayes.app.batch.PublicDataStub.Api.KOSDAQ_STOCKS;
import static bayes.app.batch.PublicDataStub.Api.KOSPI_INDEX;
import static bayes.app.batch.PublicDataStub.Api.KOSPI_STOCKS;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 기준일 2025-01-02(목). 최근 평일 10개는 2024-12-20부터 2025-01-02까지다(12-25 성탄절, 01-01 신정 포함).
// 2025-01-02만 테스트 응답이 있고(유가 095570, 005930 / 코스닥 060310, 024810 / 지수 코스피 2512.37, 코스닥 712.48),
// 나머지 날은 비거래일 응답(0건)이다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Import(DailyPriceJobIntegrationTest.Probes.class)
@TestPropertySource(properties = "client.public-data.rate-limit.limit-for-period=100")
@Tag("REQ-STAT-26")
class DailyPriceJobIntegrationTest {

    private static final String DATE = "2025-01-02";
    private static final String BAS_DT = "20250102";
    private static final String QUOTA_KEYS = "quota:public_data:*";

    private final JobOperator jobOperator;
    private final Job dailyPriceJob;
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;
    private final Probes probes;

    DailyPriceJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(PriceJobConfig.DAILY_JOB_NAME) Job dailyPriceJob,
            JdbcTemplate jdbc,
            StringRedisTemplate redis,
            Probes probes) {
        this.jobOperator = jobOperator;
        this.dailyPriceJob = dailyPriceJob;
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
        redis.delete(redis.keys(QUOTA_KEYS));
        probes.alerts.clear();
        PublicDataStub.reset();
        PublicDataStub.녹화(KOSPI_INDEX, BAS_DT, "index/kospi-20250102.json");
        PublicDataStub.녹화(KOSDAQ_INDEX, BAS_DT, "index/kosdaq-20250102.json");
        PublicDataStub.녹화(KOSPI_STOCKS, BAS_DT, "stock/kospi-20250102-normal.json");
        PublicDataStub.녹화(KOSDAQ_STOCKS, BAS_DT, "stock/kosdaq-20250102-normal.json");
    }

    private JobExecution 실행한다() throws Exception {
        return jobOperator.start(dailyPriceJob, new JobParametersBuilder().addString("date", DATE)
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters());
    }

    private List<Map<String, Object>> 시세() {
        return jdbc.queryForList(
                "SELECT stock_code, trade_date, market, close, change, volume FROM daily_price ORDER BY stock_code, trade_date");
    }

    private List<Map<String, Object>> 지수() {
        return jdbc
                .queryForList("SELECT index_code, trade_date, close FROM market_index ORDER BY index_code, trade_date");
    }

    @Nested
    @DisplayName("기준일로 실행하면")
    class Load {

        @Test
        void 거래일의_유가_코스닥_시세와_지수를_적재한다() throws Exception {
            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(시세())
                        .extracting(row -> row.get("stock_code"), row -> row.get("market"),
                                row -> row.get("close").toString(), row -> row.get("change").toString(),
                                row -> row.get("volume"))
                        .containsExactly(
                                org.assertj.core.groups.Tuple.tuple("005930", "KOSPI", "61700.00", "-300.00",
                                        14205330L),
                                org.assertj.core.groups.Tuple.tuple("024810", "KOSDAQ", "742.00", "0.00", 0L),
                                org.assertj.core.groups.Tuple.tuple("060310", "KOSDAQ", "2135.00", "45.00", 186420L),
                                org.assertj.core.groups.Tuple.tuple("095570", "KOSPI", "5180.00", "20.00", 312580L));
                s.assertThat(지수())
                        .extracting(row -> row.get("index_code"), row -> row.get("close").toString())
                        .containsExactly(org.assertj.core.groups.Tuple.tuple("KOSDAQ", "712.48"),
                                org.assertj.core.groups.Tuple.tuple("KOSPI", "2512.37"));
                s.assertThat(probes.alerts).isEmpty();
            });
        }

        @Test
        void 기준일을_끝으로_최근_평일_10개를_묻고_비거래일은_코스피_지수만_묻는다() throws Exception {
            // when
            실행한다();

            // then
            assertThat(PublicDataStub.요청()).containsExactly(
                    KOSPI_INDEX + " 20241220",
                    KOSPI_INDEX + " 20241223",
                    KOSPI_INDEX + " 20241224",
                    KOSPI_INDEX + " 20241225",
                    KOSPI_INDEX + " 20241226",
                    KOSPI_INDEX + " 20241227",
                    KOSPI_INDEX + " 20241230",
                    KOSPI_INDEX + " 20241231",
                    KOSPI_INDEX + " 20250101",
                    KOSPI_INDEX + " " + BAS_DT,
                    KOSDAQ_INDEX + " " + BAS_DT,
                    KOSPI_STOCKS + " " + BAS_DT,
                    KOSDAQ_STOCKS + " " + BAS_DT);
        }

        @Test
        @Tag("REQ-DB-10")
        void 유가_코스닥과_두_지수_말고는_부르지_않는다() throws Exception {
            // when
            실행한다();

            // then
            assertThat(PublicDataStub.요청()).noneMatch(request -> request.startsWith("UNKNOWN"));
        }

        @Test
        @Tag("REQ-STAT-29")
        void 같은_기준일로_두_번_실행해도_행과_값이_같다() throws Exception {
            // given
            실행한다();
            List<Map<String, Object>> firstPrices = 시세();
            List<Map<String, Object>> firstIndexes = 지수();

            // when
            JobExecution second = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(시세()).containsExactlyElementsOf(firstPrices);
                s.assertThat(지수()).containsExactlyElementsOf(firstIndexes);
            });
        }

        @Test
        @Tag("REQ-STAT-29")
        void 이미_있던_행은_새_응답_값으로_덮어쓴다() throws Exception {
            // given
            jdbc.update("""
                    INSERT INTO daily_price (stock_code, trade_date, market, close, change, volume)
                    VALUES ('005930', DATE '2025-01-02', 'KOSDAQ', 1, 1, 1)
                    """);

            // when
            실행한다();

            // then
            assertThat(jdbc.queryForMap(
                    "SELECT market, close FROM daily_price WHERE stock_code = '005930' AND trade_date = DATE '2025-01-02'"))
                    .containsEntry("market", "KOSPI")
                    .hasEntrySatisfying("close", close -> assertThat(close.toString()).isEqualTo("61700.00"));
        }
    }

    @Nested
    @DisplayName("문제가 생기면")
    @Tag("REQ-STAT-28")
    class Problems {

        @Test
        void 형식이_틀린_행은_건너뛰고_잡이_끝날_때_건너뛴_수를_한_번_알린다() throws Exception {
            // given: 테스트 응답의 060310 종가만 숫자가 아닌 값으로 바꾼 합성 응답
            PublicDataStub.응답(KOSDAQ_STOCKS, BAS_DT,
                    PublicDataStub.json(PublicDataStub.read("stock/kosdaq-20250102-normal.json")
                            .replace("\"clpr\": \"2135\"", "\"clpr\": \"-\"")));

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(시세())
                        .extracting(row -> row.get("stock_code"))
                        .containsExactly("005930", "024810", "095570");
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ")
                                .contains(PriceJobConfig.DAILY_JOB_NAME)
                                .contains("skipped=1"));
            });
        }

        @Test
        void 다시_해도_안_되는_오류면_실패하고_잡_이름_스텝_예외를_알린다() throws Exception {
            // given
            PublicDataStub.응답(KOSDAQ_STOCKS, BAS_DT, aResponse().withStatus(403)
                    .withHeader("Content-Type", "application/json")
                    .withBody(PublicDataStub.read("error/403-key-not-registered.json")));

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
                s.assertThat(지수()).as("종목을 다 쓰기 전에는 그날이 거래일로 보이지 않는다").isEmpty();
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("ERROR ")
                                .contains(PriceJobConfig.DAILY_JOB_NAME)
                                .contains(PriceJobConfig.DAILY_STEP_NAME)
                                .contains("ExternalSourceException")
                                .contains("EXT-001"));
            });
        }
    }

    @Nested
    @DisplayName("코스피 지수는 있는데 그날 자료가 다 오지 않았으면")
    @Tag("REQ-DATA-07")
    class Incomplete {

        @Test
        void 코스닥_종목이_비면_받은_시세만_쓰고_캘린더에_올리지_않은_채_경고한다() throws Exception {
            // given: 코스닥 시세만 아직 빈 응답
            PublicDataStub.응답(KOSDAQ_STOCKS, BAS_DT, PublicDataStub.빈_응답());

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(시세()).extracting(row -> row.get("stock_code")).containsExactly("005930", "095570");
                s.assertThat(지수()).as("거래일로 보이지 않는다").isEmpty();
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(
                                alert -> assertThat(alert).startsWith("WARN ").contains("incomplete date=2025-01-02"));
            });
        }

        @Test
        void 코스닥_지수가_비면_캘린더에_올리지_않은_채_경고한다() throws Exception {
            // given
            PublicDataStub.응답(KOSDAQ_INDEX, BAS_DT, PublicDataStub.빈_응답());

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(지수()).isEmpty();
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(
                                alert -> assertThat(alert).startsWith("WARN ").contains("incomplete date=2025-01-02"));
            });
        }

        @Test
        void 다음_실행에_자료가_다_오면_캘린더에_올린다() throws Exception {
            // given
            PublicDataStub.응답(KOSDAQ_STOCKS, BAS_DT, PublicDataStub.빈_응답());
            실행한다();
            PublicDataStub.녹화(KOSDAQ_STOCKS, BAS_DT, "stock/kosdaq-20250102-normal.json");

            // when
            실행한다();

            // then
            assertThat(지수()).extracting(row -> row.get("index_code")).containsExactly("KOSDAQ", "KOSPI");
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
