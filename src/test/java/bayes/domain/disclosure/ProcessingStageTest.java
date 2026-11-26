package bayes.domain.disclosure;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;

import static bayes.common.error.ErrorCode.ILLEGAL_STATE_TRANSITION;
import static bayes.domain.disclosure.ProcessingStage.CLASSIFIED;
import static bayes.domain.disclosure.ProcessingStage.COLLECTED;
import static bayes.domain.disclosure.ProcessingStage.COMPLETED;
import static bayes.domain.disclosure.ProcessingStage.FAILED;
import static bayes.domain.disclosure.ProcessingStage.SUMMARIZED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("REQ-BASE-46")
class ProcessingStageTest {

    private static final Set<String> ALLOWED = Set.of(
            "COLLECTED>CLASSIFIED",
            "CLASSIFIED>SUMMARIZED",
            "SUMMARIZED>COMPLETED",
            "COLLECTED>FAILED",
            "CLASSIFIED>FAILED",
            "SUMMARIZED>FAILED");

    static Stream<Arguments> allowed() {
        return Stream.of(
                Arguments.of(COLLECTED, CLASSIFIED),
                Arguments.of(CLASSIFIED, SUMMARIZED),
                Arguments.of(SUMMARIZED, COMPLETED),
                Arguments.of(COLLECTED, FAILED),
                Arguments.of(CLASSIFIED, FAILED),
                Arguments.of(SUMMARIZED, FAILED));
    }

    static Stream<Arguments> disallowed() {
        return Arrays.stream(ProcessingStage.values())
                .flatMap(from -> Arrays.stream(ProcessingStage.values()).map(to -> Arguments.of(from, to)))
                .filter(pair -> !ALLOWED.contains(pair.get()[0] + ">" + pair.get()[1]));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("allowed")
    void 허용된_전이는_갈_수_있다(ProcessingStage from, ProcessingStage to) {
        // when & then
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("allowed")
    void 허용된_전이는_다음_단계를_돌려준다(ProcessingStage from, ProcessingStage to) {
        // when & then
        assertThat(from.transitionTo(to)).isEqualTo(to);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("disallowed")
    void 그_밖의_전이는_갈_수_없다(ProcessingStage from, ProcessingStage to) {
        // when & then
        assertThat(from.canTransitionTo(to)).isFalse();
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("disallowed")
    void 그_밖의_전이는_상태_전이_오류다(ProcessingStage from, ProcessingStage to) {
        // when & then
        assertThatThrownBy(() -> from.transitionTo(to))
                .isInstanceOf(BayesException.class)
                .extracting(e -> ((BayesException) e).getErrorCode())
                .isEqualTo(ILLEGAL_STATE_TRANSITION);
    }
}
