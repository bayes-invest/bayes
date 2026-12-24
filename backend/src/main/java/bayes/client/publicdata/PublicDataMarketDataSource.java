package bayes.client.publicdata;

import bayes.client.publicdata.dto.PublicDataResponse;
import bayes.domain.market.DailyQuote;
import bayes.domain.market.FetchResult;
import bayes.domain.market.IndexQuote;
import bayes.domain.market.ListedStock;
import bayes.domain.market.Market;
import bayes.domain.market.port.MarketDataSource;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;

@RequiredArgsConstructor
public class PublicDataMarketDataSource implements MarketDataSource {

    private static final String STOCK_PRICE_PATH = "/1160100/GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3";

    private static final String INDEX_PRICE_PATH = "/1160100/GetMarketIndexInfoService_V3/getStockMarketIndex_V3";

    private static final String PARAM_RESULT_TYPE = "resultType";

    private static final String PARAM_BASE_DATE = "basDt";

    private static final String PARAM_MARKET = "mrktCls";

    private static final String PARAM_INDEX_NAME = "idxNm";

    private static final String JSON = "json";

    // 한 시장의 하루 종목 수(약 1,800)보다 넉넉한 값이라 한 번에 받는다. 모자라면 totalCount 검사에서 실패한다
    private static final int ROWS = 5000;

    private static final String KOSPI_INDEX_NAME = "코스피";

    private static final String KOSDAQ_INDEX_NAME = "코스닥";

    private static final DateTimeFormatter BASE_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    // 소수는 ".54", "-.55"처럼 앞의 0 없이 올 수 있다
    private static final Pattern DECIMAL_FORMAT = Pattern.compile("-?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+)");

    private static final Pattern COUNT_FORMAT = Pattern.compile("[0-9]+");

    private static final String DETAIL_INDEX_CLOSE = "index close";

    private static final ParameterizedTypeReference<PublicDataResponse<PublicDataResponse.StockPrice>> STOCK_PRICE = new ParameterizedTypeReference<>() {
    };

    private static final ParameterizedTypeReference<PublicDataResponse<PublicDataResponse.IndexPrice>> INDEX_PRICE = new ParameterizedTypeReference<>() {
    };

    private final PublicDataCaller caller;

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
        return caller.call(path, ROWS, Map.of(PARAM_RESULT_TYPE, JSON, PARAM_BASE_DATE, baseDate.format(BASE_DATE),
                filterName, filterValue), type);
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
            throw PublicDataCaller.failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_INDEX_CLOSE);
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
