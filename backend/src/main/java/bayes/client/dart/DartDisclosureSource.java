package bayes.client.dart;

import bayes.client.dart.dto.DartListResponse;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.DisclosureCategory;
import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureArchive;
import bayes.domain.disclosure.port.DisclosureSource;
import io.github.resilience4j.retry.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.exc.JacksonIOException;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

@RequiredArgsConstructor
public class DartDisclosureSource implements DisclosureSource, DisclosureArchive {

    private static final String LIST_PATH = "/api/list.json";

    private static final String PARAM_API_KEY = "crtfc_key";

    private static final String PARAM_BEGIN_DATE = "bgn_de";

    private static final String PARAM_END_DATE = "end_de";

    private static final String PARAM_SORT = "sort";

    private static final String PARAM_SORT_METHOD = "sort_mth";

    private static final String PARAM_PAGE_NO = "page_no";

    private static final String PARAM_PAGE_COUNT = "page_count";

    private static final String PARAM_CATEGORY = "pblntf_ty";

    private static final String SORT = "date";

    private static final String SORT_METHOD = "desc";

    private static final int PAGE_COUNT = 100;

    private static final String STATUS_OK = "000";

    private static final String STATUS_NO_DATA = "013";

    private static final String STATUS_MAINTENANCE = "800";

    private static final String STATUS_RATE_LIMITED = "020";

    private static final Set<String> AUTH_FAILED_STATUSES = Set.of("010", "011", "012", "901");

    private static final DateTimeFormatter DART_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private static final Pattern STATUS_FORMAT = Pattern.compile("[0-9]{3}");

    private static final String STATUS_INVALID = "invalid";

    private static final String DETAIL_EMPTY_BODY = "empty body";

    private static final String DETAIL_MISSING_FIELD = "missing field";

    private static final String DETAIL_INVALID_RECEIPT_DATE = "rcept_dt";

    private static final String DETAIL_HTTP_PREFIX = "http=";

    private final RestClient restClient;
    private final Retry retry;
    private final DartProperties properties;

    @Override
    public DisclosurePage fetchPage(LocalDate date, int pageNo) {
        DartListResponse response = retry.executeSupplier(() -> requestList(date, null, pageNo));
        return toPage(response, pageNo);
    }

    @Override
    public DisclosurePage fetchPage(LocalDate date, DisclosureCategory category, int pageNo) {
        DartListResponse response = retry.executeSupplier(() -> requestList(date, category, pageNo));
        return toPage(response, pageNo);
    }

    private DartListResponse requestList(LocalDate date, DisclosureCategory category, int pageNo) {
        try {
            return requireBody(retrieveList(date.format(DART_DATE), category, pageNo));
        } catch (RestClientResponseException e) {
            throw httpFailure(e);
        } catch (ResourceAccessException e) {
            throw transportFailure(EXTERNAL_UNAVAILABLE, true, e.getClass().getSimpleName());
        } catch (RestClientException e) {
            throw bodyFailure(e);
        }
    }

    private DartListResponse retrieveList(String day, DisclosureCategory category, int pageNo) {
        return restClient.get()
                .uri(uri -> uri.path(LIST_PATH)
                        .queryParam(PARAM_API_KEY, properties.apiKey())
                        .queryParam(PARAM_BEGIN_DATE, day)
                        .queryParam(PARAM_END_DATE, day)
                        .queryParam(PARAM_SORT, SORT)
                        .queryParam(PARAM_SORT_METHOD, SORT_METHOD)
                        .queryParam(PARAM_PAGE_NO, pageNo)
                        .queryParam(PARAM_PAGE_COUNT, PAGE_COUNT)
                        .queryParamIfPresent(PARAM_CATEGORY,
                                Optional.ofNullable(category).map(DartDisclosureSource::codeOf))
                        .build())
                .retrieve()
                .body(DartListResponse.class);
    }

