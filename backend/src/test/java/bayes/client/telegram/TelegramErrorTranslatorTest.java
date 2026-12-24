package bayes.client.telegram;

import bayes.client.telegram.dto.TelegramResponse;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static bayes.common.error.ErrorCode.RECIPIENT_BLOCKED;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class TelegramErrorTranslatorTest {

    private static TelegramResponse 오류_응답(int errorCode, String description, Integer retryAfter) {
        TelegramResponse.Parameters parameters = retryAfter == null
                ? null
                : new TelegramResponse.Parameters(retryAfter);
        return new TelegramResponse(false, errorCode, description, parameters);
    }

    private static void 결과가_같다(ExternalSourceException e, ErrorCode errorCode, boolean retryable) {
        assertSoftly(s -> {
            s.assertThat(e.getErrorCode()).isEqualTo(errorCode);
            s.assertThat(e.getSource()).isEqualTo(ExternalSource.TELEGRAM);
            s.assertThat(e.isRetryable()).isEqualTo(retryable);
        });
    }

    @Nested
    @DisplayName("429 호출 한도 응답이면")
    @Tag("REQ-BASE-17")
    class RateLimited {

        @Test
        void retry_after만큼_뒤에_다시_시도할_수_있는_한도_초과로_바꾼다() {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(429,
                    오류_응답(429, "Too Many Requests: retry after 5", 5));

            // then
            결과가_같다(e, EXTERNAL_RATE_LIMITED, true);
            assertSoftly(s -> s.assertThat(e.getRetryAfter()).contains(Duration.ofSeconds(5)));
        }

        @Test
        void retry_after가_없으면_대기_시간을_비워_둔다() {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(429,
                    오류_응답(429, "Too Many Requests", null));

            // then
            결과가_같다(e, EXTERNAL_RATE_LIMITED, true);
            assertSoftly(s -> s.assertThat(e.getRetryAfter()).isEmpty());
        }
    }

    @Test
    @Tag("REQ-BASE-18")
    void 응답이_403이면_재시도하지_않는_수신자_차단으로_바꾼다() {
        // when
        ExternalSourceException e = TelegramErrorTranslator.translate(403,
                오류_응답(403, "Forbidden: bot was blocked by the user", null));

        // then
        결과가_같다(e, RECIPIENT_BLOCKED, false);
    }

    @Nested
    @DisplayName("그 밖의 오류 응답이면")
    @Tag("REQ-BASE-19")
    class OtherErrors {

        @Test
        void 응답이_400이면_재시도하지_않는_응답_해석_실패로_바꾼다() {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(400,
                    오류_응답(400, "Bad Request: chat not found", null));

            // then
            결과가_같다(e, EXTERNAL_BAD_RESPONSE, false);
        }

        @ParameterizedTest
        @ValueSource(ints = {401, 404})
        void 토큰이_틀린_응답이면_재시도하지_않는_인증_실패로_바꾼다(int status) {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(status,
                    오류_응답(status, "Unauthorized", null));

            // then
            결과가_같다(e, EXTERNAL_AUTH_FAILED, false);
        }

        @ParameterizedTest
        @ValueSource(ints = {500, 502})
        @Tag("REQ-BASE-15")
        void 서버_오류면_재시도할_수_있는_일시_사용_불가로_바꾼다(int status) {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(status,
                    오류_응답(status, "Internal Server Error", null));

            // then
            결과가_같다(e, EXTERNAL_UNAVAILABLE, true);
        }

        @Test
        void 따로_정하지_않은_4xx는_재시도하지_않는_응답_해석_실패로_바꾼다() {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(409, 오류_응답(409, "Conflict", null));

            // then
            결과가_같다(e, EXTERNAL_BAD_RESPONSE, false);
        }

        @Test
        void 성공_상태인데_ok가_false면_재시도하지_않는_응답_해석_실패로_바꾼다() {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(200,
                    new TelegramResponse(false, null, null, null));

            // then
            결과가_같다(e, EXTERNAL_BAD_RESPONSE, false);
        }
    }

    @Nested
    @DisplayName("본문이 없으면 HTTP 상태만으로")
    class NoBody {

        @Test
        @Tag("REQ-BASE-17")
        void 상태가_429면_대기_시간_없는_한도_초과로_바꾼다() {
            // when
            ExternalSourceException e = TelegramErrorTranslator.translate(429, null);

            // then
            결과가_같다(e, EXTERNAL_RATE_LIMITED, true);
            assertSoftly(s -> s.assertThat(e.getRetryAfter()).isEmpty());
        }

        @Test
        @Tag("REQ-BASE-18")
        void 상태가_403이면_수신자_차단으로_바꾼다() {
            // when & then
            결과가_같다(TelegramErrorTranslator.translate(403, null), RECIPIENT_BLOCKED, false);
        }

        @Test
        @Tag("REQ-BASE-19")
        void 상태가_400이면_응답_해석_실패로_바꾼다() {
            // when & then
            결과가_같다(TelegramErrorTranslator.translate(400, null), EXTERNAL_BAD_RESPONSE, false);
        }

        @Test
        @Tag("REQ-BASE-15")
        void 상태가_503이면_일시_사용_불가로_바꾼다() {
            // when & then
            결과가_같다(TelegramErrorTranslator.translate(503, null), EXTERNAL_UNAVAILABLE, true);
        }
    }

    @Test
    @Tag("REQ-BASE-19")
    void 외부_상태에는_HTTP_상태만_담고_설명은_담지_않는다() {
        // when
        ExternalSourceException e = TelegramErrorTranslator.translate(400,
                오류_응답(400, "Bad Request: chat not found", null));

        // then
        assertSoftly(s -> {
            s.assertThat(e.getExternalStatus()).contains("400");
            s.assertThat(e.getMessage()).doesNotContain("chat not found");
        });
    }
}
