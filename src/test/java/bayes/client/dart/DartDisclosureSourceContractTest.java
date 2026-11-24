package bayes.client.dart;

import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.DisclosureCategory;
import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class DartDisclosureSourceContractTest {

    private static final String LIST_PATH = "/api/list.json";

    private static final String API_KEY = "TEST-KEY-NOT-REAL";

    private static final LocalDate DATE = LocalDate.of(2026, 11, 5);

    private static final int RETRY_ATTEMPTS = 4;

    private static final String PARTIAL_RESPONSE = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n"
            + "Content-Length: 500\r\n\r\n{\"status\":\"000\",\"li";

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private DartDisclosureSource source;

    @BeforeEach
    void 클라이언트를_만든다() {
        source = 클라이언트(wireMock.baseUrl(), Duration.ofSeconds(3));
    }

    private static DartDisclosureSource 클라이언트(String baseUrl, Duration readTimeout) {
        DartProperties properties = new DartProperties(
                baseUrl,
                API_KEY,
                Duration.ofSeconds(1),
                readTimeout,
                new DartProperties.Retry(RETRY_ATTEMPTS, Duration.ofMillis(10), 2.0));
        return new DartDisclosureSource(
                DartClientConfiguration.restClient(properties),
                DartClientConfiguration.retry(properties.retry()),
                properties);
    }

    private static String 상태만(String status) {
        return "{\"status\":\"" + status + "\",\"message\":\"테스트\"}";
    }

    private static String 정상_응답() throws IOException {
        return new ClassPathResource("dart/list/synthetic-ok-page1.json").getContentAsString(StandardCharsets.UTF_8);
    }

    private static String 녹화_응답(String fileName) throws IOException {
        return new ClassPathResource("dart/list/" + fileName).getContentAsString(StandardCharsets.UTF_8);
    }

    private void 응답한다(int httpStatus, String body) {
        wireMock.stubFor(get(urlPathEqualTo(LIST_PATH)).willReturn(aResponse()
                .withStatus(httpStatus)
                .withHeader("Content-Type", "application/json")
                .withBody(body)));
    }

    private ExternalSourceException 실패를_받는다() {
        Throwable thrown = catchThrowable(() -> source.fetchPage(DATE, 1));
        assertThat(thrown).isInstanceOf(ExternalSourceException.class);
        return (ExternalSourceException) thrown;
    }

    private static void 본문_도중에_끊는_서버를_띄운다(ServerSocket server, AtomicInteger calls) {
        Thread thread = new Thread(() -> {
            while (!server.isClosed()) {
                try (Socket socket = server.accept()) {
                    calls.incrementAndGet();
                    BufferedReader request = new BufferedReader(
                            new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    String line = request.readLine();
                    while (line != null && !line.isEmpty()) {
                        line = request.readLine();
                    }
                    socket.getOutputStream().write(PARTIAL_RESPONSE.getBytes(StandardCharsets.UTF_8));
                    socket.getOutputStream().flush();
                } catch (IOException e) {
                    return;
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private void 호출_횟수를_확인한다(int expected) {
        wireMock.verify(expected, getRequestedFor(urlPathEqualTo(LIST_PATH)));
    }

    @Nested
    @DisplayName("요청을 보낼 때")
    @Tag("REQ-COL-01")
    class Request {

        @Test
        void 당일_범위와_정렬과_페이지_크기를_쿼리로_보낸다() {
            // given
            응답한다(200, 상태만("013"));

            // when
            source.fetchPage(DATE, 2);

            // then
            wireMock.verify(1, getRequestedFor(urlPathEqualTo(LIST_PATH))
                    .withQueryParam("crtfc_key", equalTo(API_KEY))
                    .withQueryParam("bgn_de", equalTo("20261105"))
                    .withQueryParam("end_de", equalTo("20261105"))
                    .withQueryParam("sort", equalTo("date"))
                    .withQueryParam("sort_mth", equalTo("desc"))
                    .withQueryParam("page_no", equalTo("2"))
                    .withQueryParam("page_count", equalTo("100")));
        }

        @Test
        void 시장_구분은_보내지_않는다() {
            // given
            응답한다(200, 상태만("013"));

            // when
            source.fetchPage(DATE, 1);

            // then
            wireMock.verify(1, getRequestedFor(urlPathEqualTo(LIST_PATH)).withQueryParam("corp_cls", absent()));
        }

        @Test
        @Tag("REQ-COL-29")
        void 실시간_조회는_공시_종류를_보내지_않는다() {
            // given
            응답한다(200, 상태만("013"));

            // when
            source.fetchPage(DATE, 1);

            // then
            wireMock.verify(1, getRequestedFor(urlPathEqualTo(LIST_PATH)).withQueryParam("pblntf_ty", absent()));
        }

        @ParameterizedTest(name = "{0} → pblntf_ty {1}")
        @CsvSource({"MAJOR_REPORT, B", "STAKE, D", "EXCHANGE, I"})
        @Tag("REQ-COL-29")
        void 과거_조회는_공시_종류를_pblntf_ty로_보내고_나머지_조건은_같다(DisclosureCategory category, String code) {
            // given
            응답한다(200, 상태만("013"));

            // when
            source.fetchPage(DATE, category, 3);

            // then
            wireMock.verify(1, getRequestedFor(urlPathEqualTo(LIST_PATH))
                    .withQueryParam("pblntf_ty", equalTo(code))
                    .withQueryParam("crtfc_key", equalTo(API_KEY))
                    .withQueryParam("bgn_de", equalTo("20261105"))
                    .withQueryParam("end_de", equalTo("20261105"))
                    .withQueryParam("page_no", equalTo("3"))
                    .withQueryParam("page_count", equalTo("100")));
        }

        @Test
        @Tag("REQ-COL-29")
        void 과거_조회도_데이터가_없으면_빈_페이지다() {
            // given
            응답한다(200, 상태만("013"));

            // when
            DisclosurePage page = source.fetchPage(DATE, DisclosureCategory.EXCHANGE, 1);

            // then
            assertSoftly(s -> {
                s.assertThat(page.totalPage()).isZero();
                s.assertThat(page.rows()).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("정상 응답(000)을 받으면")
    @Tag("REQ-COL-01")
    @Tag("REQ-COL-07")
    class Success {

        @Test
        void 페이지와_행을_도메인_타입으로_바꾼다() throws IOException {
            // given
            응답한다(200, 정상_응답());

            // when
            DisclosurePage page = source.fetchPage(DATE, 1);

            // then
            assertSoftly(s -> {
                s.assertThat(page.pageNo()).isEqualTo(1);
                s.assertThat(page.totalPage()).isEqualTo(2);
                s.assertThat(page.rows()).hasSize(4);
                s.assertThat(page.rows().get(0))
                        .isEqualTo(new RawDisclosure("20261105000001", "00000001", "테스트코스피",
                                "000001", "Y", "주요사항보고서(유상증자결정)", "테스트코스피", DATE, "유"));
            });
        }

        @Test
        void 코스피와_코스닥만_상장으로_판정된다() throws IOException {
            // given
            응답한다(200, 정상_응답());

            // when
            DisclosurePage page = source.fetchPage(DATE, 1);

            // then
            assertThat(page.rows()).filteredOn(RawDisclosure::isListed)
                    .extracting(RawDisclosure::rceptNo)
                    .containsExactly("20261105000001", "20261105000002");
        }
    }

    @Nested
    @DisplayName("녹화한 실제 응답(2026-11-13, 2026-01-01 녹화)을 받으면")
    class Recorded {

        @Test
        @Tag("REQ-COL-01")
        @Tag("REQ-COL-07")
        void 정상_응답의_페이지와_행을_도메인_타입으로_바꾼다() throws IOException {
            // given
            응답한다(200, 녹화_응답("ok-page1.json"));

            // when
            DisclosurePage page = source.fetchPage(DATE, 1);

            // then
            RawDisclosure first = page.rows().get(0);
            assertSoftly(s -> {
                s.assertThat(page.pageNo()).isEqualTo(1);
                s.assertThat(page.totalPage()).isEqualTo(18);
                s.assertThat(page.rows()).hasSize(100);
                s.assertThat(first.rceptNo()).isEqualTo("20261113802072");
                s.assertThat(first.corpCode()).isEqualTo("00459871");
                s.assertThat(first.corpName()).isEqualTo("농심홀딩스");
                s.assertThat(first.stockCode()).isEqualTo("072710");
                s.assertThat(first.corpCls()).isEqualTo("Y");
                s.assertThat(first.reportNm()).startsWith("[기재정정]감사보고서제출(자회사의 주요경영사항)");
                s.assertThat(first.flrNm()).isEqualTo("농심홀딩스");
                s.assertThat(first.rceptDt()).isEqualTo(LocalDate.of(2026, 11, 13));
                s.assertThat(first.rm()).isEqualTo("유");
            });
        }

        @Test
        @Tag("REQ-COL-07")
        void 비상장_행이_섞여도_코스피와_코스닥_75건만_상장으로_판정된다() throws IOException {
            // given
            응답한다(200, 녹화_응답("ok-page1.json"));

            // when
            DisclosurePage page = source.fetchPage(DATE, 1);

            // then
            assertThat(page.rows()).filteredOn(RawDisclosure::isListed).hasSize(75);
        }

        @Test
        @Tag("REQ-COL-19")
        void 데이터_없음_응답은_빈_페이지가_된다() throws IOException {
            // given
            응답한다(200, 녹화_응답("no-data-013.json"));

            // when
            DisclosurePage page = source.fetchPage(DATE, 1);

            // then
            assertThat(page.rows()).isEmpty();
        }

        @Test
        @Tag("REQ-BASE-11")
        @Tag("REQ-BASE-12")
        void 인증_실패_응답은_재시도하지_않는_인증_실패로_던진다() throws IOException {
            // given
            응답한다(200, 녹화_응답("auth-010.json"));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_AUTH_FAILED);
                s.assertThat(e.getSource()).isEqualTo(ExternalSource.DART);
                s.assertThat(e.isRetryable()).isFalse();
                s.assertThat(e.getExternalStatus()).contains("010");
            });
            호출_횟수를_확인한다(1);
        }
    }

    @Nested
    @DisplayName("조회 결과가 없으면(013)")
    @Tag("REQ-COL-19")
    class NoData {

        @Test
        void 오류가_아니라_빈_페이지를_돌려준다() {
            // given
            응답한다(200, 상태만("013"));

            // when
            DisclosurePage page = source.fetchPage(DATE, 1);

            // then
            assertSoftly(s -> {
                s.assertThat(page.rows()).isEmpty();
                s.assertThat(page.pageNo()).isEqualTo(1);
            });
            호출_횟수를_확인한다(1);
        }
    }

    @Nested
    @DisplayName("본문 status가 오류이면")
    @Tag("REQ-BASE-12")
    @Tag("REQ-BASE-13")
    @Tag("REQ-BASE-14")
    @Tag("REQ-BASE-16")
    class StatusError {

        @ParameterizedTest(name = "status {0} → {1}, retryable {2}")
        @CsvSource({
                "010, EXTERNAL_AUTH_FAILED, false",
                "011, EXTERNAL_AUTH_FAILED, false",
                "012, EXTERNAL_AUTH_FAILED, false",
                "901, EXTERNAL_AUTH_FAILED, false",
                "020, EXTERNAL_RATE_LIMITED, false",
                "800, EXTERNAL_UNAVAILABLE, true",
                "100, EXTERNAL_BAD_RESPONSE, false",
                "900, EXTERNAL_BAD_RESPONSE, false"
        })
        void 오류_코드와_재시도_여부와_외부_상태를_담아_던진다(String status, ErrorCode errorCode, boolean retryable) {
            // given
            응답한다(200, 상태만(status));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(errorCode);
                s.assertThat(e.isRetryable()).isEqualTo(retryable);
                s.assertThat(e.getExternalStatus()).contains(status);
                s.assertThat(e.getSource()).isEqualTo(ExternalSource.DART);
            });
        }

        @ParameterizedTest(name = "status {0}")
        @CsvSource({"010", "020", "800", "100"})
        void 재시도하지_않는다(String status) {
            // given
            응답한다(200, 상태만(status));

            // when
            실패를_받는다();

            // then
            호출_횟수를_확인한다(1);
        }

        @ParameterizedTest(name = "status {0}")
        @CsvSource({"ERR", "01", "0100", "' 010'", "<script>alert(1)</script> 아주 긴 오류 설명이 status 칸에 들어온 경우"})
        void 형식이_다른_status는_원문_대신_고정_값을_담아_응답_해석_실패로_던진다(String status) {
            // given
            응답한다(200, 상태만(status));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_BAD_RESPONSE);
                s.assertThat(e.isRetryable()).isFalse();
                s.assertThat(e.getExternalStatus()).contains("invalid");
                s.assertThat(e.getMessage()).doesNotContain(status.strip());
            });
        }
    }

    @Nested
    @DisplayName("호출이 실패하면")
    @Tag("REQ-BASE-15")
    class TransportError {

        @Test
        void 서버_오류가_세_번_나고_네_번째에_성공하면_네_번_호출해_결과를_돌려준다() throws IOException {
            // given
            String scenario = "retry";
            wireMock.stubFor(get(urlPathEqualTo(LIST_PATH)).inScenario(scenario)
                    .whenScenarioStateIs(Scenario.STARTED)
                    .willReturn(aResponse().withStatus(503))
                    .willSetStateTo("fail-1"));
            wireMock.stubFor(get(urlPathEqualTo(LIST_PATH)).inScenario(scenario)
                    .whenScenarioStateIs("fail-1")
                    .willReturn(aResponse().withStatus(503))
                    .willSetStateTo("fail-2"));
            wireMock.stubFor(get(urlPathEqualTo(LIST_PATH)).inScenario(scenario)
                    .whenScenarioStateIs("fail-2")
                    .willReturn(aResponse().withStatus(500))
                    .willSetStateTo("success"));
            wireMock.stubFor(get(urlPathEqualTo(LIST_PATH)).inScenario(scenario)
                    .whenScenarioStateIs("success")
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/json")
                            .withBody(정상_응답())));

            // when
            DisclosurePage page = source.fetchPage(DATE, 1);

            // then
            assertThat(page.rows()).hasSize(4);
            호출_횟수를_확인한다(4);
        }

        @Test
        void 서버_오류가_계속되면_네_번_호출하고_재시도_가능한_일시_장애로_던진다() {
            // given
            응답한다(503, "");

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_UNAVAILABLE);
                s.assertThat(e.isRetryable()).isTrue();
                s.assertThat(e.getExternalStatus()).isEmpty();
            });
            호출_횟수를_확인한다(RETRY_ATTEMPTS);
        }

        @Test
        void 본문을_받다가_연결이_끊기면_네_번_호출하고_재시도_가능한_일시_장애로_던진다() throws IOException {
            // given
            AtomicInteger calls = new AtomicInteger();
            try (ServerSocket server = new ServerSocket(0)) {
                본문_도중에_끊는_서버를_띄운다(server, calls);
                source = 클라이언트("http://localhost:" + server.getLocalPort(), Duration.ofSeconds(3));

                // when
                ExternalSourceException e = 실패를_받는다();

                // then
                assertSoftly(s -> {
                    s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_UNAVAILABLE);
                    s.assertThat(e.isRetryable()).isTrue();
                    s.assertThat(e.getExternalStatus()).isEmpty();
                    s.assertThat(calls.get()).isEqualTo(RETRY_ATTEMPTS);
                });
            }
        }

        @Test
        void 읽기_시간이_초과되면_네_번_호출하고_재시도_가능한_일시_장애로_던진다() {
            // given
            wireMock.stubFor(get(urlPathEqualTo(LIST_PATH)).willReturn(aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(상태만("013"))
                    .withFixedDelay(1000)));
            source = 클라이언트(wireMock.baseUrl(), Duration.ofMillis(200));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_UNAVAILABLE);
                s.assertThat(e.isRetryable()).isTrue();
            });
            호출_횟수를_확인한다(RETRY_ATTEMPTS);
        }
    }

    @Nested
    @DisplayName("응답을 해석할 수 없으면")
    @Tag("REQ-BASE-16")
    class BadResponse {

        @Test
        void 깨진_JSON은_재시도하지_않는_응답_해석_실패로_던진다() {
            // given
            응답한다(200, "{\"status\":\"000\",");

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
                s.assertThat(e.isRetryable()).isFalse();
            });
            호출_횟수를_확인한다(1);
        }

        @Test
        void 정상_status인데_목록이_없으면_응답_해석_실패로_던진다() {
            // given
            응답한다(200, 상태만("000"));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
                s.assertThat(e.isRetryable()).isFalse();
                s.assertThat(e.getExternalStatus()).contains("000");
            });
        }

        @Test
        void 접수일자_형식이_다르면_응답_해석_실패로_던진다() throws IOException {
            // given
            응답한다(200, 정상_응답().replace("\"20261105\"", "\"2026-11-05\""));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
        }

        @Test
        void 목록에_null_항목이_있으면_응답_해석_실패로_던진다() {
            // given
            응답한다(200, "{\"status\":\"000\",\"total_page\":1,\"list\":[null]}");

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
                s.assertThat(e.isRetryable()).isFalse();
            });
        }

        @Test
        void 접수일자가_없으면_응답_해석_실패로_던진다() throws IOException {
            // given
            응답한다(200, 정상_응답().replace("\"rcept_dt\": \"20261105\",", ""));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
        }

        @Test
        void 접수번호가_없으면_응답_해석_실패로_던진다() throws IOException {
            // given
            응답한다(200, 정상_응답().replace("\"rcept_no\": \"20261105000001\",", ""));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
        }

        @Test
        void 요청이_잘못된_4xx는_재시도하지_않는다() {
            // given
            응답한다(404, "");

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
                s.assertThat(e.isRetryable()).isFalse();
            });
            호출_횟수를_확인한다(1);
        }
    }

    @Nested
    @DisplayName("오류를 던질 때")
    @Tag("REQ-BASE-11")
    class NoSecretLeak {

        @Test
        void 서버_오류의_메시지와_원인에_인증키가_없다() {
            // given
            응답한다(503, "");

            // when & then
            인증키가_노출되지_않는다(실패를_받는다());
        }

        @Test
        void 깨진_JSON의_메시지와_원인에_인증키가_없다() {
            // given
            응답한다(200, "{\"status\":\"000\",");

            // when & then
            인증키가_노출되지_않는다(실패를_받는다());
        }

        @Test
        void 요청_오류의_메시지와_원인에_인증키가_없다() {
            // given
            응답한다(404, "");

            // when & then
            인증키가_노출되지_않는다(실패를_받는다());
        }

        @Test
        void 인증_실패의_메시지와_원인에_인증키가_없다() {
            // given
            응답한다(200, 상태만("010"));

            // when & then
            인증키가_노출되지_않는다(실패를_받는다());
        }

        private void 인증키가_노출되지_않는다(ExternalSourceException e) {
            assertSoftly(s -> {
                s.assertThat(e.getMessage()).doesNotContain(API_KEY).doesNotContain("crtfc_key");
                s.assertThat(e.getCause()).isNull();
            });
        }
    }
}
