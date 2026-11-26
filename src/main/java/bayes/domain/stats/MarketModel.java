package bayes.domain.stats;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 시장조정모형은 alpha 0, beta 1이다. */
public record MarketModel(EventModel model, double alpha, double beta, int observations) {

    private static final int ESTIMATION_FROM = -250;
    private static final int ESTIMATION_TO = -30;
    private static final int MIN_OBSERVATIONS = 120;

    /** 추정 구간은 D0 기준으로 잡는다. 달력이 D-250까지 닿는지는 부르는 쪽이 확인한다. */
    public static MarketModel estimate(
            LocalDate d0,
            Map<LocalDate, Double> stockReturns,
            Map<LocalDate, Double> marketReturns,
            TradingDays days) {
        List<double[]> pairs = estimationPairs(d0, stockReturns, marketReturns, days);
        int n = pairs.size();
        // 명세 §10.3 (REQ-STAT-08): 유효 관측치 120일 미만이면 시장조정모형
        if (n < MIN_OBSERVATIONS) {
            return marketAdjusted(n);
        }

        // 명세 §10.3 (REQ-STAT-07): OLS 시장모형 R_i = alpha + beta × R_m
        double meanX = 0;
        double meanY = 0;
        for (double[] pair : pairs) {
            meanX += pair[0];
            meanY += pair[1];
        }
        meanX /= n;
        meanY /= n;
        double sxx = 0;
        double sxy = 0;
        for (double[] pair : pairs) {
            sxx += (pair[0] - meanX) * (pair[0] - meanX);
            sxy += (pair[0] - meanX) * (pair[1] - meanY);
        }
        if (sxx == 0) {
            return marketAdjusted(n);
        }
        double beta = sxy / sxx;
        return new MarketModel(EventModel.MARKET_MODEL, meanY - beta * meanX, beta, n);
    }

    /** 명세 §10.3 (REQ-STAT-07, 13): D-250 ~ D-30(양 끝 포함)에 종목과 지수 수익률이 모두 있는 날. D0 뒤 값은 보지 않는다. */
    private static List<double[]> estimationPairs(
            LocalDate d0,
            Map<LocalDate, Double> stockReturns,
            Map<LocalDate, Double> marketReturns,
            TradingDays days) {
        List<double[]> pairs = new ArrayList<>();
        for (int offset = ESTIMATION_FROM; offset <= ESTIMATION_TO; offset++) {
            LocalDate date = days.shift(d0, offset).orElse(null);
            if (date == null) {
                continue;
            }
            Double stock = stockReturns.get(date);
            Double market = marketReturns.get(date);
            if (stock != null && market != null) {
                pairs.add(new double[]{market, stock});
            }
        }
        return pairs;
    }

    private static MarketModel marketAdjusted(int observations) {
        return new MarketModel(EventModel.MARKET_ADJ, 0, 1, observations);
    }

    public double abnormal(double stockReturn, double marketReturn) {
        return stockReturn - (alpha + beta * marketReturn);
    }
}
