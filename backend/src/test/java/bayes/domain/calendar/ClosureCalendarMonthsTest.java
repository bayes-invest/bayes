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
import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-38")
class ClosureCalendarMonthsTest {

    @Nested
    @DisplayName("넘겨 볼 수 있는 달")
    class 넘겨_볼_수_있는_달 {

        @ParameterizedTest(name = "{0}: {1} ~ {2}")
        @CsvSource({
                "2026-01-01, 2026-01, 2027-12",
                "2026-12-31, 2026-01, 2027-12",
                "2027-01-01, 2027-01, 2028-12"
        })
        void 올해_1월부터_다음_해_12월까지다(LocalDate today, YearMonth first, YearMonth last) {
            // when
            List<YearMonth> months = ClosureCalendar.of(응답_2026년부터_2028년()).browsableMonths(today);

            // then
            assertThat(months).hasSize(24).isSorted().doesNotHaveDuplicates().startsWith(first).endsWith(last);
        }

        @Test
        void 다음_해_휴일_자료가_없으면_올해_12월까지다() {
            // when
            List<YearMonth> months = ClosureCalendar.of(응답_2026년()).browsableMonths(LocalDate.of(2026, 9, 24));

            // then
            assertThat(months).hasSize(12).startsWith(YearMonth.of(2026, 1)).endsWith(YearMonth.of(2026, 12));
        }
    }

    @Nested
    @DisplayName("그 달의 휴장일")
    class 그_달의_휴장일 {

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
                "2026-05, 1일 노동절 / 5일 어린이날 / 25일 부처님오신날 대체공휴일",
                "2026-08, 17일 광복절 대체공휴일",
                "2026-10, 5일 개천절 대체공휴일 / 9일 한글날",
                "2026-12, 25일 성탄절 / 31일 연말 휴장",
                "2027-02, 8일 설날 연휴 / 9일 설날 대체공휴일"
        })
        void 평일_휴장일의_날짜와_이름을_날짜순으로_준다(YearMonth month, String expected) {
            assertThat(namesIn(month)).containsExactly(expected.split(" / "));
        }

        @Test
        void 휴장일이_없는_달은_비어_있다() {
            assertThat(namesIn(YearMonth.of(2026, 11))).isEmpty();
        }

        private List<String> namesIn(YearMonth month) {
            return ClosureCalendar.of(응답_2026년부터_2028년())
                    .inMonth(month)
                    .stream()
                    .map(closure -> closure.date().getDayOfMonth() + "일 " + closure.name())
                    .toList();
        }
    }
}
