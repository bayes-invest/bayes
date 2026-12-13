package bayes.domain.stats.port;

import bayes.domain.market.IndexQuote;
import bayes.domain.stats.PriceBar;

import java.time.LocalDate;
import java.util.List;

public interface PriceHistory {

    /** 양 끝을 포함한 기간의 한 종목 일봉, 거래일 오름차순. */
    List<PriceBar> stockBars(String stockCode, LocalDate from, LocalDate to);

    /** 양 끝을 포함한 기간의 코스피, 코스닥 지수 일봉, 거래일 오름차순. */
    List<IndexQuote> indexQuotes(LocalDate from, LocalDate to);
}
