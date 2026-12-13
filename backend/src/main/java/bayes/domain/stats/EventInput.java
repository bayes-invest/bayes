package bayes.domain.stats;

import bayes.domain.market.IndexQuote;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** 한 사건의 계산 입력. 선별 결과(duplicate, contaminated)는 EventScreening이 정한다. */
public record EventInput(
        LocalDate d0,
        List<PriceBar> stockBars,
        List<IndexQuote> indexQuotes,
        TradingDays days,
        boolean duplicate,
        boolean contaminated) {

    public EventInput {
        Objects.requireNonNull(d0, "d0");
        stockBars = List.copyOf(stockBars);
        indexQuotes = List.copyOf(indexQuotes);
        Objects.requireNonNull(days, "days");
    }
}
