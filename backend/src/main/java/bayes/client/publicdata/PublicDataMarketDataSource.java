package bayes.client.publicdata;

import bayes.client.publicdata.dto.PublicDataResponse;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.market.DailyQuote;
import bayes.domain.market.FetchResult;
import bayes.domain.market.IndexQuote;
import bayes.domain.market.ListedStock;
import bayes.domain.market.Market;
import bayes.domain.market.port.CallQuota;
import bayes.domain.market.port.MarketDataSource;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

@RequiredArgsConstructor
public class PublicDataMarketDataSource implements MarketDataSource {

    private static final String STOCK_PRICE_PATH = "/1160100/GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3";

    private static final String INDEX_PRICE_PATH = "/1160100/GetMarketIndexInfoService_V3/getStockMarketIndex_V3";

    private static final String PARAM_SERVICE_KEY = "serviceKey";

    private static final String PARAM_RESULT_TYPE = "resultType";

    private static final String PARAM_PAGE = "pageNo";

    private static final String PARAM_ROWS = "numOfRows";

    private static final String PARAM_BASE_DATE = "basDt";

    private static final String PARAM_MARKET = "mrktCls";

    private static final String PARAM_INDEX_NAME = "idxNm";

    private static final String JSON = "json";

    private static final int FIRST_PAGE = 1;

    // 한 시장의 하루 종목 수(약 1,800)보다 넉넉한 값이라 한 번에 받는다. 모자라면 totalCount 검사에서 실패한다
    private static final int ROWS = 5000;

    private static final String KOSPI_INDEX_NAME = "코스피";

    private static final String KOSDAQ_INDEX_NAME = "코스닥";

    private static final DateTimeFormatter BASE_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    // 소수는 ".54", "-.55"처럼 앞의 0 없이 올 수 있다
    private static final Pattern DECIMAL_FORMAT = Pattern.compile("-?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+)");

    private static final Pattern COUNT_FORMAT = Pattern.compile("[0-9]+");

    private static final Pattern GATEWAY_CODE = Pattern.compile("\"returnReasonCode\"\\s*:\\s*\"([0-9]{2})\"");

    private static final Pattern RESULT_CODE_FORMAT = Pattern.compile("[0-9]{2}");

    private static final String RESULT_OK = "00";

    private static final String DETAIL_EMPTY_BODY = "empty body";

    private static final String DETAIL_ROW_COUNT = "row count";

    private static final String DETAIL_RESULT_CODE = "result code";

    private static final String DETAIL_DAILY_LIMIT = "daily limit";

    private static final String DETAIL_RATE_LIMITER = "rate limiter";

    private static final String DETAIL_INDEX_CLOSE = "index close";

    private static final String DETAIL_HTTP_PREFIX = "http=";

    private static final String DETAIL_CODE_PREFIX = "code=";

    private static final ParameterizedTypeReference<PublicDataResponse<PublicDataResponse.StockPrice>> STOCK_PRICE = new ParameterizedTypeReference<>() {
    };

    private static final ParameterizedTypeReference<PublicDataResponse<PublicDataResponse.IndexPrice>> INDEX_PRICE = new ParameterizedTypeReference<>() {
    };

    private final RestClient restClient;
    private final Retry retry;
    private final RateLimiter rateLimiter;

    private final CallQuota callQuota;

    private final Clock clock;
    private final PublicDataProperties properties;

    @Override
    public FetchResult<DailyQuote> fetchDailyQuotes(LocalDate tradeDate, Market market) {
        return fetchStocks(tradeDate, market, row -> toQuote(row, tradeDate, market));
    }

    private <R> FetchResult<R> fetchStocks(
            LocalDate baseDate,
            Market market,
            Function<PublicDataResponse.StockPrice, Optional<R>> mapper) {
        List<R> mapped = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (PublicDataResponse.StockPrice row : call(STOCK_PRICE_PATH, baseDate, PARAM_MARKET, market.name(),
                STOCK_PRICE)) {
            Optional<R> result = isRequested(row, baseDate, market) ? mapper.apply(row) : Optional.empty();
            if (result.isPresent()) {
                mapped.add(result.get());
            } else {
                skipped.add(String.valueOf(row == null ? null : row.srtnCd()));
            }
        }
        return new FetchResult<>(mapped, skipped);
    }

    private <T> List<T> call(
            String path,
            LocalDate baseDate,
            String filterName,
            String filterValue,
            ParameterizedTypeReference<PublicDataResponse<T>> type) {
        return retry.executeSupplier(() -> attempt(path, baseDate, filterName, filterValue, type));
    }

