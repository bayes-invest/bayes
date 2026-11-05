package bayes.module.collector.scheduler;

import bayes.module.collector.dto.CollectFailureReaction;
import bayes.module.collector.fixture.PollPropertiesFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.support.SimpleTriggerContext;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class PollTriggerTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 5, 10, 0); // 목, 피크

    private final Clock clock = Clock.fixed(at(NOW), SEOUL);

    private final PollTrigger trigger = new PollTrigger(new PollIntervalPolicy(PollPropertiesFixture.명세_기준()), clock);

    private static Instant at(LocalDateTime kst) {
        return kst.atZone(SEOUL).toInstant();
    }

    private static SimpleTriggerContext completedAt(LocalDateTime kst) {
        Instant completion = at(kst);
        return new SimpleTriggerContext(completion, completion, completion);
    }

    @Nested
    @DisplayName("정상 주기에서")
    @Tag("REQ-COL-06")
    class Normal {

        @Test
        void 첫_실행은_지금이다() {
            // when & then
            assertThat(trigger.nextExecution(new SimpleTriggerContext(clock))).isEqualTo(at(NOW));
        }

        @Test
        void 직전_완료_시각에_정책_간격을_더한다() {
            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 0, 40))))
                    .isEqualTo(at(LocalDateTime.of(2026, 11, 5, 10, 1, 40)));
        }

        @Test
        void 피크_직전에_끝나면_피크_시작으로_당긴다() {
            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 6, 55))))
                    .isEqualTo(at(LocalDateTime.of(2026, 11, 5, 7, 0)));
        }
    }

    @Nested
    @DisplayName("요청 제한(020) 반응 뒤")
    @Tag("REQ-COL-20")
    class RateLimited {

        @Test
        void 다음_한_번은_10분_뒤다() {
            // given
            trigger.apply(new CollectFailureReaction(true, false, Duration.ofMinutes(10)));

            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 0))))
                    .isEqualTo(at(LocalDateTime.of(2026, 11, 5, 10, 10)));
        }

        @Test
        void 그_다음부터는_정책_간격으로_돌아온다() {
            // given
            trigger.apply(new CollectFailureReaction(true, false, Duration.ofMinutes(10)));
            trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 0)));

            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 10))))
                    .isEqualTo(at(LocalDateTime.of(2026, 11, 5, 10, 11)));
        }

        @Test
        void 정책_간격이_하한보다_길면_정책_간격을_쓴다() {
            // given 토요일 30분 주기
            trigger.apply(new CollectFailureReaction(true, false, Duration.ofMinutes(10)));

            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 7, 10, 0))))
                    .isEqualTo(at(LocalDateTime.of(2026, 11, 7, 10, 30)));
        }
    }

    @Nested
    @DisplayName("점검(800) 반응 뒤")
    @Tag("REQ-COL-22")
    class Maintenance {

        @Test
        void 다음_한_번은_5분_뒤다() {
            // given
            trigger.apply(new CollectFailureReaction(false, false, Duration.ofMinutes(5)));

            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 0))))
                    .isEqualTo(at(LocalDateTime.of(2026, 11, 5, 10, 5)));
        }
    }

    @Nested
    @DisplayName("하한이 없는 실패 반응 뒤")
    @Tag("REQ-COL-23")
    class GiveUpRound {

        @Test
        void 다음_주기는_정책_간격이다() {
            // given
            trigger.apply(new CollectFailureReaction(false, false, Duration.ZERO));

            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 0))))
                    .isEqualTo(at(LocalDateTime.of(2026, 11, 5, 10, 1)));
        }
    }

    @Nested
    @DisplayName("수집 중단 반응 뒤")
    @Tag("REQ-COL-21")
    class Stop {

        @Test
        void 다음_실행이_없다() {
            // given
            trigger.apply(new CollectFailureReaction(true, true, Duration.ZERO));

            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 0)))).isNull();
        }

        @Test
        void 이후에도_계속_다음_실행이_없다() {
            // given
            trigger.apply(new CollectFailureReaction(true, true, Duration.ZERO));
            trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 0)));

            // when & then
            assertThat(trigger.nextExecution(completedAt(LocalDateTime.of(2026, 11, 5, 10, 1)))).isNull();
        }
    }
}
