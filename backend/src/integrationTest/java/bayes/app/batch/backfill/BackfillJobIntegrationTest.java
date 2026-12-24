package bayes.app.batch.backfill;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.event.DisclosureCollectedEvent;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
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
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 2026-11-13: 녹화 응답 ok-page1.json(주요사항보고 자리에 둔다). 종목코드가 있는 Y 31, K 44, E 4 = 79행을 저장하고,
// 종목코드가 없는 E 20행과 N 1행은 저장하지 않는다.
// 2026-11-12: 합성 응답 synthetic-ok-page1.json. Y 1, K 1 = 2행을 저장한다. 그 밖의 페이지와 공시 종류는 013(데이터 없음)
// 하루에 DART를 4번 부른다: 주요사항보고 1, 2페이지(2페이지는 013), 지분공시 1페이지, 거래소공시 1페이지
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Import(BackfillJobIntegrationTest.Probes.class)
@RecordApplicationEvents
@Tag("REQ-COL-29")
class BackfillJobIntegrationTest {

    private static final String LIST_PATH = "/api/list.json";
    private static final LocalDate RECENT_DAY = LocalDate.of(2026, 11, 13);
    private static final LocalDate EARLIER_DAY = LocalDate.of(2026, 11, 12);
    private static final int RECENT_DAY_ROWS = 79;
    private static final int EARLIER_DAY_ROWS = 2;
    private static final int CALLS_PER_DAY = 4;
    private static final String COLLECTED_RCEPT_NO = "20261113802072";

