package bayes.domain.stats;

import bayes.domain.fixture.TradingDaysFixture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-STAT-07")
@Tag("REQ-STAT-08")
@Tag("REQ-STAT-13")
class MarketModelTest {

    private static final int D0_INDEX = 300;
    private static final double ALPHA = 0.0007;
    private static final double BETA = 1.3;

    private final List<LocalDate> list = TradingDaysFixture.이년치_평일();
    private final TradingDays days = TradingDays.of(list);
    private final LocalDate d0 = list.get(D0_INDEX);

    private LocalDate day(int offset) {
        return list.get(D0_INDEX + offset);
    }

    private static double market(int index) {
        return 0.01 * Math.sin(0.7 * index) + 0.002 * Math.cos(2.1 * index);
    }

    /** D-260 ~ D+20 전 구간에서 종목 = ALPHA + BETA × 시장. */
    private Map<LocalDate, Double> marketReturns() {
        Map<LocalDate, Double> returns = new HashMap<>();
        for (int offset = -260; offset <= 20; offset++) {
            returns.put(day(offset), market(D0_INDEX + offset));
        }
        return returns;
    }

    private Map<LocalDate, Double> exactStockReturns(int fromOffset, int toOffset) {
        Map<LocalDate, Double> returns = new HashMap<>();
        for (int offset = fromOffset; offset <= toOffset; offset++) {
            returns.put(day(offset), ALPHA + BETA * market(D0_INDEX + offset));
        }
        return returns;
    }

    @Test
    void 추정_구간의_수익률로_OLS_알파와_베타를_구한다() {
        // when
        MarketModel model = MarketModel.estimate(d0, exactStockReturns(-250, -30), marketReturns(), days);

        // then
        assertSoftly(s -> {
            s.assertThat(model.model()).isEqualTo(EventModel.MARKET_MODEL);
            s.assertThat(model.alpha()).isCloseTo(ALPHA, within(1e-12));
            s.assertThat(model.beta()).isCloseTo(BETA, within(1e-9));
            s.assertThat(model.observations()).isEqualTo(221);
        });
    }

    @Test
    void 추정_구간은_D마이너스250부터_D마이너스30까지이고_그_바깥_값은_쓰지_않는다() {
        // given: D-251과 D-29에만 시장모형에서 크게 벗어난 값
        Map<LocalDate, Double> stock = exactStockReturns(-260, -1);
        stock.put(day(-251), 0.5);
        stock.put(day(-29), -0.5);

        // when
        MarketModel model = MarketModel.estimate(d0, stock, marketReturns(), days);

        // then
        assertSoftly(s -> {
            s.assertThat(model.alpha()).isCloseTo(ALPHA, within(1e-12));
            s.assertThat(model.beta()).isCloseTo(BETA, within(1e-9));
            s.assertThat(model.observations()).isEqualTo(221);
        });
    }

    @Test
    void 추정_구간의_양_끝_D마이너스250과_D마이너스30은_관측치에_들어간다() {
        // given: 양 끝 이틀만 있으면 관측치 2
        Map<LocalDate, Double> stock = exactStockReturns(-250, -250);
        stock.putAll(exactStockReturns(-30, -30));

        // when & then
        assertThat(MarketModel.estimate(d0, stock, marketReturns(), days).observations()).isEqualTo(2);
    }

    @Test
    void D0_이후_수익률을_바꿔도_추정값이_같다() {
        // given
        Map<LocalDate, Double> stock = exactStockReturns(-250, -30);
        MarketModel before = MarketModel.estimate(d0, stock, marketReturns(), days);
        for (int offset = 0; offset <= 20; offset++) {
            stock.put(day(offset), 0.3);
        }

        // when
        MarketModel after = MarketModel.estimate(d0, stock, marketReturns(), days);

        // then
        assertThat(after).isEqualTo(before);
    }

    @Test
    void 유효_관측치가_120일이면_시장모형이다() {
        // given: 종목 수익률이 D-149 ~ D-30의 120일만 있다
        Map<LocalDate, Double> stock = exactStockReturns(-149, -30);

        // when
        MarketModel model = MarketModel.estimate(d0, stock, marketReturns(), days);

        // then
        assertSoftly(s -> {
            s.assertThat(model.model()).isEqualTo(EventModel.MARKET_MODEL);
            s.assertThat(model.observations()).isEqualTo(120);
            s.assertThat(model.beta()).isCloseTo(BETA, within(1e-9));
        });
    }

    @Test
    void 유효_관측치가_119일이면_시장조정모형이다() {
        // given
        Map<LocalDate, Double> stock = exactStockReturns(-148, -30);

        // when
        MarketModel model = MarketModel.estimate(d0, stock, marketReturns(), days);

        // then
        assertSoftly(s -> {
            s.assertThat(model.model()).isEqualTo(EventModel.MARKET_ADJ);
            s.assertThat(model.observations()).isEqualTo(119);
            s.assertThat(model.alpha()).isZero();
            s.assertThat(model.beta()).isEqualTo(1.0);
        });
    }

    @Test
    void 시장_수익률이_없는_날은_유효_관측치가_아니다() {
        // given: 종목은 120일, 그중 하루는 지수 수익률이 없다
        Map<LocalDate, Double> stock = exactStockReturns(-149, -30);
        Map<LocalDate, Double> market = marketReturns();
        market.remove(day(-100));

        // when
        MarketModel model = MarketModel.estimate(d0, stock, market, days);

        // then
        assertSoftly(s -> {
            s.assertThat(model.model()).isEqualTo(EventModel.MARKET_ADJ);
            s.assertThat(model.observations()).isEqualTo(119);
        });
    }
}
