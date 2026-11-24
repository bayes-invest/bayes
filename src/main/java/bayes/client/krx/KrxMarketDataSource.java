package bayes.client.krx;

import bayes.client.krx.dto.KrxResponse;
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
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

@RequiredArgsConstructor
public class KrxMarketDataSource implements MarketDataSource {

    private static final String HEADER_API_KEY = "AUTH_KEY";

    private static final String PARAM_BASE_DATE = "basDd";

    private static final String KOSPI_DAILY_PATH = "/svc/apis/sto/stk_bydd_trd";

    private static final String KOSDAQ_DAILY_PATH = "/svc/apis/sto/ksq_bydd_trd";

    private static final String KOSPI_BASE_INFO_PATH = "/svc/apis/sto/stk_isu_base_info";

    private static final String KOSDAQ_BASE_INFO_PATH = "/svc/apis/sto/ksq_isu_base_info";

    private static final String KOSPI_INDEX_PATH = "/svc/apis/idx/kospi_dd_trd";

    private static final String KOSDAQ_INDEX_PATH = "/svc/apis/idx/kosdaq_dd_trd";

    private static final String KOSPI_INDEX_NAME = "코스피";

    private static final String KOSDAQ_INDEX_NAME = "코스닥";

    private static final DateTimeFormatter KRX_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private static final Pattern DECIMAL_FORMAT = Pattern.compile("-?[0-9]+(\\.[0-9]+)?");

    private static final Pattern COUNT_FORMAT = Pattern.compile("[0-9]+");

    private static final String DETAIL_EMPTY_BODY = "empty body";

    private static final String DETAIL_DAILY_LIMIT = "daily limit";

    private static final String DETAIL_RATE_LIMITER = "rate limiter";

    private static final String DETAIL_INDEX_CLOSE = "index close";

    private static final String DETAIL_HTTP_PREFIX = "http=";

    private static final ParameterizedTypeReference<KrxResponse<KrxResponse.DailyTrade>> DAILY_TRADE = new ParameterizedTypeReference<>() {
    };

    private static final ParameterizedTypeReference<KrxResponse<KrxResponse.IssueBase>> ISSUE_BASE = new ParameterizedTypeReference<>() {
    };

    private static final ParameterizedTypeReference<KrxResponse<KrxResponse.IndexDaily>> INDEX_DAILY = new ParameterizedTypeReference<>() {
    };

    private final RestClient restClient;
    private final Retry retry;
    private final RateLimiter rateLimiter;

    private final CallQuota callQuota;

    private final Clock clock;
    private final KrxProperties properties;

    @Override
    public FetchResult<DailyQuote> fetchDailyQuotes(LocalDate tradeDate, Market market) {
        String path = market == Market.KOSPI ? KOSPI_DAILY_PATH : KOSDAQ_DAILY_PATH;
        List<KrxResponse.DailyTrade> rows = call(path, tradeDate, DAILY_TRADE);

        List<DailyQuote> quotes = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (KrxResponse.DailyTrade row : rows) {
            Optional<DailyQuote> quote = toQuote(row, tradeDate, market);
            if (quote.isPresent()) {
                quotes.add(quote.get());
            } else {
                skipped.add(String.valueOf(row == null ? null : row.isuCd()));
            }
        }
        return new FetchResult<>(quotes, skipped);
    }

    private <T> List<T> call(
            String path,
            LocalDate baseDate,
            ParameterizedTypeReference<KrxResponse<T>> type) {
        KrxResponse<T> response = retry.executeSupplier(() -> attempt(path, baseDate, type));
        return response.rows();
    }

    private <T> KrxResponse<T> attempt(
            String path,
            LocalDate baseDate,
            ParameterizedTypeReference<KrxResponse<T>> type) {
        if (!callQuota.tryAcquire(ExternalSource.KRX, LocalDate.now(clock), properties.dailyLimit())) {
            throw failure(EXTERNAL_RATE_LIMITED, false, null, DETAIL_DAILY_LIMIT);
        }
        try {
            return RateLimiter.decorateSupplier(rateLimiter, () -> request(path, baseDate, type)).get();
        } catch (RequestNotPermitted e) {
            throw failure(EXTERNAL_RATE_LIMITED, true, null, DETAIL_RATE_LIMITER);
        }
    }

