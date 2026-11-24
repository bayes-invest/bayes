package bayes.app.batch.backfill;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static bayes.common.error.ErrorCode.INVALID_INPUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("REQ-COL-29")
class BackfillDatesTest {

    @Nested
    @DisplayName("기간의 날짜를 나열할 때")
    class Between {

        @Test
        void 양_끝을_포함해_최근_날짜부터_돌려준다() {
            // when
            List<LocalDate> dates = BackfillDates.between(LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 5));

            // then
            assertThat(dates).containsExactly(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 4),
                    LocalDate.of(2026, 11, 3));
        }

        @Test
        void 시작과_끝이_같으면_그_하루만_돌려준다() {
            // when & then
            assertThat(BackfillDates.between(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 5)))
                    .containsExactly(LocalDate.of(2026, 11, 5));
        }

        @Test
        void 윤년이면_2월_29일을_넣는다() {
            // when & then
            assertThat(BackfillDates.between(LocalDate.of(2024, 2, 28), LocalDate.of(2024, 3, 1)))
                    .containsExactly(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 2, 29), LocalDate.of(2024, 2, 28));
        }

        @Test
        void 평년이면_2월_28일_다음이_3월_1일이다() {
            // when & then
            assertThat(BackfillDates.between(LocalDate.of(2025, 2, 28), LocalDate.of(2025, 3, 1)))
                    .containsExactly(LocalDate.of(2025, 3, 1), LocalDate.of(2025, 2, 28));
        }

        @Test
        void 월말을_넘어도_빠지는_날이_없다() {
            // when & then
            assertThat(BackfillDates.between(LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 1)))
                    .containsExactly(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 31));
        }

        @Test
        void 윤일이_하나_든_5년은_1826일이다() {
            // when
            List<LocalDate> dates = BackfillDates.between(LocalDate.of(2021, 11, 24), LocalDate.of(2026, 11, 23));

            // then
            assertThat(dates).hasSize(1826)
                    .startsWith(LocalDate.of(2026, 11, 23))
                    .endsWith(LocalDate.of(2021, 11, 24));
        }
    }

    @Test
    void 시작이_끝보다_하루_뒤면_입력_오류다() {
        // when & then
        assertThatThrownBy(() -> BackfillDates.between(LocalDate.of(2026, 11, 6), LocalDate.of(2026, 11, 5)))
                .isInstanceOf(BayesException.class)
                .extracting(e -> ((BayesException) e).getErrorCode())
                .isEqualTo(INVALID_INPUT);
    }
}
