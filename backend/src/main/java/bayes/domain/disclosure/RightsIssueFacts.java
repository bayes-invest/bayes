package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public record RightsIssueFacts(
        BigDecimal totalAmount,
        BigDecimal facility,
        BigDecimal businessAcquisition,
        BigDecimal operation,
        BigDecimal debtRepayment,
        BigDecimal securitiesAcquisition,
        BigDecimal other,
        MarketCapRatio marketCapRatio) implements DisclosureFacts {

    @Override
    public Optional<BigDecimal> amountForMarketCap() {
        return Optional.ofNullable(totalAmount);
    }

    @Override
    public RightsIssueFacts withMarketCapRatio(MarketCapRatio ratio) {
        return new RightsIssueFacts(totalAmount, facility, businessAcquisition, operation, debtRepayment,
                securitiesAcquisition, other, ratio);
    }
}
