package bayes.domain.stats;

import bayes.domain.market.Market;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class EventReturnCalculator {

    private static final int ESTIMATION_FROM = -250;
    private static final int LAST_WINDOW = 20;
    private static final int PREVIOUS_DAY = -1;
    private static final double CHANGE_SCALE = 1e12;

    private EventReturnCalculator() {
    }

    public static EventReturn calculate(EventInput input) {
        LocalDate d0 = input.d0();
        TradingDays days = input.days();
        boolean complete = days.shift(d0, LAST_WINDOW).isPresent();
        List<PriceBar> bars = input.stockBars().stream().filter(bar -> days.contains(bar.tradeDate())).toList();

        // REQ-STAT-40: 공시 당시 시장은 D0 행의 시장. 행이 없으면 NO_PRICE
        PriceBar d0Bar = bars.stream().filter(bar -> bar.tradeDate().equals(d0)).findFirst().orElse(null);
        if (d0Bar == null) {
            return excluded(d0, null, ExcludedReason.NO_PRICE, complete);
        }
        Market market = d0Bar.market();
        // PLAN-50 D5: 달력이 D-250까지 닿지 않으면(수집 시작 전) 추정 불가
        if (days.shift(d0, ESTIMATION_FROM).isEmpty()) {
            return excluded(d0, market, ExcludedReason.NO_ESTIMATION, complete);
        }

        // REQ-STAT-06, 40: 기준 지수는 D0 시장의 지수를 전 구간에 쓴다
        Map<LocalDate, Double> stockReturns = DailyReturns.of(bars, days);
        Map<LocalDate, Double> marketReturns = DailyReturns.ofIndex(input.indexQuotes(), market, days);
        MarketModel model = MarketModel.estimate(d0, stockReturns, marketReturns, days);

        Window window = new Window(d0, days, stockReturns, marketReturns, model);
        Cars car = new Cars(window.car(0, 0), window.car(0, 1), window.car(0, 5), window.car(0, 20));
        Cars carFromPrev = new Cars(window.car(PREVIOUS_DAY, 0), window.car(PREVIOUS_DAY, 1),
                window.car(PREVIOUS_DAY, 5), window.car(PREVIOUS_DAY, 20));
        PriceChanges change = new PriceChanges(window.change(0), window.change(1), window.change(5), window.change(20));
        return new EventReturn(d0, market, model.model(), car, carFromPrev, change, screeningReason(input), complete);
    }

    private static EventReturn excluded(LocalDate d0, Market market, ExcludedReason reason, boolean complete) {
        return new EventReturn(d0, market, null, Cars.empty(), Cars.empty(), PriceChanges.empty(), reason,
                complete);
    }

    private static ExcludedReason screeningReason(EventInput input) {
        if (input.duplicate()) {
            return ExcludedReason.DUPLICATE;
        }
        return input.contaminated() ? ExcludedReason.CONTAMINATED : null;
    }

    private record Window(
            LocalDate d0,
            TradingDays days,
            Map<LocalDate, Double> stockReturns,
            Map<LocalDate, Double> marketReturns,
            MarketModel model) {

        /** 명세 §10.3 (REQ-STAT-09, 10): 창 안 거래일의 초과수익률 합. 수익률이 없는 날이 하나라도 있거나 달력이 닿지 않으면 null. */
        Double car(int fromOffset, int toOffset) {
            double sum = 0;
            for (int offset = fromOffset; offset <= toOffset; offset++) {
                LocalDate date = days.shift(d0, offset).orElse(null);
                if (date == null) {
                    return null;
                }
                Double stock = stockReturns.get(date);
                Double market = marketReturns.get(date);
                if (stock == null || market == null) {
                    return null;
                }
                sum += model.abnormal(stock, market);
            }
            return sum;
        }

        // REQ-STAT-41: RET(0, +k) = Π(1 + r_t) − 1. 같은 창의 CAR가 null이면 null.
        // 곱셈 오차로 정확히 0%, −5%인 값이 구간 경계를 넘지 않게 소수 12자리로 맞춘다 (REQ-STAT-42)
        Double change(int toOffset) {
            if (car(0, toOffset) == null) {
                return null;
            }
            double growth = 1;
            for (int offset = 0; offset <= toOffset; offset++) {
                growth *= 1 + stockReturns.get(days.shift(d0, offset).orElseThrow());
            }
            return Math.round((growth - 1) * CHANGE_SCALE) / CHANGE_SCALE;
        }
    }
}
