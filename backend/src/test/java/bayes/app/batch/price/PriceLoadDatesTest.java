package bayes.app.batch.price;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static bayes.common.error.ErrorCode.INVALID_INPUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 2026-11-23 월요일 ~ 2026-11-29 일요일
@Tag("REQ-STAT-26")
class PriceLoadDatesTest {

    private static LocalDate 십일월(int day) {
        return LocalDate.of(2026, 11, day);
    }

    @Nested
    @DisplayName("최근 평일 5개를 고를 때")
    class FiveWeekdays {

        @Test
        void 금요일이면_그_주_월요일부터_금요일까지_오름차순이다() {
            // when & then
            assertThat(PriceLoadDates.window(십일월(27), 5))
                    .containsExactly(십일월(23), 십일월(24), 십일월(25), 십일월(26), 십일월(27));
        }

        @Test
        void 월요일이면_앞_주_화요일부터_주말을_건너_그날까지다() {
            // when & then
            assertThat(PriceLoadDates.window(십일월(23), 5))
                    .containsExactly(십일월(17), 십일월(18), 십일월(19), 십일월(20), 십일월(23));
        }

        @Test
        void 토요일이면_그날을_빼고_그_주_월요일부터_금요일까지다() {
            // when & then
            assertThat(PriceLoadDates.window(십일월(28), 5))
                    .containsExactly(십일월(23), 십일월(24), 십일월(25), 십일월(26), 십일월(27));
        }

        @Test
        void 월말을_넘어도_평일이_빠지지_않는다() {
            // when & then
            assertThat(PriceLoadDates.window(LocalDate.of(2026, 12, 2), 5))
                    .containsExactly(십일월(26), 십일월(27), 십일월(30), LocalDate.of(2026, 12, 1),
                            LocalDate.of(2026, 12, 2));
        }
    }

    @Nested
    @DisplayName("최근 평일 10개를 고를 때")
    class TenWeekdays {

        // 2025-10-03, 10-06 ~ 10-09가 모두 평일 공휴일이라 10-02 시세는 10-10에야 올라온다
        @Test
        void 평일_공휴일이_5일_이어져도_연휴_직전_거래일이_들어간다() {
            // when & then
            assertThat(PriceLoadDates.window(LocalDate.of(2025, 10, 9), 10))
                    .hasSize(10)
                    .contains(LocalDate.of(2025, 10, 2));
        }
    }

    @Nested
    @DisplayName("평일 1개를 고를 때")
    class OneWeekday {

        @Test
        void 평일이면_그날만이다() {
            // when & then
            assertThat(PriceLoadDates.window(십일월(26), 1)).containsExactly(십일월(26));
        }

        @Test
        void 일요일이면_직전_금요일이다() {
            // when & then
            assertThat(PriceLoadDates.window(십일월(29), 1)).containsExactly(십일월(27));
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void 개수가_1보다_작으면_입력_오류다(int weekdays) {
        // when & then
        assertThatThrownBy(() -> PriceLoadDates.window(십일월(27), weekdays))
                .isInstanceOf(BayesException.class)
                .extracting(e -> ((BayesException) e).getErrorCode())
                .isEqualTo(INVALID_INPUT);
    }
}
