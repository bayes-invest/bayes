package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MarketCapBasis(LocalDate priceDate, BigDecimal close, Long listedShares) {

    boolean hasValue() {
        return close != null && listedShares != null && close.signum() > 0 && listedShares > 0;
    }

    BigDecimal marketCap() {
        return close.multiply(BigDecimal.valueOf(listedShares));
    }
}
