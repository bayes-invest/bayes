package bayes.domain.stats;

import bayes.domain.fixture.TradingDaysFixture;
import bayes.domain.market.Market;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@Tag("REQ-STAT-37")
@Tag("REQ-STAT-39")
class DailyReturnsTest {

    // 2025-11-03(월) ~ 2025-11-07(금)
    private static final LocalDate MON = LocalDate.of(2025, 11, 3);
    private static final LocalDate TUE = LocalDate.of(2025, 11, 4);
    private static final LocalDate WED = LocalDate.of(2025, 11, 5);
    private final TradingDays days = TradingDaysFixture.평일_달력(MON, LocalDate.of(2025, 11, 7));

    private static PriceBar bar(LocalDate date, long close, long change, long volume) {
        return new PriceBar(date, Market.KOSPI, BigDecimal.valueOf(close), BigDecimal.valueOf(change), volume);
    }

    @Test
    @Tag("REQ-STAT-37")
    void 종가를_종가에서_전일대비를_뺀_기준가로_나눈다() {
        // given
        List<PriceBar> bars = List.of(bar(MON, 10000, 0, 1000), bar(TUE, 10500, 500, 1000));

        // when
        Map<LocalDate, Double> returns = DailyReturns.of(bars, days);

        // then
        assertThat(returns.get(TUE)).isCloseTo(10500.0 / 10000 - 1, within(1e-12));
    }

    @Test
    void 기준가가_직전_종가와_달라도_직전_거래량이_있으면_기준가로_계산한다() {
        // given: 권리락처럼 기준가가 이론가로 조정된 날
        List<PriceBar> bars = List.of(bar(MON, 30000, 0, 1000), bar(TUE, 25000, 1000, 1000));

        // when
        Map<LocalDate, Double> returns = DailyReturns.of(bars, days);

        // then
        assertThat(returns.get(TUE)).isCloseTo(25000.0 / 24000 - 1, within(1e-12));
    }

    @Test
    void 직전_거래일에_종목_행이_없으면_수익률이_없다() {
        // given: 상장 첫날
        List<PriceBar> bars = List.of(bar(TUE, 12000, 2000, 1000));

        // when & then
        assertThat(DailyReturns.of(bars, days)).doesNotContainKey(TUE);
    }

    @Test
    void 직전_거래일_행이_빠졌으면_전전_거래일_행이_있어도_수익률이_없다() {
        // given
        List<PriceBar> bars = List.of(bar(MON, 10000, 0, 1000), bar(WED, 10500, 500, 1000));

        // when & then
        assertThat(DailyReturns.of(bars, days)).doesNotContainKey(WED);
    }

    @Test
    void 기준가가_직전_종가와_다르고_직전_거래량이_0이면_수익률이_없다() {
        // given: 정지 뒤 재상장(감자, 분할 등)
        List<PriceBar> bars = List.of(bar(MON, 10000, 0, 0), bar(TUE, 18000, -2000, 1000));

        // when & then
        assertThat(DailyReturns.of(bars, days)).doesNotContainKey(TUE);
    }

    @Test
    void 기준가가_직전_종가와_같으면_직전_거래량이_0이어도_수익률이_있다() {
        // given
        List<PriceBar> bars = List.of(bar(MON, 10000, 0, 0), bar(TUE, 9000, -1000, 1000));

        // when
        Map<LocalDate, Double> returns = DailyReturns.of(bars, days);

        // then
        assertThat(returns.get(TUE)).isCloseTo(-0.1, within(1e-12));
    }

    @Test
    @Tag("REQ-STAT-10")
    void 그날_거래량이_0이면_정지일이라_수익률이_없다() {
        // given
        List<PriceBar> bars = List.of(bar(MON, 10000, 0, 1000), bar(TUE, 10000, 0, 0));

        // when & then
        assertThat(DailyReturns.of(bars, days)).doesNotContainKey(TUE);
    }

    @Test
    void 주말을_건너_금요일_종가를_직전_종가로_본다() {
        // given
        LocalDate fri = LocalDate.of(2025, 11, 7);
        LocalDate nextMon = LocalDate.of(2025, 11, 10);
        TradingDays twoWeeks = TradingDaysFixture.평일_달력(MON, nextMon);
        List<PriceBar> bars = List.of(bar(fri, 10000, 0, 1000), bar(nextMon, 9500, -500, 1000));

        // when
        Map<LocalDate, Double> returns = DailyReturns.of(bars, twoWeeks);

        // then
        assertThat(returns.get(nextMon)).isCloseTo(-0.05, within(1e-12));
    }
}
