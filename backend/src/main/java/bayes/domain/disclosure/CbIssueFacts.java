package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public record CbIssueFacts(BigDecimal faceAmount, BigDecimal conversionPrice, MarketCapRatio marketCapRatio)
        implements
            DisclosureFacts {

    @Override
    public Optional<BigDecimal> amountForMarketCap() {
        return Optional.ofNullable(faceAmount);
    }

    @Override
    public CbIssueFacts withMarketCapRatio(MarketCapRatio ratio) {
        return new CbIssueFacts(faceAmount, conversionPrice, ratio);
    }
}
