package bayes.module.collector.service;

import bayes.module.collector.dto.RoundPlan;
import bayes.module.collector.dto.RoundTarget;
import bayes.module.collector.fixture.PollPropertiesFixture;
import bayes.module.collector.fixture.RoundPropertiesFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class RoundPlannerTest {

    // 2026-11-16 월, 2026-11-14 토, 2026-11-15 일
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 16);
    private static final LocalDate SUNDAY = LocalDate.of(2026, 11, 15);

    private final RoundPlanner planner = new RoundPlanner(PollPropertiesFixture.명세_기준(),
            RoundPropertiesFixture.명세_기준());

    private static RoundTarget 일반(LocalDate date) {
        return new RoundTarget(date, false);
    }

    private static RoundTarget 전체(LocalDate date) {
        return new RoundTarget(date, true);
    }

    private RoundPlan 안전망_처음(LocalDateTime now) {
        return planner.plan(now, null, now.toLocalDate());
    }

    @Nested
    @DisplayName("안전망을 넣을지 정할 때 (평일 07:00 이상 20:00 미만, 10분마다)")
    @Tag("REQ-COL-32")
    class Sweep {

        @Test
        void 평일_06시59분59초에는_넣지_않는다() {
            // when & then
            assertThat(안전망_처음(MONDAY.atTime(6, 59, 59)).targets()).containsExactly(일반(MONDAY));
        }

        @Test
        void 평일_07시에는_넣는다() {
            // when & then
            assertThat(안전망_처음(MONDAY.atTime(7, 0)).targets()).containsExactly(전체(MONDAY));
        }

        @Test
        void 평일_19시59분59초에는_넣는다() {
            // when & then
            assertThat(안전망_처음(MONDAY.atTime(19, 59, 59)).targets()).containsExactly(전체(MONDAY));
        }

        @Test
        void 평일_20시에는_넣지_않는다() {
            // when & then
            assertThat(안전망_처음(MONDAY.atTime(20, 0)).targets()).containsExactly(일반(MONDAY));
        }

        @Test
        void 직전_안전망_후_9분59초면_넣지_않는다() {
            // given
            LocalDateTime now = MONDAY.atTime(10, 9, 59);

            // when & then
            assertThat(planner.plan(now, MONDAY.atTime(10, 0), MONDAY).targets()).containsExactly(일반(MONDAY));
        }

        @Test
        void 직전_안전망_후_10분이면_넣는다() {
            // given
            LocalDateTime now = MONDAY.atTime(10, 10);

            // when & then
            assertThat(planner.plan(now, MONDAY.atTime(10, 0), MONDAY).targets()).containsExactly(전체(MONDAY));
        }

        @Test
        void 토요일에는_넣지_않는다() {
            // given
            LocalDate saturday = LocalDate.of(2026, 11, 14);

            // when & then
            assertThat(안전망_처음(saturday.atTime(10, 0)).targets()).containsExactly(일반(saturday));
        }

        @Test
        void 일요일에는_넣지_않는다() {
            // when & then
            assertThat(안전망_처음(SUNDAY.atTime(10, 0)).targets()).containsExactly(일반(SUNDAY));
        }
    }

    @Nested
    @DisplayName("날짜가 바뀐 뒤 첫 회차일 때")
    @Tag("REQ-COL-33")
    class DateChanged {

        @Test
        void 직전_회차가_전날이면_전날_전체를_먼저_읽고_당일을_읽는다() {
            // when
            RoundPlan plan = planner.plan(MONDAY.atTime(0, 5), null, SUNDAY);

            // then
            assertThat(plan.targets()).containsExactly(전체(SUNDAY), 일반(MONDAY));
        }

        @Test
        void 직전_회차가_당일이면_당일만_읽는다() {
            // when & then
            assertThat(planner.plan(MONDAY.atTime(0, 15), null, MONDAY).targets()).containsExactly(일반(MONDAY));
        }

        @Test
        void 기동_직후_첫_회차면_당일만_읽는다() {
            // when & then
            assertThat(planner.plan(MONDAY.atTime(0, 5), null, null).targets()).containsExactly(일반(MONDAY));
        }

        @Test
        void 직전_회차가_며칠_전이어도_바로_전_회차_날짜_하나만_더_읽는다() {
            // given
            LocalDate friday = LocalDate.of(2026, 11, 13);

            // when & then
            assertThat(planner.plan(MONDAY.atTime(0, 5), null, friday).targets()).containsExactly(전체(friday),
                    일반(MONDAY));
        }

        @Test
        void 전날_읽기와_안전망이_겹치면_둘_다_전체로_읽는다() {
            // when & then
            assertThat(planner.plan(MONDAY.atTime(7, 0), null, SUNDAY).targets()).containsExactly(전체(SUNDAY),
                    전체(MONDAY));
        }
    }
}
