package bayes.domain.fixture;

import bayes.domain.market.IndexQuote;
import bayes.domain.market.Market;
import bayes.domain.stats.PriceBar;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 사건 하나의 가상 시세. 종목 수익률 = alpha + beta × (D0 시장 지수 수익률) + 초과수익률(offset별). 초과수익률을 주지 않은 날은 0이라 추정 구간에서 시장모형이 정확히 맞는다.
 * offset은 D0 기준 거래일 차이다.
 */
public final class EventSeriesFixture {

    private static final int PRICE_SCALE = 10;

    private final List<LocalDate> days;
    private final int d0Index;
    private final Map<Integer, Double> offsetToAbnormal = new HashMap<>();
    private final Set<Integer> haltedOffsets = new HashSet<>();
    private final Set<Integer> droppedOffsets = new HashSet<>();
    private double alpha = 0.0005;
    private double beta = 1.2;
    private Market d0Market = Market.KOSDAQ;
    private Integer listedOffset;
    private Integer movedToKospiOffset;

    private EventSeriesFixture(List<LocalDate> days, int d0Index) {
        this.days = days;
        this.d0Index = d0Index;
    }

    /** days의 d0Index번째 날이 D0다. */
    public static EventSeriesFixture around(List<LocalDate> days, int d0Index) {
        return new EventSeriesFixture(days, d0Index);
    }

    public EventSeriesFixture model(double alpha, double beta) {
        this.alpha = alpha;
        this.beta = beta;
        return this;
    }

    public EventSeriesFixture market(Market market) {
        this.d0Market = market;
        return this;
    }

    public EventSeriesFixture abnormal(int offset, double value) {
        offsetToAbnormal.put(offset, value);
        return this;
    }

    /** 그날 거래량 0, 가격 그대로. */
    public EventSeriesFixture halt(int offset) {
        haltedOffsets.add(offset);
        return this;
    }

    /** 그날 종목 행이 없다. */
    public EventSeriesFixture drop(int offset) {
        droppedOffsets.add(offset);
        return this;
    }

    /** 이 날부터 종목 행이 있다(신규 상장). */
    public EventSeriesFixture listedAt(int offset) {
        this.listedOffset = offset;
        return this;
    }

    /** 이 날부터 행의 시장이 KOSPI다. 그 전은 KOSDAQ. 수익률은 처음부터 KOSPI 지수를 따른다. */
    public EventSeriesFixture movedToKospiAt(int offset) {
        this.movedToKospiOffset = offset;
        this.d0Market = Market.KOSPI;
        return this;
    }

    public LocalDate d0() {
        return days.get(d0Index);
    }

    public LocalDate day(int offset) {
        return days.get(d0Index + offset);
    }

    public static double kospiReturn(int index) {
        return 0.01 * Math.sin(0.7 * index);
    }

    public static double kosdaqReturn(int index) {
        return 0.012 * Math.cos(0.3 * index) + 0.001;
    }

    public List<IndexQuote> indexQuotes() {
        List<IndexQuote> quotes = new ArrayList<>();
        double kospi = 2500;
        double kosdaq = 800;
        for (int i = 0; i < days.size(); i++) {
            if (i > 0) {
                kospi *= 1 + kospiReturn(i);
                kosdaq *= 1 + kosdaqReturn(i);
            }
            quotes.add(new IndexQuote(Market.KOSPI, days.get(i), scaled(kospi)));
            quotes.add(new IndexQuote(Market.KOSDAQ, days.get(i), scaled(kosdaq)));
        }
        return quotes;
    }

    public List<PriceBar> stockBars() {
        List<PriceBar> bars = new ArrayList<>();
        int first = listedOffset == null ? 0 : d0Index + listedOffset;
        BigDecimal previous = null;
        double close = 10000;
        for (int i = first; i < days.size(); i++) {
            int offset = i - d0Index;
            boolean halted = haltedOffsets.contains(offset);
            if (previous != null && !halted) {
                double market = d0Market == Market.KOSPI ? kospiReturn(i) : kosdaqReturn(i);
                close *= 1 + alpha + beta * market + offsetToAbnormal.getOrDefault(offset, 0.0);
            }
            BigDecimal scaledClose = scaled(close);
            BigDecimal change = previous == null ? BigDecimal.ZERO : scaledClose.subtract(previous);
            previous = scaledClose;
            if (droppedOffsets.contains(offset)) {
                continue;
            }
            Market rowMarket = movedToKospiOffset != null && offset < movedToKospiOffset ? Market.KOSDAQ : d0Market;
            bars.add(new PriceBar(days.get(i), rowMarket, scaledClose, change, halted ? 0 : 1000));
        }
        return bars;
    }

    private static BigDecimal scaled(double value) {
        return BigDecimal.valueOf(value).setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    }
}
