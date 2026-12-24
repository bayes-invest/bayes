package bayes.app.batch.master;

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

import static bayes.app.batch.PublicDataStub.Api.KOSDAQ_STOCKS;
import static bayes.app.batch.PublicDataStub.Api.KOSPI_STOCKS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.assertj.core.groups.Tuple.tuple;

// 기준일 2025-01-02. 테스트 응답: 유가 095570 AJ네트웍스, 005930 삼성전자 / 코스닥 060310 3S, 024810 이화전기
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Import(StockMasterJobIntegrationTest.Probes.class)
@TestPropertySource(properties = "client.public-data.rate-limit.limit-for-period=100")
@Tag("REQ-COL-28")
@Tag("REQ-COL-27")
class StockMasterJobIntegrationTest {

    private static final String BAS_DT = "20250102";
    private static final String QUOTA_KEYS = "quota:public_data:*";

    private final JobOperator jobOperator;
    private final Job stockMasterJob;
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;
    private final Probes probes;

    StockMasterJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(StockMasterJobConfig.JOB_NAME) Job stockMasterJob,
            JdbcTemplate jdbc,
            StringRedisTemplate redis,
            Probes probes) {
        this.jobOperator = jobOperator;
        this.stockMasterJob = stockMasterJob;
        this.jdbc = jdbc;
        this.redis = redis;
        this.probes = probes;
    }

    @DynamicPropertySource
    static void 포털_주소를_WireMock으로(DynamicPropertyRegistry registry) {
        registry.add("client.public-data.base-url", PublicDataStub::baseUrl);
    }

    @BeforeEach
    void 종목_마스터와_포털_응답을_준비한다() {
        jdbc.update("DELETE FROM stock_master");
        redis.delete(redis.keys(QUOTA_KEYS));
        probes.alerts.clear();
        PublicDataStub.reset();
        PublicDataStub.녹화(KOSPI_STOCKS, BAS_DT, "stock/kospi-20250102-normal.json");
        PublicDataStub.녹화(KOSDAQ_STOCKS, BAS_DT, "stock/kosdaq-20250102-normal.json");
    }

    private JobExecution 실행한다() throws Exception {
        return jobOperator.start(stockMasterJob, new JobParametersBuilder().addString("date", "2025-01-02")
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters());
    }

    private List<Map<String, Object>> 마스터() {
        return jdbc.queryForList(
                "SELECT stock_code, corp_code, name, market, listed, listed_shares FROM stock_master ORDER BY stock_code");
    }

    @Nested
    @DisplayName("기준일로 실행하면")
    class Load {

        @Test
        @Tag("REQ-DATA-08")
        void 유가_코스닥_시세_응답으로_시장과_상장주식수를_적재하고_corp_code는_비운다() throws Exception {
            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(마스터())
                        .extracting(row -> row.get("stock_code"), row -> row.get("corp_code"),
                                row -> row.get("name"), row -> row.get("market"), row -> row.get("listed"),
                                row -> row.get("listed_shares"))
                        .containsExactly(tuple("005930", null, "삼성전자", "KOSPI", true, 5812467300L),
                                tuple("024810", null, "이화전기", "KOSDAQ", true, 187302450L),
                                tuple("060310", null, "3S", "KOSDAQ", true, 61284700L),
                                tuple("095570", null, "AJ네트웍스", "KOSPI", true, 39817260L));
                s.assertThat(probes.alerts).isEmpty();
            });
        }

        @Test
        @Tag("REQ-STAT-29")
        void 같은_기준일로_두_번_실행해도_행과_값이_같다() throws Exception {
            // given
            실행한다();
            List<Map<String, Object>> first = 마스터();

            // when
            JobExecution second = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(마스터()).containsExactlyElementsOf(first);
            });
        }

        @Test
        @Tag("REQ-DATA-12")
        void 목록에서_빠진_기존_종목은_지우지_않고_listed를_false로_둔다() throws Exception {
            // given
            jdbc.update("""
                    INSERT INTO stock_master (stock_code, name, market, listed, listed_shares)
                    VALUES ('999990', '폐지된회사', 'KOSDAQ', true, 1000)
                    """);

            // when
            실행한다();

            // then
            assertThat(jdbc.queryForMap("SELECT name, listed FROM stock_master WHERE stock_code = '999990'"))
                    .containsEntry("name", "폐지된회사")
                    .containsEntry("listed", false);
        }
    }

    @Nested
    @DisplayName("한 시장의 응답이 비어 있으면")
    class EmptyMarket {

        @Test
        void 마스터를_그대로_두고_관리자에게_경고한다() throws Exception {
            // given
            jdbc.update("""
                    INSERT INTO stock_master (stock_code, name, market, listed, listed_shares)
                    VALUES ('060310', '3S', 'KOSDAQ', true, 61284700)
                    """);
            PublicDataStub.reset();
            PublicDataStub.녹화(KOSPI_STOCKS, BAS_DT, "stock/kospi-20250102-normal.json");

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(마스터())
                        .extracting(row -> row.get("stock_code"), row -> row.get("listed"))
                        .containsExactly(tuple("060310", true));
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ")
                                .contains(StockMasterJobConfig.JOB_NAME)
                                .contains("market=KOSDAQ"));
            });
        }
    }

    @Nested
    @DisplayName("형식이 틀려 건너뛴 행이 있으면")
    @Tag("REQ-DATA-12")
    class SkippedRows {

        @Test
        void 받은_종목만_갱신하고_목록에_없는_종목을_폐지로_바꾸지_않은_채_경고한다() throws Exception {
            // given: 테스트 응답의 060310 상장주식수만 숫자가 아닌 값으로 바꾼 합성 응답
            jdbc.update("""
                    INSERT INTO stock_master (stock_code, name, market, listed, listed_shares)
                    VALUES ('060310', '3S', 'KOSDAQ', true, 61284700)
                    """);
            PublicDataStub.응답(KOSDAQ_STOCKS, BAS_DT,
                    PublicDataStub.json(PublicDataStub.read("stock/kosdaq-20250102-normal.json")
                            .replace("\"lstgStCnt\": \"61284700\"", "\"lstgStCnt\": \"-\"")));

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(마스터())
                        .extracting(row -> row.get("stock_code"), row -> row.get("listed"))
                        .containsExactly(tuple("005930", true), tuple("024810", true), tuple("060310", true),
                                tuple("095570", true));
                s.assertThat(probes.alerts)
                        .hasSize(2)
                        .anySatisfy(alert -> assertThat(alert).startsWith("WARN ").contains("skipped=1"))
                        .anySatisfy(alert -> assertThat(alert).startsWith("WARN ").contains("delisting not marked"));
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
