package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

public record MarketCapRatio(BigDecimal percent, LocalDate priceDate) {

    private static final int MAX_PRICE_AGE_DAYS = 10;
    private static final BigDecimal PERCENT = BigDecimal.valueOf(100);
    private static final int SCALE = 4;

    public static Optional<MarketCapRatio> of(BigDecimal amount, MarketCapBasis basis, LocalDate rceptDt) {
        if (amount == null || basis == null || !basis.hasValue() || !isUsable(basis.priceDate(), rceptDt)) {
            return Optional.empty();
        }
        BigDecimal percent = amount.multiply(PERCENT).divide(basis.marketCap(), SCALE, RoundingMode.HALF_UP);
        return Optional.of(new MarketCapRatio(percent, basis.priceDate()));
    }

    private static boolean isUsable(LocalDate priceDate, LocalDate rceptDt) {
        return priceDate.isBefore(rceptDt) && !priceDate.isBefore(rceptDt.minusDays(MAX_PRICE_AGE_DAYS));
    }
}
