package bayes.client.telegram;

import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static bayes.common.error.ErrorCode.RECIPIENT_BLOCKED;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 응답은 Bot API 문서 형식의 합성본이다 (src/test/resources/telegram/send-message/README.md)
class TelegramAdminSenderContractTest {

    private static final String BOT_TOKEN = "123456789:TESTTOKENNOTREAL_abc-DEF0123456789xyz";
    private static final String CHAT_ID = "-1001234567890";
    private static final String PATH = "/bot" + BOT_TOKEN + "/sendMessage";
    private static final String TEXT = "[ERROR] DART 인증 실패\nstatus=010";
    private static final int MAX_ATTEMPTS = 2;
    private static final Duration READ_TIMEOUT = Duration.ofMillis(300);

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private TelegramAdminSender sender;

    @BeforeEach
    void 발송자를_만든다() {
        TelegramAdminProperties properties = new TelegramAdminProperties(wireMock.baseUrl(), BOT_TOKEN, CHAT_ID,
                Duration.ofSeconds(1), READ_TIMEOUT,
                new TelegramAdminProperties.Retry(MAX_ATTEMPTS, Duration.ofMillis(10)), Duration.ofMinutes(10),
                Duration.ofMinutes(1));
        sender = new TelegramAdminSender(TelegramClientConfiguration.restClient(properties),
                TelegramClientConfiguration.retry(properties.retry()), properties);
    }

    private static String 응답(String name) {
        try {
            return new ClassPathResource("telegram/send-message/" + name).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(name, e);
        }
    }

    private static void 응답한다(int status, String body) {
        wireMock.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(status)
                .withHeader("Content-Type", "application/json")
                .withBody(body)));
    }

    private ExternalSourceException 보내기_실패() {
        Throwable thrown = catchThrowable(() -> sender.send(TEXT));
        assertThat(thrown).isInstanceOf(ExternalSourceException.class);
        return (ExternalSourceException) thrown;
    }

    private static void 결과가_같다(ExternalSourceException e, ErrorCode errorCode, boolean retryable) {
        assertSoftly(s -> {
            s.assertThat(e.getErrorCode()).isEqualTo(errorCode);
            s.assertThat(e.getSource()).isEqualTo(ExternalSource.TELEGRAM);
            s.assertThat(e.isRetryable()).isEqualTo(retryable);
        });
    }

    private static void 호출_횟수가_같다(int count) {
        wireMock.verify(count, postRequestedFor(urlPathEqualTo(PATH)));
    }

    @Nested
    @DisplayName("성공 응답이면")
    @Tag("REQ-BASE-37")
    class Success {

        @Test
        void 예외_없이_한_번_보낸다() {
            // given
            응답한다(200, 응답("synthetic-ok.json"));

            // when & then
            assertThatCode(() -> sender.send(TEXT)).doesNotThrowAnyException();
            호출_횟수가_같다(1);
        }

        @Test
        void 토큰은_경로에_chat_id와_본문은_JSON에_싣고_parse_mode를_보내지_않는다() {
            // given
            응답한다(200, 응답("synthetic-ok.json"));

            // when
            sender.send(TEXT);

            // then
            wireMock.verify(postRequestedFor(urlPathEqualTo(PATH)).withRequestBody(
                    equalToJson("{\"chat_id\":\"" + CHAT_ID + "\",\"text\":\"[ERROR] DART 인증 실패\\nstatus=010\"}")));
        }

        @Test
        @Tag("REQ-BASE-19")
        void 성공_상태여도_ok가_false면_응답_해석_실패다() {
            // given
            응답한다(200, "{\"ok\":false}");

            // when & then
            결과가_같다(보내기_실패(), EXTERNAL_BAD_RESPONSE, false);
        }

        @Test
        @Tag("REQ-BASE-19")
        void 성공_상태인데_본문이_JSON이_아니면_응답_해석_실패다() {
            // given
            wireMock.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(200)
                    .withHeader("Content-Type", "text/html")
                    .withBody("<html>gateway</html>")));

            // when & then
            결과가_같다(보내기_실패(), EXTERNAL_BAD_RESPONSE, false);
        }
    }

    @Nested
    @DisplayName("오류 응답이면 재시도하지 않고 번역한다")
    class ErrorResponses {

        @Test
        @Tag("REQ-BASE-19")
        void 응답이_400이면_응답_해석_실패다() {
            // given
            응답한다(400, 응답("synthetic-400.json"));

            // when & then
            결과가_같다(보내기_실패(), EXTERNAL_BAD_RESPONSE, false);
            호출_횟수가_같다(1);
        }

        @Test
        @Tag("REQ-BASE-18")
        void 응답이_403이면_수신자_차단이다() {
            // given
            응답한다(403, 응답("synthetic-403.json"));

            // when & then
            결과가_같다(보내기_실패(), RECIPIENT_BLOCKED, false);
            호출_횟수가_같다(1);
        }

        @Test
        @Tag("REQ-BASE-17")
        void 응답이_429면_retry_after를_담은_한도_초과다() {
            // given
            응답한다(429, 응답("synthetic-429.json"));

            // when
            ExternalSourceException e = 보내기_실패();

            // then
            결과가_같다(e, EXTERNAL_RATE_LIMITED, true);
            assertThat(e.getRetryAfter()).contains(Duration.ofSeconds(5));
            호출_횟수가_같다(1);
        }
    }

    @Nested
    @DisplayName("일시 장애면 한 번 더 시도한다")
    @Tag("REQ-BASE-21")
    class Transient {

        @Test
        @Tag("REQ-BASE-15")
        void 서버_오류가_계속되면_설정한_횟수만큼_시도하고_일시_사용_불가로_끝낸다() {
            // given
            응답한다(502, "<html>bad gateway</html>");

            // when & then
            결과가_같다(보내기_실패(), EXTERNAL_UNAVAILABLE, true);
            호출_횟수가_같다(MAX_ATTEMPTS);
        }

        @Test
        @Tag("REQ-BASE-15")
        void 읽기_시간을_넘기면_설정한_횟수만큼_시도하고_일시_사용_불가로_끝낸다() {
            // given
            wireMock.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(응답("synthetic-ok.json"))
                    .withFixedDelay((int) READ_TIMEOUT.multipliedBy(3).toMillis())));

            // when & then
            결과가_같다(보내기_실패(), EXTERNAL_UNAVAILABLE, true);
            호출_횟수가_같다(MAX_ATTEMPTS);
        }
    }

    @Nested
    @DisplayName("예외 메시지를 만들 때")
    @Tag("REQ-BASE-53")
    class NoTokenInMessage {

        @Test
        void 오류_응답의_예외_사슬에_토큰이_없다() {
            // given
            응답한다(400, 응답("synthetic-400.json"));

            // when & then
            assertThat(메시지_사슬(보내기_실패())).doesNotContain(BOT_TOKEN).doesNotContain("TESTTOKENNOTREAL");
        }

        @Test
        void 연결_실패의_예외_사슬에_토큰이_없다() {
            // given
            wireMock.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withFixedDelay(
                    (int) READ_TIMEOUT.multipliedBy(3).toMillis())));

            // when & then
            assertThat(메시지_사슬(보내기_실패())).doesNotContain(BOT_TOKEN).doesNotContain("TESTTOKENNOTREAL");
        }

        private static String 메시지_사슬(Throwable failure) {
            StringBuilder messages = new StringBuilder();
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                messages.append(cause.getMessage()).append('\n');
            }
            return messages.toString();
        }
    }
}
