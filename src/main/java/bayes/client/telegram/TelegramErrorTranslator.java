package bayes.client.telegram;

import bayes.client.telegram.dto.TelegramResponse;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;

import java.time.Duration;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static bayes.common.error.ErrorCode.RECIPIENT_BLOCKED;

// 텔레그램 오류 응답의 해석 (명세 §6.2). 관리자 봇과 서비스 봇 발송이 함께 쓴다.
// 외부 상태에는 HTTP 상태만 담는다. description은 길이와 내용이 일정하지 않아 담지 않는다
public final class TelegramErrorTranslator {

    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;
    private static final int NOT_FOUND = 404;
    private static final int TOO_MANY_REQUESTS = 429;
    private static final int SERVER_ERROR_MIN = 500;

    private TelegramErrorTranslator() {
    }

    public static ExternalSourceException translate(int httpStatus, TelegramResponse body) {
        if (httpStatus == TOO_MANY_REQUESTS) {
            return failure(EXTERNAL_RATE_LIMITED, true, retryAfterOf(body), httpStatus);
        }
        if (httpStatus == FORBIDDEN) {
            return failure(RECIPIENT_BLOCKED, false, null, httpStatus);
        }
        if (httpStatus == UNAUTHORIZED || httpStatus == NOT_FOUND) {
            return failure(EXTERNAL_AUTH_FAILED, false, null, httpStatus);
        }
        if (httpStatus >= SERVER_ERROR_MIN) {
            return failure(EXTERNAL_UNAVAILABLE, true, null, httpStatus);
        }
        // 400, 그 밖의 4xx, 2xx인데 ok=false
        return failure(EXTERNAL_BAD_RESPONSE, false, null, httpStatus);
    }

    private static Duration retryAfterOf(TelegramResponse body) {
        if (body == null || body.parameters() == null || body.parameters().retryAfter() == null) {
            return null;
        }
        return Duration.ofSeconds(body.parameters().retryAfter());
    }

    private static ExternalSourceException failure(
            ErrorCode errorCode,
            boolean retryable,
            Duration retryAfter,
            int httpStatus) {
        return new ExternalSourceException(errorCode, ExternalSource.TELEGRAM, retryable, retryAfter,
                String.valueOf(httpStatus));
    }
}
