package bayes.domain.market;

import java.time.LocalDate;
import java.util.Objects;

public record ListedStock(String stockCode, String name, Market market, LocalDate listedDate, long listedShares) {

    public ListedStock {
        Objects.requireNonNull(stockCode, "stockCode");
        Objects.requireNonNull(market, "market");
    }
}
