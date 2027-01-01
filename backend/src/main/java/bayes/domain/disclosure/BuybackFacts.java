package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public record BuybackFacts(BigDecimal plannedAmount, MarketCapRatio marketCapRatio) implements DisclosureFacts {

    @Override
    public Optional<BigDecimal> amountForMarketCap() {
        return Optional.ofNullable(plannedAmount);
    }

    @Override
    public BuybackFacts withMarketCapRatio(MarketCapRatio ratio) {
        return new BuybackFacts(plannedAmount, ratio);
    }
}
