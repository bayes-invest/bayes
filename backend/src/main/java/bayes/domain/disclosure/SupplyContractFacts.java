package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public record SupplyContractFacts(BigDecimal contractAmount, BigDecimal salesPercent) implements DisclosureFacts {

    @Override
    public Optional<BigDecimal> amountForMarketCap() {
        return Optional.empty();
    }

    @Override
    public SupplyContractFacts withMarketCapRatio(MarketCapRatio ratio) {
        return this;
    }
}