    // 개발가이드 공시검색 pblntf_ty: B 주요사항보고, D 지분공시, I 거래소공시
    private static String codeOf(DisclosureCategory category) {
        return switch (category) {
            case MAJOR_REPORT -> "B";
            case STAKE -> "D";
            case EXCHANGE -> "I";
        };
    }

    private static DartListResponse requireBody(DartListResponse response) {
        if (response == null || response.status() == null) {
            throw transportFailure(EXTERNAL_BAD_RESPONSE, false, DETAIL_EMPTY_BODY);
        }
        return response;
    }

    private static ExternalSourceException httpFailure(RestClientResponseException e) {
        boolean serverError = e.getStatusCode().is5xxServerError();
        return transportFailure(serverError ? EXTERNAL_UNAVAILABLE : EXTERNAL_BAD_RESPONSE, serverError,
                DETAIL_HTTP_PREFIX + e.getStatusCode().value());
    }

    private static ExternalSourceException bodyFailure(RestClientException e) {
        boolean connectionLost = hasIoFailure(e);
        return transportFailure(connectionLost ? EXTERNAL_UNAVAILABLE : EXTERNAL_BAD_RESPONSE, connectionLost,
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

    private static ExternalSourceException transportFailure(ErrorCode errorCode, boolean retryable, String detail) {
        return new ExternalSourceException(errorCode, ExternalSource.DART, retryable, null, null, detail);
    }

    private DisclosurePage toPage(DartListResponse response, int pageNo) {
        String status = response.status();
        if (STATUS_NO_DATA.equals(status)) {
            return new DisclosurePage(pageNo, 0, List.of());
        }
        if (!STATUS_OK.equals(status)) {
            throw statusFailure(status);
        }
        return readPage(response, pageNo);
    }

    private static ExternalSourceException statusFailure(String status) {
        if (AUTH_FAILED_STATUSES.contains(status)) {
            return statusFailure(EXTERNAL_AUTH_FAILED, false, status);
        }
        if (STATUS_RATE_LIMITED.equals(status)) {
            return statusFailure(EXTERNAL_RATE_LIMITED, false, status);
        }
        if (STATUS_MAINTENANCE.equals(status)) {
            return statusFailure(EXTERNAL_UNAVAILABLE, true, status);
        }
        return statusFailure(EXTERNAL_BAD_RESPONSE, false, status);
    }

    private static ExternalSourceException statusFailure(ErrorCode errorCode, boolean retryable, String status) {
        return new ExternalSourceException(errorCode, ExternalSource.DART, retryable, null, safeStatus(status));
    }

    // 외부 상태는 예외 메시지를 거쳐 관리자 알림과 로그에 남는다. 형식이 다른 원문은 담지 않는다 (#37)
    private static String safeStatus(String status) {
        return STATUS_FORMAT.matcher(status).matches() ? status : STATUS_INVALID;
    }

    private static DisclosurePage readPage(DartListResponse response, int pageNo) {
        if (response.totalPage() == null || response.list() == null || hasMissingKey(response.list())) {
            throw badBody(response.status(), DETAIL_MISSING_FIELD);
        }
        try {
            List<RawDisclosure> rows = response.list().stream().map(DartDisclosureSource::toRaw).toList();
            return new DisclosurePage(pageNo, response.totalPage(), rows);
        } catch (DateTimeParseException e) {
            throw badBody(response.status(), DETAIL_INVALID_RECEIPT_DATE);
        }
    }

    private static boolean hasMissingKey(List<DartListResponse.Item> items) {
        return items.stream().anyMatch(item -> item == null || item.rceptNo() == null || item.rceptDt() == null);
    }

    private static ExternalSourceException badBody(String status, String detail) {
        return new ExternalSourceException(EXTERNAL_BAD_RESPONSE, ExternalSource.DART, false, null, status, detail);
    }

    private static RawDisclosure toRaw(DartListResponse.Item item) {
        return new RawDisclosure(item.rceptNo(), item.corpCode(), item.corpName(), item.stockCode(), item.corpCls(),
                item.reportNm(), item.flrNm(), LocalDate.parse(item.rceptDt(), DART_DATE), item.rm());
    }
}
