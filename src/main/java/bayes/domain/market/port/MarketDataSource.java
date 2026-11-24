package bayes.domain.market.port;

import bayes.domain.market.DailyQuote;
import bayes.domain.market.FetchResult;
import bayes.domain.market.IndexQuote;
import bayes.domain.market.ListedStock;
import bayes.domain.market.Market;

import java.time.LocalDate;
import java.util.Optional;

public interface MarketDataSource {

    /** 비거래일과 아직 제공되지 않은 날은 빈 결과다. 실패는 ExternalSourceException으로 던진다. */
    FetchResult<DailyQuote> fetchDailyQuotes(LocalDate tradeDate, Market market);

    /** 그날 지수 행이 없으면 빈 Optional이다. 실패는 ExternalSourceException으로 던진다. */
    Optional<IndexQuote> fetchIndex(LocalDate tradeDate, Market market);

    /** baseDate 기준 상장 종목이다. 실패는 ExternalSourceException으로 던진다. */
    FetchResult<ListedStock> fetchListedStocks(LocalDate baseDate, Market market);
}
