package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public record BonusIssueFacts(BigDecimal commonPerShare, BigDecimal otherPerShare) implements DisclosureFacts {

    @Override
    public Optional<BigDecimal> amountForMarketCap() {
        return Optional.empty();
    }

    @Override
    public BonusIssueFacts withMarketCapRatio(MarketCapRatio ratio) {
        return this;
    }
}
