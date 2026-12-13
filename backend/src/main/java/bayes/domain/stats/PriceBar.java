package bayes.domain.stats;

import bayes.domain.market.Market;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** 한 종목의 하루 일별매매정보. */
public record PriceBar(LocalDate tradeDate, Market market, BigDecimal close, BigDecimal change, long volume) {

    public PriceBar {
        Objects.requireNonNull(tradeDate, "tradeDate");
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(close, "close");
        Objects.requireNonNull(change, "change");
    }
}
