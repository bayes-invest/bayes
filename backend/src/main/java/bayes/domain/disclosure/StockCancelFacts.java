package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public record StockCancelFacts(BigDecimal amount, BigDecimal commonShares, BigDecimal otherShares)
        implements
            DisclosureFacts {

    @Override
    public Optional<BigDecimal> amountForMarketCap() {
        return Optional.empty();
    }

    @Override
    public StockCancelFacts withMarketCapRatio(MarketCapRatio ratio) {
        return this;
    }
}