    private <T> List<T> attempt(
            String path,
            LocalDate baseDate,
            String filterName,
            String filterValue,
            ParameterizedTypeReference<PublicDataResponse<T>> type) {
        if (!callQuota.tryAcquire(ExternalSource.PUBLIC_DATA, LocalDate.now(clock), properties.dailyLimit())) {
            throw failure(EXTERNAL_RATE_LIMITED, false, null, DETAIL_DAILY_LIMIT);
        }
        try {
            return RateLimiter
                    .decorateSupplier(rateLimiter, () -> request(path, baseDate, filterName, filterValue, type))
                    .get();
        } catch (RequestNotPermitted e) {
            throw failure(EXTERNAL_RATE_LIMITED, true, null, DETAIL_RATE_LIMITER);
        }
    }

    // 인증키는 디코딩된 값을 받아 URI 변수로 넣는다. 그래야 +, /, =가 한 번만 인코딩된다
    private <T> List<T> request(
            String path,
            LocalDate baseDate,
            String filterName,
            String filterValue,
            ParameterizedTypeReference<PublicDataResponse<T>> type) {
        try {
            PublicDataResponse<T> response = restClient.get()
                    .uri(uri -> uri.path(path)
                            .queryParam(PARAM_SERVICE_KEY, "{key}")
                            .queryParam(PARAM_RESULT_TYPE, JSON)
                            .queryParam(PARAM_PAGE, FIRST_PAGE)
                            .queryParam(PARAM_ROWS, ROWS)
                            .queryParam(PARAM_BASE_DATE, baseDate.format(BASE_DATE))
                            .queryParam(filterName, "{filter}")
                            .build(properties.apiKey(), filterValue))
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

    private static ExternalSourceException failure(
            ErrorCode errorCode,
            boolean retryable,
            String externalStatus,
            String detail) {
        return new ExternalSourceException(errorCode, ExternalSource.PUBLIC_DATA, retryable, null, externalStatus,
                detail);
    }

    private static boolean isRequested(PublicDataResponse.StockPrice row, LocalDate baseDate, Market market) {
        return row != null && row.srtnCd() != null && !row.srtnCd().isBlank() && market.name().equals(row.mrktCtg())
                && baseDate.format(BASE_DATE).equals(row.basDt());
    }

    private static Optional<DailyQuote> toQuote(
            PublicDataResponse.StockPrice row,
            LocalDate tradeDate,
            Market market) {
        if (!isDecimal(row.clpr()) || !isDecimal(row.vs()) || !isCount(row.trqu())) {
            return Optional.empty();
        }
        return Optional.of(new DailyQuote(row.srtnCd(), row.itmsNm(), market, tradeDate, new BigDecimal(row.clpr()),
                new BigDecimal(row.vs()), Long.parseLong(row.trqu())));
    }

    private static boolean isDecimal(String value) {
        return value != null && DECIMAL_FORMAT.matcher(value).matches();
    }

    private static boolean isCount(String value) {
        return value != null && COUNT_FORMAT.matcher(value).matches();
    }

    @Override
    public Optional<IndexQuote> fetchIndex(LocalDate tradeDate, Market market) {
        String indexName = market == Market.KOSPI ? KOSPI_INDEX_NAME : KOSDAQ_INDEX_NAME;
        Optional<PublicDataResponse.IndexPrice> row = call(INDEX_PRICE_PATH, tradeDate, PARAM_INDEX_NAME, indexName,
                INDEX_PRICE).stream()
                .filter(r -> r != null && indexName.equals(r.idxNm())
                        && tradeDate.format(BASE_DATE).equals(r.basDt()))
                .findFirst();
        if (row.isEmpty()) {
            return Optional.empty();
        }
        if (!isDecimal(row.get().clpr())) {
            throw failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_INDEX_CLOSE);
        }
        return Optional.of(new IndexQuote(market, tradeDate, new BigDecimal(row.get().clpr())));
    }

    // 그날 시세 응답에 종목, 시장, 상장주식수가 모두 있어 종목정보 API를 따로 부르지 않는다 (PLAN-70)
    @Override
    public FetchResult<ListedStock> fetchListedStocks(LocalDate baseDate, Market market) {
        return fetchStocks(baseDate, market, row -> toListedStock(row, market));
    }

    private static Optional<ListedStock> toListedStock(PublicDataResponse.StockPrice row, Market market) {
        if (!isCount(row.lstgStCnt())) {
            return Optional.empty();
        }
        return Optional.of(new ListedStock(row.srtnCd(), row.itmsNm(), market, Long.parseLong(row.lstgStCnt())));
    }
}
