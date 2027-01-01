package bayes.client.dart;

import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSourceException;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_NOT_FOUND;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-CLS-38")
class DartDocumentSourceContractTest {

    private static final String DOCUMENT_PATH = "/api/document.xml";
    private static final String API_KEY = "TEST-KEY-NOT-REAL";
    private static final String RCEPT_NO = "20250417000167";
    private static final int RETRY_ATTEMPTS = 4;
    private static final int MAX_BYTES = 100_000;

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private DartDocumentSource source;

    @BeforeEach
    void 클라이언트를_만든다() {
        source = 클라이언트(new DartDocumentProperties(100, Duration.ofSeconds(1), Duration.ofSeconds(1), MAX_BYTES));
    }

    private static DartDocumentSource 클라이언트(DartDocumentProperties documentProperties) {
        DartProperties properties = new DartProperties(wireMock.baseUrl(), API_KEY, Duration.ofSeconds(1),
                Duration.ofSeconds(3), new DartProperties.Retry(RETRY_ATTEMPTS, Duration.ofMillis(10), 2.0));
        return new DartDocumentSource(DartClientConfiguration.restClient(properties),
                DartClientConfiguration.retry(properties.retry()),
                DartClientConfiguration.rateLimiter(documentProperties), properties, documentProperties);
    }

    private static byte[] 녹화(String fileName) throws IOException {
        return new ClassPathResource("dart/document/" + fileName).getContentAsByteArray();
    }

    private static byte[] 압축(byte[] document) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(RCEPT_NO + ".xml"));
            zip.write(document);
            zip.closeEntry();
        }
        return out.toByteArray();
    }

    private static void 응답한다(ResponseDefinitionBuilder response) {
        wireMock.stubFor(get(urlPathEqualTo(DOCUMENT_PATH)).willReturn(response));
    }

    private static void 본문을_응답한다(byte[] body) {
        응답한다(aResponse().withStatus(200).withHeader("Content-Type", "application/x-msdownload").withBody(body));
    }

    private ExternalSourceException 실패를_받는다() {
        Throwable thrown = catchThrowable(() -> source.fetch(RCEPT_NO));
        assertThat(thrown).isInstanceOf(ExternalSourceException.class);
        return (ExternalSourceException) thrown;
    }

    private static void 호출_횟수를_확인한다(int expected) {
        wireMock.verify(expected, getRequestedFor(urlPathEqualTo(DOCUMENT_PATH)));
    }

    @Nested
    @DisplayName("원문 ZIP을 받으면")
    class Received {

        @Test
        void 접수번호와_인증키로_한_번_부르고_utf8_원문을_읽는다() throws IOException {
            // given
            본문을_응답한다(압축(녹화("rights-issue.xml")));

            // when
            String document = source.fetch(RCEPT_NO);

            // then
            assertThat(document).contains("제3자배정증자").contains("999,999,675");
            wireMock.verify(1, getRequestedFor(urlPathEqualTo(DOCUMENT_PATH))
                    .withQueryParam("crtfc_key", equalTo(API_KEY))
                    .withQueryParam("rcept_no", equalTo(RCEPT_NO)));
        }

        @Test
        void utf8이라고_적힌_cp949_원문도_한글이_깨지지_않는다() throws IOException {
            // given
            본문을_응답한다(압축(녹화("cb-issue.xml")));

            // when & then
            assertThat(source.fetch(RCEPT_NO)).contains("encoding=\"utf-8\"").contains(">사모<");
        }

        @Test
        void 크기_상한과_같으면_읽고_1바이트라도_넘으면_실패한다() throws IOException {
            // given
            byte[] limit = new byte[MAX_BYTES];
            Arrays.fill(limit, (byte) 'a');
            본문을_응답한다(압축(limit));
            int length = source.fetch(RCEPT_NO).length();
            본문을_응답한다(압축(Arrays.copyOf(limit, MAX_BYTES + 1)));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(length).isEqualTo(MAX_BYTES);
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
                s.assertThat(e.isRetryable()).isFalse();
            });
        }
    }

    @Nested
    @DisplayName("ZIP 대신 오류가 오면")
    @Tag("REQ-BASE-11")
    class ErrorStatus {

        @Test
        void 원문이_없다는_013은_원문_없음으로_던지고_바로_다시_부르지_않는다() throws IOException {
            // given
            본문을_응답한다(녹화("error-013.xml"));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_NOT_FOUND);
                s.assertThat(e.isRetryable()).isTrue();
                s.assertThat(e.getExternalStatus()).contains("013");
            });
            호출_횟수를_확인한다(1);
        }

        @ParameterizedTest
        @CsvSource({"010, EXTERNAL_AUTH_FAILED, false", "014, EXTERNAL_NOT_FOUND, true",
                "020, EXTERNAL_RATE_LIMITED, false", "800, EXTERNAL_UNAVAILABLE, true",
                "100, EXTERNAL_BAD_RESPONSE, false"})
        void 상태_코드마다_정해진_오류로_던진다(String status, ErrorCode errorCode, boolean retryable) {
            // given
            본문을_응답한다(("<result><status>" + status + "</status><message>테스트</message></result>")
                    .getBytes(StandardCharsets.UTF_8));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(errorCode);
                s.assertThat(e.isRetryable()).isEqualTo(retryable);
                s.assertThat(e.getMessage()).doesNotContain("테스트");
            });
        }

        @Test
        void 알_수_없는_본문이나_빈_본문이나_깨진_ZIP은_응답_해석_실패다() {
            for (byte[] body : new byte[][]{"<html>점검</html>".getBytes(StandardCharsets.UTF_8), new byte[0],
                    {'P', 'K', 1, 2, 3}}) {
                // given
                본문을_응답한다(body);

                // when
                ExternalSourceException e = 실패를_받는다();

                // then
                assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
            }
        }
    }

    @Nested
    @DisplayName("연결이나 서버에 문제가 있으면")
    @Tag("REQ-BASE-21")
    class Transport {

        @Test
        void 서버_오류는_네_번_부르고_인증키_없는_일시_장애로_던진다() {
            // given
            응답한다(aResponse().withStatus(503));

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_UNAVAILABLE);
                s.assertThat(e.getMessage()).doesNotContain(API_KEY).doesNotContain("crtfc_key");
                s.assertThat(e.getCause()).isNull();
            });
            호출_횟수를_확인한다(RETRY_ATTEMPTS);
        }

        @Test
        void 초당_호출_수를_넘기면_기다리다_한도_초과로_던진다() throws IOException {
            // given
            source = 클라이언트(new DartDocumentProperties(1, Duration.ofMinutes(1), Duration.ofMillis(1), MAX_BYTES));
            본문을_응답한다(압축(녹화("rights-issue.xml")));
            source.fetch(RCEPT_NO);

            // when
            ExternalSourceException e = 실패를_받는다();

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_RATE_LIMITED);
                s.assertThat(e.isRetryable()).isFalse();
            });
            호출_횟수를_확인한다(1);
        }
    }
}
