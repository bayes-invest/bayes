package bayes.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static bayes.domain.calendar.fixture.HolidayFixture.응답_2026년;
import static bayes.domain.calendar.fixture.HolidayFixture.응답_2026년부터_2028년;
import static bayes.domain.calendar.fixture.HolidayFixture.휴일;
import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-38")
@Tag("REQ-DATA-16")
class ClosureCalendarTest {

    private static final String YEAR_END = "연말 휴장";

    private static Closure 휴장(String date, String name) {
        return new Closure(LocalDate.parse(date), name, false);
    }

    private static Closure 연말_휴장(String date) {
        return new Closure(LocalDate.parse(date), YEAR_END, true);
    }

    @Nested
    @DisplayName("공시가 없는 이유")
    class 이유 {

        @ParameterizedTest(name = "{0} {1}")
        @CsvSource({
                "2026-09-24, 추석 연휴",
                "2026-10-05, 개천절 대체공휴일",
                "2026-10-10, 토요일",
                "2026-10-11, 일요일",
                "2026-08-15, 광복절"
        })
        void 공휴일이면_휴일_이름을_주말이면_요일을_쓴다(LocalDate date, String reason) {
            assertThat(ClosureCalendar.of(응답_2026년()).reasonFor(date)).contains(reason);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"2026-10-12", "2026-12-31"})
        void 평일과_연말_휴장일에는_이유를_말하지_않는다(LocalDate date) {
            assertThat(ClosureCalendar.of(응답_2026년()).reasonFor(date)).isEmpty();
        }
    }

    @Nested
    @DisplayName("다음 접수일")
    class 다음_접수일 {

        @ParameterizedTest(name = "{0} 다음은 {1}")
        @CsvSource({
                "2026-10-12, 2026-10-13",
                "2026-10-16, 2026-10-19",
                "2026-09-23, 2026-09-28",
                "2026-10-02, 2026-10-06",
                "2026-12-30, 2026-12-31",
                "2026-12-31, 2027-01-04"
        })
        void 주말과_공휴일을_건너뛰고_연말_휴장일은_접수일로_본다(LocalDate date, LocalDate next) {
            assertThat(ClosureCalendar.of(응답_2026년부터_2028년()).nextFilingDate(date)).contains(next);
        }

        @Test
        void 휴일_자료가_없는_해로_넘어가면_말하지_않는다() {
            // given
            ClosureCalendar only2026 = ClosureCalendar.of(응답_2026년());

            // when & then
            assertThat(only2026.nextFilingDate(LocalDate.of(2026, 12, 30))).contains(LocalDate.of(2026, 12, 31));
            assertThat(only2026.nextFilingDate(LocalDate.of(2026, 12, 31))).isEmpty();
        }
    }

    @Nested
    @DisplayName("다가오는 휴장일")
    class 다가오는_휴장일 {

        private final ClosureCalendar calendar = ClosureCalendar.of(응답_2026년부터_2028년());

        @Test
        void 내일부터_다섯을_해를_넘겨_보인다() {
            assertThat(calendar.upcoming(LocalDate.of(2026, 12, 24), 5)).containsExactly(
                    휴장("2026-12-25", "성탄절"), 연말_휴장("2026-12-31"), 휴장("2027-01-01", "새해 첫날"),
                    휴장("2027-02-08", "설날 연휴"), 휴장("2027-02-09", "설날 대체공휴일"));
        }

        @Test
        void 오늘_휴장일은_뺀다() {
            assertThat(calendar.upcoming(LocalDate.of(2026, 12, 25), 1)).containsExactly(연말_휴장("2026-12-31"));
        }

        @Test
        void 주말과_겹친_공휴일은_뺀다() {
            assertThat(calendar.upcoming(LocalDate.of(2026, 8, 14), 1))
                    .containsExactly(휴장("2026-08-17", "광복절 대체공휴일"));
        }

        @Test
        void 다음_해_자료가_없으면_아는_데까지만_보인다() {
            assertThat(ClosureCalendar.of(응답_2026년()).upcoming(LocalDate.of(2026, 12, 24), 5))
                    .containsExactly(휴장("2026-12-25", "성탄절"), 연말_휴장("2026-12-31"));
        }
    }

    @Nested
    @DisplayName("이번 달 휴장일")
    class 이번_달 {

        @Test
        void 그_달의_평일_휴장일만_준다() {
            assertThat(ClosureCalendar.of(응답_2026년()).inMonth(YearMonth.of(2026, 9)))
                    .containsExactly(휴장("2026-09-24", "추석 연휴"), 휴장("2026-09-25", "추석"));
        }

        @Test
        void 휴장일이_없는_달은_비어_있다() {
            assertThat(ClosureCalendar.of(응답_2026년()).inMonth(YearMonth.of(2026, 11))).isEmpty();
        }
    }

    @Nested
    @DisplayName("연말 휴장일")
    class 연말 {

        @ParameterizedTest(name = "{0}")
        @CsvSource({"2026-12-31", "2027-12-31", "2028-12-29"})
        void 그해_마지막_평일이다(LocalDate yearEnd) {
            assertThat(ClosureCalendar.of(응답_2026년부터_2028년()).inMonth(YearMonth.from(yearEnd)))
                    .last()
                    .isEqualTo(new Closure(yearEnd, YEAR_END, true));
        }

        @Test
        void 마지막_평일이_공휴일이면_그_앞_평일이다() {
            // given
            ClosureCalendar calendar = ClosureCalendar.of(List.of(휴일("2026-12-31", "임시공휴일")));

            // when & then
            assertThat(calendar.inMonth(YearMonth.of(2026, 12)))
                    .containsExactly(연말_휴장("2026-12-30"), 휴장("2026-12-31", "임시공휴일"));
        }
    }
}
