package bayes.client.dart;

import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.exc.JacksonIOException;

import java.io.IOException;
import java.util.Set;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

/** OpenDART의 HTTP 상태와 본문 status를 ExternalSourceException으로 바꾼다. */
final class DartFailures {

    private static final String STATUS_MAINTENANCE = "800";
    private static final String STATUS_RATE_LIMITED = "020";
    private static final Set<String> AUTH_FAILED_STATUSES = Set.of("010", "011", "012", "901");
    private static final Pattern STATUS_FORMAT = Pattern.compile("[0-9]{3}");
    private static final String STATUS_INVALID = "invalid";
    private static final String DETAIL_HTTP_PREFIX = "http=";

    private DartFailures() {
    }

    static ExternalSourceException http(RestClientResponseException e) {
        boolean serverError = e.getStatusCode().is5xxServerError();
        return transport(serverError ? EXTERNAL_UNAVAILABLE : EXTERNAL_BAD_RESPONSE, serverError,
                DETAIL_HTTP_PREFIX + e.getStatusCode().value());
    }

    static ExternalSourceException body(RestClientException e) {
        boolean connectionLost = hasIoFailure(e);
        return transport(connectionLost ? EXTERNAL_UNAVAILABLE : EXTERNAL_BAD_RESPONSE, connectionLost,
                e.getClass().getSimpleName());
    }

    private static boolean hasIoFailure(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof IOException || cause instanceof JacksonIOException) {
                return true;
            }
        }
        return false;
    }

    static ExternalSourceException transport(ErrorCode errorCode, boolean retryable, String detail) {
        return new ExternalSourceException(errorCode, ExternalSource.DART, retryable, null, null, detail);
    }

    static ExternalSourceException status(String status) {
        if (AUTH_FAILED_STATUSES.contains(status)) {
            return status(EXTERNAL_AUTH_FAILED, false, status);
        }
        if (STATUS_RATE_LIMITED.equals(status)) {
            return status(EXTERNAL_RATE_LIMITED, false, status);
        }
        if (STATUS_MAINTENANCE.equals(status)) {
            return status(EXTERNAL_UNAVAILABLE, true, status);
        }
        return status(EXTERNAL_BAD_RESPONSE, false, status);
    }

    static ExternalSourceException status(ErrorCode errorCode, boolean retryable, String status) {
        return new ExternalSourceException(errorCode, ExternalSource.DART, retryable, null, safeStatus(status));
    }

    // 외부 상태는 예외 메시지를 거쳐 관리자 알림과 로그에 남는다. 형식이 다른 원문은 담지 않는다 (#37)
    private static String safeStatus(String status) {
        return STATUS_FORMAT.matcher(status).matches() ? status : STATUS_INVALID;
    }
}
