package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public record MajorStakeFacts(BigDecimal holdingPercent, BigDecimal previousPercent, BigDecimal changePoint)
        implements
            DisclosureFacts {

    /** 직전 비율을 모르면 증감도 비운다. */
    public static MajorStakeFacts of(BigDecimal holdingPercent, BigDecimal previousPercent) {
        BigDecimal changePoint = previousPercent == null ? null : holdingPercent.subtract(previousPercent);
        return new MajorStakeFacts(holdingPercent, previousPercent, changePoint);
    }

    @Override
    public Optional<BigDecimal> amountForMarketCap() {
        return Optional.empty();
    }

    @Override
    public MajorStakeFacts withMarketCapRatio(MarketCapRatio ratio) {
        return this;
    }
}
