package bayes.module.web;

import bayes.common.error.ErrorCode;
import org.springframework.http.HttpStatus;

public final class ApiErrorStatus {

    private ApiErrorStatus() {
    }

    public static HttpStatus of(ErrorCode errorCode) {
        return switch (errorCode) {
            case DISCLOSURE_NOT_FOUND, STOCK_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case EXTERNAL_AUTH_FAILED, EXTERNAL_RATE_LIMITED, EXTERNAL_UNAVAILABLE, EXTERNAL_BAD_RESPONSE,
                    EXTERNAL_NOT_FOUND ->
                HttpStatus.SERVICE_UNAVAILABLE;
            case INVALID_INPUT, ILLEGAL_STATE_TRANSITION, INTERNAL_ERROR, RECIPIENT_BLOCKED,
                    WATCHLIST_LIMIT_EXCEEDED, UNKNOWN_STOCK_QUERY ->
                HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }
}
