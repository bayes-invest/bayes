package bayes.domain.market;

import java.util.Objects;

public record ListedStock(String stockCode, String name, Market market, long listedShares) {

    public ListedStock {
        Objects.requireNonNull(stockCode, "stockCode");
        Objects.requireNonNull(market, "market");
    }
}
