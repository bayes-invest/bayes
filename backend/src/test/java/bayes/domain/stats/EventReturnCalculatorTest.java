package bayes.domain.stats;

import bayes.domain.fixture.EventSeriesFixture;
import bayes.domain.fixture.TradingDaysFixture;
import bayes.domain.market.IndexQuote;
import bayes.domain.market.Market;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class EventReturnCalculatorTest {

    private static final int D0_INDEX = 300;
    private static final double TOLERANCE = 1e-8;

    private final List<LocalDate> list = TradingDaysFixture.이년치_평일();

    /** D-1 ~ D+20의 초과수익률. offset이 달라 창마다 합이 다르다. */
    private static double abnormalAt(int offset) {
        return 0.001 * (offset + 2);
    }

    private static double sumAbnormal(int from, int to) {
        double sum = 0;
        for (int offset = from; offset <= to; offset++) {
            sum += abnormalAt(offset);
        }
        return sum;
    }

    private EventSeriesFixture series() {
        EventSeriesFixture series = EventSeriesFixture.around(list, D0_INDEX);
        for (int offset = -1; offset <= 20; offset++) {
            series.abnormal(offset, abnormalAt(offset));
        }
        return series;
    }

    private EventReturn calculate(EventSeriesFixture series) {
        return calculate(series, TradingDays.of(list), false, false);
    }

    private EventReturn calculate(
            EventSeriesFixture series,
            TradingDays days,
            boolean duplicate,
            boolean contaminated) {
        return EventReturnCalculator.calculate(new EventInput(series.d0(), series.stockBars(), series.indexQuotes(),
                days, duplicate, contaminated));
    }

    @Nested
    @DisplayName("창별 CAR")
    @Tag("REQ-STAT-09")
    class Windows {

        @Test
        @Tag("REQ-STAT-06")
        void 시장모형의_초과수익률을_창_0_1_5_20으로_누적한다() {
            // when
            EventReturn result = calculate(series());

            // then
            assertSoftly(s -> {
                s.assertThat(result.d0()).isEqualTo(list.get(D0_INDEX));
                s.assertThat(result.market()).isEqualTo(Market.KOSDAQ);
                s.assertThat(result.model()).isEqualTo(EventModel.MARKET_MODEL);
                s.assertThat(result.excludedReason()).isNull();
                s.assertThat(result.car().win0()).isCloseTo(sumAbnormal(0, 0), within(TOLERANCE));
                s.assertThat(result.car().win1()).isCloseTo(sumAbnormal(0, 1), within(TOLERANCE));
                s.assertThat(result.car().win5()).isCloseTo(sumAbnormal(0, 5), within(TOLERANCE));
                s.assertThat(result.car().win20()).isCloseTo(sumAbnormal(0, 20), within(TOLERANCE));
            });
        }

        @Test
        @Tag("REQ-STAT-03")
        void CAR_마이너스1_창은_D마이너스1의_초과수익률을_더한다() {
            // when: PLAN-50 D1
            EventReturn result = calculate(series());

            // then
            assertSoftly(s -> {
                s.assertThat(result.carFromPrev().win0()).isCloseTo(sumAbnormal(-1, 0), within(TOLERANCE));
                s.assertThat(result.carFromPrev().win1()).isCloseTo(sumAbnormal(-1, 1), within(TOLERANCE));
                s.assertThat(result.carFromPrev().win5()).isCloseTo(sumAbnormal(-1, 5), within(TOLERANCE));
                s.assertThat(result.carFromPrev().win20()).isCloseTo(sumAbnormal(-1, 20), within(TOLERANCE));
            });
        }

        @Test
        @Tag("REQ-STAT-10")
        void D플러스3이_정지일이면_그날을_품은_창만_null이다() {
            // when
            EventReturn result = calculate(series().halt(3));

            // then
            assertSoftly(s -> {
                s.assertThat(result.car().win0()).isCloseTo(sumAbnormal(0, 0), within(TOLERANCE));
                s.assertThat(result.car().win1()).isCloseTo(sumAbnormal(0, 1), within(TOLERANCE));
                s.assertThat(result.car().win5()).isNull();
                s.assertThat(result.car().win20()).isNull();
                s.assertThat(result.carFromPrev().win1()).isCloseTo(sumAbnormal(-1, 1), within(TOLERANCE));
                s.assertThat(result.carFromPrev().win5()).isNull();
                s.assertThat(result.excludedReason()).isNull();
            });
        }

        @Test
        @Tag("REQ-STAT-10")
        void 창_도중_거래일에_종목_행이_없으면_그날을_품은_창만_null이다() {
            // when: PLAN-50 D5
            EventReturn result = calculate(series().drop(10));

            // then
            assertSoftly(s -> {
                s.assertThat(result.car().win5()).isCloseTo(sumAbnormal(0, 5), within(TOLERANCE));
                s.assertThat(result.car().win20()).isNull();
                s.assertThat(result.excludedReason()).isNull();
            });
        }

        @Test
        @Tag("REQ-STAT-10")
        void D마이너스1이_정지일이면_CAR_마이너스1_창만_null이다() {
            // when
            EventReturn result = calculate(series().halt(-1));

            // then
            assertSoftly(s -> {
                s.assertThat(result.car().win0()).isNotNull();
                s.assertThat(result.carFromPrev().win0()).isNull();
                s.assertThat(result.carFromPrev().win20()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("실제 주가 변화")
    @Tag("REQ-STAT-41")
    class PriceChange {

        /** 지수를 따르지 않는 종목. 주지 않은 날의 수익률은 0이라 준 값이 그대로 그날의 수익률이다. */
        private EventSeriesFixture flatStock() {
            return EventSeriesFixture.around(list, D0_INDEX).model(0, 0);
        }

        @Test
        void 일별_수익률을_더하지_않고_곱한다() {
            // given: 10% 오르고 10% 내리면 0%가 아니라 -1%
            EventSeriesFixture series = flatStock().abnormal(0, 0.10).abnormal(1, -0.10);

            // when
            EventReturn result = calculate(series);

            // then
            assertSoftly(s -> {
                s.assertThat(result.change().win0()).isCloseTo(0.10, within(TOLERANCE));
                s.assertThat(result.change().win1()).isCloseTo(-0.01, within(TOLERANCE));
                s.assertThat(result.change().win5()).isCloseTo(-0.01, within(TOLERANCE));
                s.assertThat(result.change().win20()).isCloseTo(-0.01, within(TOLERANCE));
            });
        }

        @Test
        void 창마다_D0부터_D플러스k까지_곱한다() {
            // given: D0부터 D+20까지 날마다 1%. 창 k에는 k+1일이 들어간다
            EventSeriesFixture series = flatStock();
            for (int offset = 0; offset <= 20; offset++) {
                series.abnormal(offset, 0.01);
            }

            // when
            EventReturn result = calculate(series);

            // then
            assertSoftly(s -> {
                s.assertThat(result.change().win0()).isCloseTo(0.01, within(TOLERANCE));
                s.assertThat(result.change().win1()).isCloseTo(Math.pow(1.01, 2) - 1, within(TOLERANCE));
                s.assertThat(result.change().win5()).isCloseTo(Math.pow(1.01, 6) - 1, within(TOLERANCE));
                s.assertThat(result.change().win20()).isCloseTo(Math.pow(1.01, 21) - 1, within(TOLERANCE));
            });
        }

        @Test
        void 공시_전날과_창_다음_날의_변화는_넣지_않는다() {
            // given: 창 5의 바로 앞(D-1)과 바로 뒤(D+6)만 크게 움직인다
            EventSeriesFixture series = flatStock().abnormal(-1, 0.20).abnormal(0, 0.03).abnormal(6, 0.20);

            // when
            EventReturn result = calculate(series);

            // then
            assertThat(result.change().win5()).isCloseTo(0.03, within(TOLERANCE));
        }

        @Test
        void 시장이_움직인_만큼을_빼지_않는다() {
            // given: 지수와 똑같이 움직인 종목. 초과수익률은 0이어도 주가는 움직였다
            EventSeriesFixture series = EventSeriesFixture.around(list, D0_INDEX).model(0, 1);
            double expected = 1;
            for (int offset = 0; offset <= 5; offset++) {
                expected *= 1 + EventSeriesFixture.kosdaqReturn(D0_INDEX + offset);
            }
            double change = expected - 1;

            // when
            EventReturn result = calculate(series);

            // then
            assertSoftly(s -> {
                s.assertThat(result.car().win5()).isCloseTo(0, within(TOLERANCE));
                s.assertThat(Math.abs(change)).isGreaterThan(0.001);
                s.assertThat(result.change().win5()).isCloseTo(change, within(TOLERANCE));
            });
        }

        @Test
        @Tag("REQ-STAT-10")
        void 창_안에_정지일이_있으면_CAR와_함께_null이다() {
            // when
            EventReturn result = calculate(flatStock().abnormal(0, 0.02).halt(3));

            // then
            assertSoftly(s -> {
                s.assertThat(result.change().win0()).isCloseTo(0.02, within(TOLERANCE));
                s.assertThat(result.change().win1()).isCloseTo(0.02, within(TOLERANCE));
                s.assertThat(result.change().win5()).isNull();
                s.assertThat(result.change().win20()).isNull();
            });
        }

        @Test
        void 지수가_없는_날이_있으면_종목_시세가_있어도_CAR와_함께_null이다() {
            // given: 두 값의 표본이 같아야 한다 (REQ-STAT-42)
            EventSeriesFixture series = flatStock().abnormal(0, 0.02);
            List<IndexQuote> quotes = series.indexQuotes()
                    .stream()
                    .filter(quote -> !quote.tradeDate().equals(series.day(3)))
                    .toList();

            // when
            EventReturn result = EventReturnCalculator.calculate(new EventInput(series.d0(), series.stockBars(), quotes,
                    TradingDays.of(list), false, false));

            // then
            assertSoftly(s -> {
                s.assertThat(result.change().win1()).isCloseTo(0.02, within(TOLERANCE));
                s.assertThat(result.car().win5()).isNull();
                s.assertThat(result.change().win5()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("실제 주가 변화의 계산 오차")
    @Tag("REQ-STAT-42")
    class PriceChangeRounding {

        private EventSeriesFixture flatStock() {
            return EventSeriesFixture.around(list, D0_INDEX).model(0, 0);
        }

        @Test
        void 올랐다가_제자리로_돌아온_종목은_정확히_0이다() {
            // given: 1.01 × (100 / 101)은 1이지만 곱셈 오차로 1에서 벗어날 수 있다
            EventSeriesFixture series = flatStock().abnormal(0, 0.01).abnormal(1, -1.0 / 101);

            // when
            EventReturn result = calculate(series);

            // then
            assertThat(result.change().win5()).isEqualTo(0.0);
        }

        @Test
        void 정확히_5퍼센트_내린_종목은_경계_아래로_내려가지_않는다() {
            // when
            EventReturn result = calculate(flatStock().abnormal(0, -0.05));

            // then
            assertThat(result.change().win0()).isEqualTo(-0.05);
        }
    }

    @Nested
    @DisplayName("모형과 시장")
    class ModelAndMarket {

        @Test
        @Tag("REQ-STAT-08")
        void 상장이_짧아_관측치가_120일보다_적으면_시장조정모형으로_계산한다() {
            // given: D-100에 상장. 시장조정모형이면 초과수익률 = 종목 - 지수라 alpha 0, beta 1로 만든다
            EventSeriesFixture series = series().model(0, 1).listedAt(-100);

            // when
            EventReturn result = calculate(series);

            // then
            assertSoftly(s -> {
                s.assertThat(result.model()).isEqualTo(EventModel.MARKET_ADJ);
                s.assertThat(result.excludedReason()).isNull();
                s.assertThat(result.car().win5()).isCloseTo(sumAbnormal(0, 5), within(TOLERANCE));
            });
        }

        @Test
        @Tag("REQ-STAT-40")
        @Tag("REQ-STAT-06")
        void 추정_구간_중_코스닥에서_유가로_옮긴_종목은_D0_시장인_코스피_지수를_전_구간에_쓴다() {
            // given: D-100부터 행의 시장이 KOSPI. 수익률은 처음부터 코스피 지수를 따른다
            EventSeriesFixture series = series().movedToKospiAt(-100);

            // when
            EventReturn result = calculate(series);

            // then
            assertSoftly(s -> {
                s.assertThat(result.market()).isEqualTo(Market.KOSPI);
                s.assertThat(result.model()).isEqualTo(EventModel.MARKET_MODEL);
                s.assertThat(result.car().win20()).isCloseTo(sumAbnormal(0, 20), within(TOLERANCE));
            });
        }
    }

    @Nested
    @DisplayName("제외 사유")
    @Tag("REQ-STAT-14")
    class Excluded {

        @Test
        @Tag("REQ-STAT-40")
        void D0에_종목_행이_없으면_NO_PRICE다() {
            // when
            EventReturn result = calculate(series().drop(0));

            // then
            assertSoftly(s -> {
                s.assertThat(result.excludedReason()).isEqualTo(ExcludedReason.NO_PRICE);
                s.assertThat(result.market()).isNull();
                s.assertThat(result.car()).isEqualTo(Cars.empty());
            });
        }

        @Test
        void 달력이_D마이너스250까지_닿지_않으면_NO_ESTIMATION이다() {
            // given: 달력이 D-249부터 시작한다 (PLAN-50 D5)
            TradingDays days = TradingDays.of(list.subList(D0_INDEX - 249, list.size()));

            // when
            EventReturn result = calculate(series(), days, false, false);

            // then
            assertSoftly(s -> {
                s.assertThat(result.excludedReason()).isEqualTo(ExcludedReason.NO_ESTIMATION);
                s.assertThat(result.car()).isEqualTo(Cars.empty());
            });
        }

        @Test
        void 달력이_D마이너스250부터_있으면_NO_ESTIMATION이_아니다() {
            // given
            TradingDays days = TradingDays.of(list.subList(D0_INDEX - 250, list.size()));

            // when & then
            assertThat(calculate(series(), days, false, false).excludedReason()).isNull();
        }

        @Test
        @Tag("REQ-STAT-11")
        void 오염된_사건은_CONTAMINATED다() {
            // when & then
            assertThat(calculate(series(), TradingDays.of(list), false, true).excludedReason())
                    .isEqualTo(ExcludedReason.CONTAMINATED);
        }

        @Test
        void 중복_사건은_DUPLICATE다() {
            // when & then: PLAN-50 D3
            assertThat(calculate(series(), TradingDays.of(list), true, false).excludedReason())
                    .isEqualTo(ExcludedReason.DUPLICATE);
        }

        @Test
        void 중복이면서_오염이면_DUPLICATE다() {
            // when & then
            assertThat(calculate(series(), TradingDays.of(list), true, true).excludedReason())
                    .isEqualTo(ExcludedReason.DUPLICATE);
        }

        @Test
        void 시세가_없으면서_오염이면_NO_PRICE다() {
            // when & then
            assertThat(calculate(series().drop(0), TradingDays.of(list), false, true).excludedReason())
                    .isEqualTo(ExcludedReason.NO_PRICE);
        }
    }

    @Nested
    @DisplayName("완료 여부 (PLAN-50 D4)")
    @Tag("REQ-STAT-04")
    class Complete {

        @Test
        void 달력에_D플러스20이_있으면_complete다() {
            // given
            TradingDays days = TradingDays.of(list.subList(0, D0_INDEX + 21));

            // when
            EventReturn result = calculate(series(), days, false, false);

            // then
            assertSoftly(s -> {
                s.assertThat(result.complete()).isTrue();
                s.assertThat(result.car().win20()).isCloseTo(sumAbnormal(0, 20), within(TOLERANCE));
            });
        }

        @Test
        void 달력이_D플러스19까지면_complete가_아니고_닿지_않은_창은_null이다() {
            // given
            TradingDays days = TradingDays.of(list.subList(0, D0_INDEX + 20));

            // when
            EventReturn result = calculate(series(), days, false, false);

            // then
            assertSoftly(s -> {
                s.assertThat(result.complete()).isFalse();
                s.assertThat(result.car().win5()).isCloseTo(sumAbnormal(0, 5), within(TOLERANCE));
                s.assertThat(result.car().win20()).isNull();
            });
        }
    }

    @Test
    @Tag("REQ-STAT-13")
    void D0_이후_시세는_추정에_쓰이지_않는다() {
        // given: D+1 ~ D+20 초과수익률을 바꿔도 CAR(0,0)은 같다
        EventReturn base = calculate(series());
        EventSeriesFixture changed = series();
        for (int offset = 1; offset <= 20; offset++) {
            changed.abnormal(offset, 0.05);
        }

        // when
        EventReturn result = calculate(changed);

        // then
        assertThat(result.car().win0()).isCloseTo(base.car().win0(), within(1e-12));
    }
}
