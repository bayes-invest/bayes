package bayes.domain.stats;

import bayes.domain.fixture.EventSeriesFixture;
import bayes.domain.fixture.TradingDaysFixture;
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