    private <T> KrxResponse<T> request(
            String path,
            LocalDate baseDate,
            ParameterizedTypeReference<KrxResponse<T>> type) {
        try {
            KrxResponse<T> response = restClient.get()
                    .uri(uri -> uri.path(path).queryParam(PARAM_BASE_DATE, baseDate.format(KRX_DATE)).build())
                    .header(HEADER_API_KEY, properties.apiKey())
                    .retrieve()
                    .body(type);
            if (response == null || response.rows() == null) {
                throw failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_EMPTY_BODY);
            }
            return response;
        } catch (RestClientResponseException e) {
            throw httpFailure(e);
        } catch (ResourceAccessException e) {
            throw failure(EXTERNAL_UNAVAILABLE, true, null, e.getClass().getSimpleName());
        } catch (RestClientException e) {
            throw bodyFailure(e);
        }
    }

    // 외부 상태에는 HTTP 상태 숫자만 담는다. 본문 respMsg는 담지 않는다 (rules/client.md)
    private static ExternalSourceException httpFailure(RestClientResponseException e) {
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
        return new ExternalSourceException(errorCode, ExternalSource.KRX, retryable, null, externalStatus, detail);
    }

    private static Optional<DailyQuote> toQuote(KrxResponse.DailyTrade row, LocalDate tradeDate, Market market) {
        if (row == null || isBlank(row.isuCd()) || !market.name().equals(row.mktNm())
                || !tradeDate.format(KRX_DATE).equals(row.basDd()) || !isDecimal(row.tddClsprc())
                || !isDecimal(row.cmpprevddPrc()) || !isCount(row.accTrdvol())) {
            return Optional.empty();
        }
        return Optional.of(new DailyQuote(row.isuCd(), row.isuNm(), market, tradeDate,
                new BigDecimal(row.tddClsprc()), new BigDecimal(row.cmpprevddPrc()), Long.parseLong(row.accTrdvol())));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isDecimal(String value) {
        return value != null && DECIMAL_FORMAT.matcher(value).matches();
    }

    private static boolean isCount(String value) {
        return value != null && COUNT_FORMAT.matcher(value).matches();
    }

    @Override
    public Optional<IndexQuote> fetchIndex(LocalDate tradeDate, Market market) {
        String path = market == Market.KOSPI ? KOSPI_INDEX_PATH : KOSDAQ_INDEX_PATH;
        String indexName = market == Market.KOSPI ? KOSPI_INDEX_NAME : KOSDAQ_INDEX_NAME;
        List<KrxResponse.IndexDaily> rows = call(path, tradeDate, INDEX_DAILY);

        Optional<KrxResponse.IndexDaily> row = rows.stream()
                .filter(r -> r != null && indexName.equals(r.idxNm()))
                .findFirst();
        if (row.isEmpty()) {
            return Optional.empty();
        }
        if (!isDecimal(row.get().clsprcIdx())) {
            throw failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_INDEX_CLOSE);
        }
        return Optional.of(new IndexQuote(market, tradeDate, new BigDecimal(row.get().clsprcIdx())));
    }

    @Override
    public FetchResult<ListedStock> fetchListedStocks(LocalDate baseDate, Market market) {
        String path = market == Market.KOSPI ? KOSPI_BASE_INFO_PATH : KOSDAQ_BASE_INFO_PATH;
        List<KrxResponse.IssueBase> rows = call(path, baseDate, ISSUE_BASE);

        List<ListedStock> stocks = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (KrxResponse.IssueBase row : rows) {
            Optional<ListedStock> stock = toListedStock(row, market);
            if (stock.isPresent()) {
                stocks.add(stock.get());
            } else {
                skipped.add(String.valueOf(row == null ? null : row.isuSrtCd()));
            }
        }
        return new FetchResult<>(stocks, skipped);
    }

    private static Optional<ListedStock> toListedStock(KrxResponse.IssueBase row, Market market) {
        if (row == null || isBlank(row.isuSrtCd()) || !market.name().equals(row.mktTpNm())
                || !isCount(row.listShrs()) || row.listDd() == null) {
            return Optional.empty();
        }
        try {
            LocalDate listedDate = LocalDate.parse(row.listDd(), KRX_DATE);
            return Optional.of(new ListedStock(row.isuSrtCd(), row.isuAbbrv(), market, listedDate,
                    Long.parseLong(row.listShrs())));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
