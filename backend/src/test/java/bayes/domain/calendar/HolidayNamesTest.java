package bayes.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static bayes.domain.calendar.fixture.HolidayFixture.응답_2025년;
import static bayes.domain.calendar.fixture.HolidayFixture.응답_2026년;
import static bayes.domain.calendar.fixture.HolidayFixture.응답_2028년;
import static bayes.domain.calendar.fixture.HolidayFixture.휴일;
import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-38")
class HolidayNamesTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "1월1일, 새해 첫날",
            "기독탄신일, 성탄절",
            "대체공휴일(설날), 설날 대체공휴일",
            "대체공휴일(기독탄신일), 성탄절 대체공휴일"
    })
    void 시안의_이름으로_바꾼다(String apiName, String displayName) {
        assertThat(HolidayNames.displayed(List.of(휴일("2027-03-02", apiName))))
                .containsExactly(휴일("2027-03-02", displayName));
    }

    @ParameterizedTest
    @CsvSource({"삼일절", "대체공휴일", "임시공휴일", "임시공휴일(제21대 대통령 선거)", "전국동시지방선거", "처음 보는 휴일"})
    void 바꿀_이름이_정해지지_않았으면_받은_그대로_쓴다(String apiName) {
        assertThat(HolidayNames.displayed(List.of(휴일("2027-03-02", apiName))))
                .containsExactly(휴일("2027-03-02", apiName));
    }

    @Nested
    @DisplayName("설날과 추석")
    class 명절 {

        @Test
        void 사흘_가운데_날만_명절_이름이고_앞뒤는_연휴다() {
            assertThat(HolidayNames.displayed(응답_2026년())).contains(
                    휴일("2026-02-16", "설날 연휴"), 휴일("2026-02-17", "설날"), 휴일("2026-02-18", "설날 연휴"),
                    휴일("2026-09-24", "추석 연휴"), 휴일("2026-09-25", "추석"), 휴일("2026-09-26", "추석 연휴"));
        }

        @Test
        void 사흘이_아니면_어느_날이_명절인지_정하지_않고_받은_그대로_쓴다() {
            // given
            List<Holiday> twoDays = List.of(휴일("2027-02-06", "설날"), 휴일("2027-02-07", "설날"));

            // when & then
            assertThat(HolidayNames.displayed(twoDays)).isEqualTo(twoDays);
        }
    }

    @Nested
    @DisplayName("하루에 이름이 둘")
    class 겹친_휴일 {

        @Test
        void 쉼표로_이어_하루로_만든다() {
            assertThat(HolidayNames.displayed(응답_2025년()))
                    .contains(휴일("2025-05-05", "어린이날, 부처님오신날"))
                    .extracting(Holiday::date)
                    .doesNotHaveDuplicates()
                    .isSorted();
        }

        @Test
        void 명절과_겹쳐도_사흘을_알아본다() {
            assertThat(HolidayNames.displayed(응답_2028년())).contains(
                    휴일("2028-10-02", "추석 연휴"), 휴일("2028-10-03", "개천절, 추석"), 휴일("2028-10-04", "추석 연휴"));
        }
    }
}
