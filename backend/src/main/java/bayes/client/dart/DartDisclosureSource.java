package bayes.client.dart;

import bayes.client.dart.dto.DartListResponse;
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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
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

    private static final DateTimeFormatter DART_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private static final String DETAIL_EMPTY_BODY = "empty body";

    private static final String DETAIL_MISSING_FIELD = "missing field";

    private static final String DETAIL_INVALID_RECEIPT_DATE = "rcept_dt";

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
            throw DartFailures.http(e);
        } catch (ResourceAccessException e) {
            throw DartFailures.transport(EXTERNAL_UNAVAILABLE, true, e.getClass().getSimpleName());
        } catch (RestClientException e) {
            throw DartFailures.body(e);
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
            throw DartFailures.transport(EXTERNAL_BAD_RESPONSE, false, DETAIL_EMPTY_BODY);
        }
        return response;
    }

    private DisclosurePage toPage(DartListResponse response, int pageNo) {
        String status = response.status();
        if (STATUS_NO_DATA.equals(status)) {
            return new DisclosurePage(pageNo, 0, List.of());
        }
        if (!STATUS_OK.equals(status)) {
            throw DartFailures.status(status);
        }
        return readPage(response, pageNo);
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
