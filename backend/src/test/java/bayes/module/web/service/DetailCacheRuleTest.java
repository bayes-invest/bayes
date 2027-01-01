package bayes.module.web.service;

import bayes.domain.disclosure.ProcessingStage;
import bayes.module.web.dto.DetailStats;
import bayes.module.web.dto.NoStatReason;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-22")
class DetailCacheRuleTest {

    private static final DetailStats 보일_통계가_있다 = new DetailStats(null, List.of());

    @Nested
    @DisplayName("곧 바뀔 응답")
    class Unsettled {

        @ParameterizedTest
        @EnumSource
        void 통계를_읽지_못했으면_어느_단계든_굳지_않았다(ProcessingStage stage) {
            // when & then
            assertThat(DetailCacheRule.isSettled(stage, null)).isFalse();
        }

        @ParameterizedTest
        @EnumSource
        void 원문을_읽는_중이면_통계를_못_보이는_이유와_상관없이_굳지_않았다(NoStatReason reason) {
            // when & then
            assertThat(DetailCacheRule.isSettled(ProcessingStage.COLLECTED, new DetailStats(reason, List.of())))
                    .isFalse();
        }

        @Test
        void 원문을_읽는_중이면_통계가_있어도_굳지_않았다() {
            // when & then
            assertThat(DetailCacheRule.isSettled(ProcessingStage.COLLECTED, 보일_통계가_있다)).isFalse();
        }
    }

    @Nested
    @DisplayName("굳은 응답")
    class Settled {

        @ParameterizedTest
        @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "COLLECTED")
        void 원문_처리가_끝났고_통계가_있으면_굳었다(ProcessingStage stage) {
            // when & then
            assertThat(DetailCacheRule.isSettled(stage, 보일_통계가_있다)).isTrue();
        }

        @ParameterizedTest
        @EnumSource
        void 보일_통계가_없는_이유가_있는_것은_실패가_아니라_굳었다(NoStatReason reason) {
            // when & then
            assertThat(DetailCacheRule.isSettled(ProcessingStage.FAILED, new DetailStats(reason, List.of())))
                    .isTrue();
        }
    }
}
