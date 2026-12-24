package bayes.client.publicdata;

import bayes.client.publicdata.dto.PublicDataResponse;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.market.port.CallQuota;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.exc.JacksonIOException;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

/** 공공데이터포털의 모든 서비스가 함께 쓰는 호출부: 인증키, 하루 한도, 재시도, 오류 코드 해석. */
@RequiredArgsConstructor
class PublicDataCaller {

    private static final String PARAM_SERVICE_KEY = "serviceKey";

    private static final String PARAM_PAGE = "pageNo";

    private static final String PARAM_ROWS = "numOfRows";

    private static final int FIRST_PAGE = 1;

    private static final Pattern GATEWAY_CODE = Pattern.compile("\"returnReasonCode\"\\s*:\\s*\"([0-9]{2})\"");

    private static final Pattern RESULT_CODE_FORMAT = Pattern.compile("[0-9]{2}");

    private static final String RESULT_OK = "00";

    private static final String DETAIL_EMPTY_BODY = "empty body";

    private static final String DETAIL_ROW_COUNT = "row count";

    private static final String DETAIL_RESULT_CODE = "result code";

    private static final String DETAIL_DAILY_LIMIT = "daily limit";

    private static final String DETAIL_RATE_LIMITER = "rate limiter";

    private static final String DETAIL_HTTP_PREFIX = "http=";

    private static final String DETAIL_CODE_PREFIX = "code=";

    private final RestClient restClient;
    private final Retry retry;
    private final RateLimiter rateLimiter;

    private final CallQuota callQuota;

    private final Clock clock;
    private final PublicDataProperties properties;

    /** 한 페이지로 다 받는다. rows가 모자라면 totalCount 검사에서 실패한다. */
    <T> List<T> call(
            String path,
            int rows,
            Map<String, String> query,
            ParameterizedTypeReference<PublicDataResponse<T>> type) {
        return retry.executeSupplier(() -> attempt(path, rows, query, type));
    }

    private <T> List<T> attempt(
            String path,
            int rows,
            Map<String, String> query,
            ParameterizedTypeReference<PublicDataResponse<T>> type) {
        if (!callQuota.tryAcquire(ExternalSource.PUBLIC_DATA, LocalDate.now(clock), properties.dailyLimit())) {
            throw failure(EXTERNAL_RATE_LIMITED, false, null, DETAIL_DAILY_LIMIT);
        }
        try {
            return RateLimiter
                    .decorateSupplier(rateLimiter, () -> request(path, rows, query, type))
                    .get();
        } catch (RequestNotPermitted e) {
            throw failure(EXTERNAL_RATE_LIMITED, true, null, DETAIL_RATE_LIMITER);
        }
    }

    // 인증키는 디코딩된 값을 받아 URI 변수로 넣는다. 그래야 +, /, =가 한 번만 인코딩된다
    private <T> List<T> request(
            String path,
            int rows,
            Map<String, String> query,
            ParameterizedTypeReference<PublicDataResponse<T>> type) {
        try {
            PublicDataResponse<T> response = restClient.get()
                    .uri(uri -> {
                        uri.path(path)
                                .queryParam(PARAM_SERVICE_KEY, "{" + PARAM_SERVICE_KEY + "}")
                                .queryParam(PARAM_PAGE, FIRST_PAGE)
                                .queryParam(PARAM_ROWS, rows);
                        query.keySet().forEach(name -> uri.queryParam(name, "{" + name + "}"));
                        Map<String, String> variables = new HashMap<>(query);
                        variables.put(PARAM_SERVICE_KEY, properties.apiKey());
                        return uri.build(variables);
                    })
                    .retrieve()
                    .body(type);
            return rowsOf(response);
        } catch (RestClientResponseException e) {
            throw httpFailure(e);
        } catch (ResourceAccessException e) {
            throw failure(EXTERNAL_UNAVAILABLE, true, null, e.getClass().getSimpleName());
        } catch (RestClientException e) {
            throw bodyFailure(e);
        }
    }

    // 일부만 받은 날이 정상 적재로 남지 않게 totalCount와 받은 행 수를 맞춰 본다 (REQ-DATA-14)
    private static <T> List<T> rowsOf(PublicDataResponse<T> response) {
        if (response == null || response.envelope() == null || response.envelope().header() == null) {
            throw failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_EMPTY_BODY);
        }
        String code = response.envelope().header().resultCode();
        if (!RESULT_OK.equals(code)) {
            throw codeFailure(code);
        }
        PublicDataResponse.Body<T> body = response.envelope().body();
        if (body == null || body.totalCount() == null) {
            throw failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_EMPTY_BODY);
        }
        List<T> rows = body.items() == null || body.items().item() == null ? List.of() : body.items().item();
        if (rows.size() != body.totalCount()) {
            throw failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_ROW_COUNT);
        }
        return rows;
    }

    // 포털 명세의 오류 코드표(#70). 외부 상태에는 형식을 검사한 두 자리 코드만 담는다 (rules/client.md)
    private static ExternalSourceException codeFailure(String code) {
        if (code == null || !RESULT_CODE_FORMAT.matcher(code).matches()) {
            return failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_RESULT_CODE);
        }
        return switch (code) {
            case "20", "29", "30", "31" -> failure(EXTERNAL_AUTH_FAILED, false, code, null);
            case "22" -> failure(EXTERNAL_RATE_LIMITED, false, code, null);
            case "23" -> failure(EXTERNAL_RATE_LIMITED, true, null, DETAIL_CODE_PREFIX + code);
            case "01", "04", "05" -> failure(EXTERNAL_UNAVAILABLE, true, null, DETAIL_CODE_PREFIX + code);
            default -> failure(EXTERNAL_BAD_RESPONSE, false, code, null);
        };
    }

    // 게이트웨이 오류는 본문의 returnReasonCode로 구분한다. 코드가 없거나 모르는 코드의 5xx면 HTTP 상태로 판단한다
    private static ExternalSourceException httpFailure(RestClientResponseException e) {
        Matcher gatewayCode = GATEWAY_CODE.matcher(e.getResponseBodyAsString());
        if (gatewayCode.find()) {
            ExternalSourceException byCode = codeFailure(gatewayCode.group(1));
            if (byCode.getErrorCode() != EXTERNAL_BAD_RESPONSE || !e.getStatusCode().is5xxServerError()) {
                return byCode;
            }
        }

        int status = e.getStatusCode().value();
        if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
            return failure(EXTERNAL_AUTH_FAILED, false, String.valueOf(status), null);
        }
        if (status == HttpStatus.TOO_MANY_REQUESTS.value()) {
            return failure(EXTERNAL_RATE_LIMITED, false, String.valueOf(status), null);
        }
        boolean serverError = e.getStatusCode().is5xxServerError();
        return failure(serverError ? EXTERNAL_UNAVAILABLE : EXTERNAL_BAD_RESPONSE, serverError, null,
                DETAIL_HTTP_PREFIX + status);
    }

    private static ExternalSourceException bodyFailure(RestClientException e) {
        boolean connectionLost = hasIoFailure(e);
        return failure(connectionLost ? EXTERNAL_UNAVAILABLE : EXTERNAL_BAD_RESPONSE, connectionLost, null,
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

    static ExternalSourceException failure(
            ErrorCode errorCode,
            boolean retryable,
            String externalStatus,
            String detail) {
        return new ExternalSourceException(errorCode, ExternalSource.PUBLIC_DATA, retryable, null, externalStatus,
                detail);
    }
}