    // JUnit 확장은 @Nested 클래스마다 다른 포트로 다시 띄워, 캐시된 컨텍스트의 주소와 어긋난다. 한 번만 띄운다
    private static final WireMockServer dart = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        dart.start();
    }

    private final JobOperator jobOperator;
    private final Job backfillJob;
    private final DisclosureRepository repository;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Probes probes;

    BackfillJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(BackfillJobConfig.JOB_NAME) Job backfillJob,
            DisclosureRepository repository,
            JdbcTemplate jdbc,
            Clock clock,
            Probes probes) {
        this.jobOperator = jobOperator;
        this.backfillJob = backfillJob;
        this.repository = repository;
        this.jdbc = jdbc;
        this.clock = clock;
        this.probes = probes;
    }

    @DynamicPropertySource
    static void DART_주소를_WireMock으로(DynamicPropertyRegistry registry) {
        registry.add("client.dart.base-url", dart::baseUrl);
    }

    @BeforeEach
    void 저장소와_DART_응답을_준비한다() throws IOException {
        jdbc.update("DELETE FROM disclosure");
        probes.alerts.clear();
        dart.resetAll();
        dart.stubFor(get(urlPathEqualTo(LIST_PATH)).willReturn(json(녹화("no-data-013.json"))));
        주요사항보고_1페이지(RECENT_DAY, json(녹화("ok-page1.json")));
        주요사항보고_1페이지(EARLIER_DAY, json(녹화("synthetic-ok-page1.json")));
    }

    private static void 주요사항보고_1페이지(LocalDate date, ResponseDefinitionBuilder response) {
        String day = date.toString().replace("-", "");
        dart.stubFor(get(urlPathEqualTo(LIST_PATH)).withQueryParam("bgn_de", equalTo(day))
                .withQueryParam("pblntf_ty", equalTo("B"))
                .withQueryParam("page_no", equalTo("1"))
                .willReturn(response));
    }

    private static String 녹화(String fileName) throws IOException {
        return new ClassPathResource("dart/list/" + fileName).getContentAsString(StandardCharsets.UTF_8);
    }

    private static ResponseDefinitionBuilder json(String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(body);
    }

    private static JobParameters 기간(LocalDate from, LocalDate to, String run) {
        return new JobParametersBuilder().addString("from", from.toString())
                .addString("to", to.toString())
                .addString("run", run)
                .toJobParameters();
    }

    private static JobParameters 이틀치() {
        return 기간(EARLIER_DAY, RECENT_DAY, UUID.randomUUID().toString());
    }

    private JobExecution 실행한다(JobParameters parameters) throws Exception {
        return jobOperator.start(backfillJob, parameters);
    }

    private int 저장된_공시_수() {
        return jdbc.queryForObject("SELECT count(*) FROM disclosure", Integer.class);
    }

    private List<Map<String, Object>> 저장된_공시() {
        return jdbc.queryForList(
                "SELECT rcept_no, corp_cls, processing_stage, first_seen_at, report_nm, is_correction FROM disclosure ORDER BY rcept_no");
    }

    @Nested
    @DisplayName("이틀치를 적재하면")
    class Load {

        @Test
        void 종목코드가_있는_Y_K_E를_BACKFILLED로_저장하고_수집_시각은_비운다() throws Exception {
            // when
            JobExecution execution = 실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(저장된_공시_수()).isEqualTo(RECENT_DAY_ROWS + EARLIER_DAY_ROWS);
                s.assertThat(jdbc.queryForList("SELECT DISTINCT processing_stage FROM disclosure", String.class))
                        .containsExactly("BACKFILLED");
                s.assertThat(jdbc.queryForObject("SELECT count(*) FROM disclosure WHERE first_seen_at IS NOT NULL",
                        Integer.class)).isZero();
            });
        }

        @Test
        @Tag("REQ-COL-36")
        void 상장폐지_회사의_E도_저장하고_코넥스와_종목코드_없는_행은_뺀다() throws Exception {
            // when
            실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(jdbc.queryForObject("SELECT count(*) FROM disclosure WHERE corp_cls = 'E'", Integer.class))
                        .isEqualTo(4);
                s.assertThat(jdbc.queryForObject("SELECT count(*) FROM disclosure WHERE corp_cls = 'N'", Integer.class))
                        .isZero();
                s.assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM disclosure WHERE stock_code IS NULL OR stock_code = '      '",
                        Integer.class)).isZero();
            });
        }

        @Test
        void 공시_종류는_주요사항보고_지분공시_거래소공시만_읽는다() throws Exception {
            // when
            실행한다(이틀치());

            // then
            List<String> categories = dart.getAllServeEvents()
                    .stream()
                    .map(event -> event.getRequest().queryParameter("pblntf_ty").firstValue())
                    .distinct()
                    .toList();
            assertThat(categories).containsExactlyInAnyOrder("B", "D", "I");
            assertThat(dart.getAllServeEvents()).hasSize(CALLS_PER_DAY * 2);
        }

        @Test
        @Tag("REQ-COL-30")
        void 이벤트를_발행하지_않는다(ApplicationEvents events) throws Exception {
            // when
            실행한다(이틀치());

            // then
            assertThat(events.stream(DisclosureCollectedEvent.class)).isEmpty();
        }

        @Test
        @Tag("REQ-COL-13")
        void 실시간으로_이미_저장된_공시는_COLLECTED_그대로_둔다() throws Exception {
            // given
            RawDisclosure row = new RawDisclosure(COLLECTED_RCEPT_NO, "00126380", "실시간회사", "005930", "Y", "실시간 수집 공시",
                    "실시간회사", RECENT_DAY, "");
            repository.insertIfAbsent(Disclosure.collect(row, clock));

            // when
            실행한다(이틀치());

            // then
            Map<String, Object> collected = jdbc.queryForMap(
                    "SELECT processing_stage, first_seen_at, report_nm FROM disclosure WHERE rcept_no = ?",
                    COLLECTED_RCEPT_NO);
            assertSoftly(s -> {
                s.assertThat(collected.get("processing_stage")).isEqualTo("COLLECTED");
                s.assertThat(collected.get("first_seen_at")).isNotNull();
                s.assertThat(collected.get("report_nm")).isEqualTo("실시간 수집 공시");
                s.assertThat(저장된_공시_수()).isEqualTo(RECENT_DAY_ROWS + EARLIER_DAY_ROWS);
            });
        }
    }

    @Test
    void 기간_파라미터가_없으면_실행_기록_없이_거절하고_DART를_부르지_않는다() {
        // when
        Throwable thrown = catchThrowable(
                () -> 실행한다(new JobParametersBuilder().addString("run", UUID.randomUUID().toString())
                        .toJobParameters()));

        // then
        assertSoftly(s -> {
            s.assertThat(thrown).isInstanceOf(InvalidJobParametersException.class);
            s.assertThat(dart.getAllServeEvents()).isEmpty();
            s.assertThat(저장된_공시_수()).isZero();
            s.assertThat(probes.alerts).isEmpty();
        });
    }

    @Test
    void 같은_기간을_다시_적재해도_행_수와_값이_같다() throws Exception {
        // given
        실행한다(이틀치());
        List<Map<String, Object>> first = 저장된_공시();

        // when
        JobExecution again = 실행한다(이틀치());

        // then
        assertThat(again.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(저장된_공시()).containsExactlyElementsOf(first);
    }

    @Nested
    @DisplayName("DART가 오류를 주면")
    @Tag("REQ-STAT-28")
    class Errors {

        @Test
        void 호출_한도_초과면_멈추고_관리자에게_알린다() throws Exception {
            // given
            주요사항보고_1페이지(RECENT_DAY, json("{\"status\":\"020\",\"message\":\"요청 제한을 초과하였습니다.\"}"));

            // when
            JobExecution execution = 실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.STOPPED);
                s.assertThat(저장된_공시_수()).isZero();
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ").contains("호출 한도"));
            });
        }

        @Test
        void 다시_해도_안_되는_오류면_실패하고_잡_이름_스텝_예외를_알린다() throws Exception {
            // given
            주요사항보고_1페이지(RECENT_DAY, json(녹화("auth-010.json")));

            // when
            JobExecution execution = 실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("ERROR ")
                                .contains(BackfillJobConfig.JOB_NAME)
                                .contains(BackfillJobConfig.STEP_NAME)
                                .contains("ExternalSourceException")
                                .contains("EXT-001"));
            });
        }
    }

    @Nested
    @DisplayName("저장할 수 없는 행이 있으면")
    @Tag("REQ-COL-35")
    class SkippedRows {

        // 회사명이 빠진 행은 공시로 만들 수 없다. 개발가이드 공시검색 응답 필드로 만든 합성 응답이다
        private static final String ONE_BROKEN_ROW = """
                {"status":"000","message":"정상","page_no":1,"page_count":100,"total_count":2,"total_page":1,"list":[
                  {"corp_cls":"Y","corp_name":"테스트회사","corp_code":"00126380","stock_code":"005930",
                   "report_nm":"주요사항보고서(유상증자결정)","rcept_no":"20261113900001","flr_nm":"테스트회사",
                   "rcept_dt":"20261113","rm":""},
                  {"corp_cls":"K","corp_name":null,"corp_code":"00126381","stock_code":"123456",
                   "report_nm":"주요사항보고서(자기주식취득결정)","rcept_no":"20261113900002","flr_nm":"이름없음",
                   "rcept_dt":"20261113","rm":""}]}
                """;

        @Test
        void 그_행만_건너뛰고_끝까지_적재한_뒤_건너뛴_수를_한_번_알린다() throws Exception {
            // given
            주요사항보고_1페이지(RECENT_DAY, json(ONE_BROKEN_ROW));

            // when
            JobExecution execution = 실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(저장된_공시_수()).isEqualTo(1 + EARLIER_DAY_ROWS);
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ").contains("skipped=1"));
            });
        }
    }

    @Nested
    @DisplayName("호출 예산이 하루치뿐이면")
    @TestPropertySource(properties = "backfill.call-budget=" + CALLS_PER_DAY)
    @Tag("REQ-PRE-01")
    class Budget {

        @Test
        void 최근_하루만_적재하고_멈춘다() throws Exception {
            // when
            JobExecution execution = 실행한다(이틀치());

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.STOPPED);
                s.assertThat(저장된_공시_수()).isEqualTo(RECENT_DAY_ROWS);
                s.assertThat(probes.alerts).isEmpty();
            });
        }

        @Test
        void 같은_파라미터로_다시_실행하면_남은_날부터_이어서_끝낸다() throws Exception {
            // given
            JobParameters parameters = 이틀치();
            실행한다(parameters);

            // when
            JobExecution resumed = 실행한다(parameters);

            // then
            assertSoftly(s -> {
                s.assertThat(resumed.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(저장된_공시_수()).isEqualTo(RECENT_DAY_ROWS + EARLIER_DAY_ROWS);
                s.assertThat(dart.getAllServeEvents()).hasSize(CALLS_PER_DAY * 2);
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
