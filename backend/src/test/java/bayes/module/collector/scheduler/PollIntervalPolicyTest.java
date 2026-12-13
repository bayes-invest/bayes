package bayes.module.collector.scheduler;

import bayes.module.collector.fixture.PollPropertiesFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PollIntervalPolicyTest {

    // 2026-11-05 목, 11-06 금, 11-07 토, 11-08 일, 11-09 월
    private final PollIntervalPolicy policy = new PollIntervalPolicy(PollPropertiesFixture.명세_기준());

    @Nested
    @DisplayName("평일 피크 구간 경계에서")
    @Tag("REQ-COL-02")
    @Tag("REQ-COL-03")
    class WeekdayPeakBoundary {

        @Test
        void 평일_06시59분59초는_10분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 5, 6, 59, 59)))
                    .isEqualTo(Duration.ofMinutes(10));
        }

        @Test
        void 평일_07시00분은_60초다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 5, 7, 0))).isEqualTo(Duration.ofSeconds(60));
        }

        @Test
        void 평일_19시59분59초는_60초다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 5, 19, 59, 59)))
                    .isEqualTo(Duration.ofSeconds(60));
        }

        @Test
        void 평일_20시00분은_10분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 5, 20, 0))).isEqualTo(Duration.ofMinutes(10));
        }

        @Test
        void 평일_자정은_10분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 5, 0, 0))).isEqualTo(Duration.ofMinutes(10));
        }
    }

    @Nested
    @DisplayName("주말 경계에서")
    @Tag("REQ-COL-03")
    @Tag("REQ-COL-04")
    class WeekendBoundary {

        @Test
        void 금요일_23시59분59초는_10분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 6, 23, 59, 59)))
                    .isEqualTo(Duration.ofMinutes(10));
        }

        @Test
        void 토요일_00시00분은_30분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 7, 0, 0))).isEqualTo(Duration.ofMinutes(30));
        }

        @Test
        void 토요일_피크_시간대도_30분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 7, 10, 0))).isEqualTo(Duration.ofMinutes(30));
        }

        @Test
        void 일요일_23시59분59초는_30분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 8, 23, 59, 59)))
                    .isEqualTo(Duration.ofMinutes(30));
        }

        @Test
        void 월요일_00시00분은_10분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 11, 9, 0, 0))).isEqualTo(Duration.ofMinutes(10));
        }
    }

    @Nested
    @DisplayName("공휴일에")
    @Tag("REQ-COL-05")
    class Holiday {

        @Test
        void 평일_공휴일_피크_시간대는_60초다() {
            // given 2026-12-25 금, 성탄절
            LocalDateTime christmas = LocalDateTime.of(2026, 12, 25, 10, 0);

            // when & then
            assertThat(policy.intervalAfter(christmas)).isEqualTo(Duration.ofSeconds(60));
        }

        @Test
        void 평일_공휴일_밤은_10분이다() {
            // when & then
            assertThat(policy.intervalAfter(LocalDateTime.of(2026, 12, 25, 21, 0))).isEqualTo(Duration.ofMinutes(10));
        }
    }

    @Nested
    @DisplayName("다음 실행 시각을 정할 때")
    @Tag("REQ-COL-06")
    class NextAfter {

        @Test
        void 피크_중에는_완료_시각에_60초를_더한다() {
            // when & then
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 5, 10, 0, 15)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 5, 10, 1, 15));
        }

        @Test
        void 평일_06시55분에_끝나면_피크_시작인_07시00분으로_당긴다() {
            // when & then
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 5, 6, 55)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 5, 7, 0));
        }

        @Test
        void 평일_06시50분에_끝나면_간격과_피크_시작이_같은_07시00분이다() {
            // when & then
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 5, 6, 50)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 5, 7, 0));
        }

        @Test
        void 평일_06시49분에_끝나면_피크_전이라_10분_뒤다() {
            // when & then
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 5, 6, 49)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 5, 6, 59));
        }

        @Test
        void 일요일_23시50분에_끝나면_평일_시작인_월요일_00시00분으로_당긴다() {
            // when & then
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 8, 23, 50)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 9, 0, 0));
        }

        @Test
        void 일요일_23시20분에_끝나면_30분_뒤다() {
            // when & then
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 8, 23, 20)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 8, 23, 50));
        }

        @Test
        void 토요일_06시55분은_피크가_없어_30분_뒤다() {
            // when & then
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 7, 6, 55)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 7, 7, 25));
        }

        @Test
        void 긴_주기_구간으로_넘어갈_때는_당기지_않는다() {
            // when & then 금 19:59:30 피크 → 20:00:30
            assertThat(policy.nextAfter(LocalDateTime.of(2026, 11, 6, 19, 59, 30)))
                    .isEqualTo(LocalDateTime.of(2026, 11, 6, 20, 0, 30));
        }
    }
}
