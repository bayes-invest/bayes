package bayes.domain.market;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record IndexQuote(Market market, LocalDate tradeDate, BigDecimal close) {

    public IndexQuote {
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(tradeDate, "tradeDate");
        Objects.requireNonNull(close, "close");
    }
}
