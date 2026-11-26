package bayes.domain.stats;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.fixture.TradingDaysFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static bayes.domain.disclosure.DisclosureTypeCode.BUYBACK;
import static bayes.domain.disclosure.DisclosureTypeCode.CB_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.MAJOR_STAKE;
import static bayes.domain.disclosure.DisclosureTypeCode.OTHER;
import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static org.assertj.core.api.Assertions.assertThat;

class EventScreeningTest {

    private static final int D0_INDEX = 40;

    private final List<LocalDate> list = TradingDaysFixture.평일(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 6, 30));
    private final TradingDays days = TradingDays.of(list);
    private final EventCandidate event = important("20250301000100", RIGHTS_ISSUE, 0);

    private LocalDate day(int offset) {
        return list.get(D0_INDEX + offset);
    }

    private EventCandidate important(String rceptNo, DisclosureTypeCode type, int offset) {
        return new EventCandidate(rceptNo, type, day(offset), false, true);
    }

    @Nested
    @DisplayName("오염 판정")
    @Tag("REQ-STAT-11")
    class Contaminated {

        @Test
        void 다른_중요_공시가_D마이너스5에_있으면_오염이다() {
            // when & then
            assertThat(
                    EventScreening.contaminated(event, List.of(event, important("20250201000001", CB_ISSUE, -5)), days))
                    .isTrue();
        }

        @Test
        void 다른_중요_공시가_D마이너스6에_있으면_오염이_아니다() {
            // when & then
            assertThat(
                    EventScreening.contaminated(event, List.of(event, important("20250201000001", CB_ISSUE, -6)), days))
                    .isFalse();
        }

        @Test
        void 다른_중요_공시가_D플러스20에_있으면_오염이다() {
            // when & then
            assertThat(
                    EventScreening.contaminated(event, List.of(event, important("20250401000001", CB_ISSUE, 20)), days))
                    .isTrue();
        }

        @Test
        void 다른_중요_공시가_D플러스21에_있으면_오염이_아니다() {
            // when & then
            assertThat(
                    EventScreening.contaminated(event, List.of(event, important("20250401000001", CB_ISSUE, 21)), days))
                    .isFalse();
        }

        @Test
        void 같은_날_다른_유형의_중요_공시가_있으면_오염이다() {
            // when & then
            assertThat(
                    EventScreening.contaminated(event, List.of(event, important("20250301000200", BUYBACK, 0)), days))
                    .isTrue();
        }

        @Test
        void 자기_자신만_있으면_오염이_아니다() {
            // when & then
            assertThat(EventScreening.contaminated(event, List.of(event), days)).isFalse();
        }

        @Test
        void 중요_공시가_아닌_대량보유와_기타는_오염으로_보지_않는다() {
            // given
            List<EventCandidate> sameStock = List.of(event,
                    new EventCandidate("20250301000300", MAJOR_STAKE, day(1), false, false),
                    new EventCandidate("20250301000400", OTHER, day(2), false, false));

            // when & then
            assertThat(EventScreening.contaminated(event, sameStock, days)).isFalse();
        }

        @Test
        void 정정_공시는_오염으로_보지_않는다() {
            // given: PLAN-50 D2
            List<EventCandidate> sameStock = List.of(event,
                    new EventCandidate("20250305000001", CB_ISSUE, day(3), true, true));

            // when & then
            assertThat(EventScreening.contaminated(event, sameStock, days)).isFalse();
        }

        @Test
        void 같은_유형_같은_D0의_중복_공시는_서로를_오염시키지_않는다() {
            // given: PLAN-50 D3. 같은 사건이 여러 번 접수된 것으로 본다
            EventCandidate later = important("20250301000900", RIGHTS_ISSUE, 0);

            // when & then
            assertThat(EventScreening.contaminated(event, List.of(event, later), days)).isFalse();
            assertThat(EventScreening.contaminated(later, List.of(event, later), days)).isFalse();
        }

        @Test
        void 같은_유형이라도_D0가_다르면_오염이다() {
            // when & then
            assertThat(EventScreening.contaminated(event, List.of(event, important("20250310000001", RIGHTS_ISSUE, 5)),
                    days))
                    .isTrue();
        }
    }

    @Nested
    @DisplayName("중복 판정 (PLAN-50 D3)")
    @Tag("REQ-STAT-14")
    class Duplicate {

        @Test
        void 같은_유형_같은_D0에_접수번호가_앞선_공시가_있으면_중복이다() {
            // given
            EventCandidate later = important("20250301000900", RIGHTS_ISSUE, 0);

            // when & then
            assertThat(EventScreening.duplicate(later, List.of(event, later))).isTrue();
        }

        @Test
        void 접수번호가_가장_앞선_공시는_중복이_아니다() {
            // given
            EventCandidate later = important("20250301000900", RIGHTS_ISSUE, 0);

            // when & then
            assertThat(EventScreening.duplicate(event, List.of(event, later))).isFalse();
        }

        @Test
        void 중요_공시가_아닌_대량보유도_같은_D0에_여럿이면_뒤의_것은_중복이다() {
            // given
            EventCandidate first = new EventCandidate("20250301000100", MAJOR_STAKE, day(0), false, false);
            EventCandidate second = new EventCandidate("20250301000200", MAJOR_STAKE, day(0), false, false);

            // when & then
            assertThat(EventScreening.duplicate(second, List.of(first, second))).isTrue();
        }

        @Test
        void 같은_유형이라도_D0가_다르면_중복이_아니다() {
            // given
            EventCandidate later = important("20250302000001", RIGHTS_ISSUE, 1);

            // when & then
            assertThat(EventScreening.duplicate(later, List.of(event, later))).isFalse();
        }

        @Test
        void 같은_D0라도_유형이_다르면_중복이_아니다() {
            // given
            EventCandidate later = important("20250301000900", CB_ISSUE, 0);

            // when & then
            assertThat(EventScreening.duplicate(later, List.of(event, later))).isFalse();
        }

        @Test
        void 앞선_공시가_정정이면_중복이_아니다() {
            // given
            EventCandidate correction = new EventCandidate("20250301000001", RIGHTS_ISSUE, day(0), true, true);

            // when & then
            assertThat(EventScreening.duplicate(event, List.of(correction, event))).isFalse();
        }
    }
}
