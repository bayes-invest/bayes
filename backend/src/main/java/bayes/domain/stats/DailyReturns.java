package bayes.domain.stats;

import bayes.domain.market.IndexQuote;
import bayes.domain.market.Market;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class DailyReturns {

    private DailyReturns() {
    }

    /** 수익률을 낼 수 없는 날(기준가가 다시 정해진 날, 정지일)은 키가 없다. */
    public static Map<LocalDate, Double> of(List<PriceBar> bars, TradingDays days) {
        Map<LocalDate, PriceBar> dateToBar = new HashMap<>();
        for (PriceBar bar : bars) {
            dateToBar.put(bar.tradeDate(), bar);
        }

        Map<LocalDate, Double> returns = new HashMap<>();
        for (PriceBar bar : bars) {
            stockReturn(bar, dateToBar, days).ifPresent(value -> returns.put(bar.tradeDate(), value));
        }
        return returns;
    }

    private static Optional<Double> stockReturn(PriceBar bar, Map<LocalDate, PriceBar> dateToBar, TradingDays days) {
        // REQ-STAT-10: 정지일(거래량 0)은 수익률이 없다
        if (bar.volume() == 0 || !days.contains(bar.tradeDate())) {
            return Optional.empty();
        }
        // REQ-STAT-39: 직전 거래일에 그 종목 행이 없으면 기준가가 다시 정해진 날이다
        PriceBar previous = days.previousBefore(bar.tradeDate()).map(dateToBar::get).orElse(null);
        if (previous == null) {
            return Optional.empty();
        }
        // REQ-STAT-37: 종가 / (종가 - 전일대비) - 1
        BigDecimal base = bar.close().subtract(bar.change());
        if (base.signum() <= 0) {
            return Optional.empty();
        }
        // REQ-STAT-39: 기준가가 직전 종가와 다르고 직전 거래량이 0이면 정지 뒤 재상장
        if (base.compareTo(previous.close()) != 0 && previous.volume() == 0) {
            return Optional.empty();
        }
        return Optional.of(ratio(bar.close(), base));
    }

    /** 지수 수익률. 직전 거래일 지수가 없으면 그날은 키가 없다. */
    public static Map<LocalDate, Double> ofIndex(List<IndexQuote> quotes, Market market, TradingDays days) {
        Map<LocalDate, BigDecimal> dateToClose = new HashMap<>();
        for (IndexQuote quote : quotes) {
            if (quote.market() == market) {
                dateToClose.put(quote.tradeDate(), quote.close());
            }
        }

        Map<LocalDate, Double> returns = new HashMap<>();
        for (Map.Entry<LocalDate, BigDecimal> entry : dateToClose.entrySet()) {
            if (!days.contains(entry.getKey())) {
                continue;
            }
            BigDecimal previous = days.previousBefore(entry.getKey()).map(dateToClose::get).orElse(null);
            if (previous != null && previous.signum() > 0) {
                returns.put(entry.getKey(), ratio(entry.getValue(), previous));
            }
        }
        return returns;
    }

    private static double ratio(BigDecimal numerator, BigDecimal denominator) {
        return numerator.divide(denominator, MathContext.DECIMAL64).doubleValue() - 1;
    }
}
