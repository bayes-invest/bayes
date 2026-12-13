package bayes.domain.market;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record DailyQuote(
        String stockCode,
        String name,
        Market market,
        LocalDate tradeDate,
        BigDecimal close,
        BigDecimal change,
        long volume) {

    public DailyQuote {
        Objects.requireNonNull(stockCode, "stockCode");
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(tradeDate, "tradeDate");
        Objects.requireNonNull(close, "close");
        Objects.requireNonNull(change, "change");
    }
}
