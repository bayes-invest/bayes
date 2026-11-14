package bayes.module.collector.scheduler;

import bayes.module.collector.fixture.MutableClock;
import bayes.module.collector.fixture.PollPropertiesFixture;
import bayes.module.collector.fixture.RoundPropertiesFixture;
import net.javacrumbs.shedlock.core.LockConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CollectorPollSchedulerTest {

    // 2026-11-16 월, 2026-11-14 토
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 16);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 11, 14);

    // DART 호출 한 번의 최악(연결 3초 + 읽기 10초를 4번, 대기 2 + 4 + 8초) 약 66초
    private static final Duration WORST_PAGE_CALL = Duration.ofSeconds(70);

    private final MutableClock clock = MutableClock.at(MONDAY.atTime(10, 0));

    private final CollectorPollScheduler scheduler = new CollectorPollScheduler(null, null,
            new PollIntervalPolicy(PollPropertiesFixture.명세_기준()), null, clock, RoundPropertiesFixture.명세_기준());

    @Nested
    @DisplayName("잠금의 최소 유지 시간은")
    @Tag("REQ-COL-17")
    class AtLeast {

        @Test
        void 평일_피크에는_다음_회차까지_60초에서_5초를_뺀_55초다() {
            // when
            LockConfiguration config = scheduler.lockConfiguration();

            // then
            assertThat(config.getLockAtLeastFor()).isEqualTo(Duration.ofSeconds(55));
        }

        @Test
        void 피크_시작_직전에는_당겨진_다음_회차까지만_유지한다() {
            // given: 06:55에 시작하면 다음 회차는 10분 뒤가 아니라 07:00
            clock.setTo(MONDAY.atTime(6, 55));

            // when & then
            assertThat(scheduler.lockConfiguration().getLockAtLeastFor()).isEqualTo(Duration.ofSeconds(295));
        }

        @Test
        void 주말에는_30분에서_5초를_뺀_시간이다() {
            // given
            clock.setTo(SATURDAY.atTime(10, 0));

            // when & then
            assertThat(scheduler.lockConfiguration().getLockAtLeastFor())
                    .isEqualTo(Duration.ofMinutes(30).minusSeconds(5));
        }
    }

    @Nested
    @DisplayName("잠금의 최대 유지 시간은")
    @Tag("REQ-COL-18")
    class AtMost {

        @Test
        void 전날과_당일_두_대상이_각자_안전망_상한과_DART_호출_한_번의_최악_시간을_쓴_것보다_길다() {
            // given
            Duration worstTarget = RoundPropertiesFixture.명세_기준().sweepTimeLimit().plus(WORST_PAGE_CALL);

            // when & then
            assertThat(scheduler.lockConfiguration().getLockAtMostFor()).isGreaterThan(worstTarget.multipliedBy(2));
        }

        @Test
        void 최소_유지_시간_이상이다() {
            // given
            clock.setTo(SATURDAY.atTime(10, 0));

            // when
            LockConfiguration config = scheduler.lockConfiguration();

            // then
            assertThat(config.getLockAtMostFor()).isGreaterThanOrEqualTo(config.getLockAtLeastFor());
        }
    }
}
