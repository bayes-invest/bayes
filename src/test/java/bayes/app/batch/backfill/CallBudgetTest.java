package bayes.app.batch.backfill;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static bayes.common.error.ErrorCode.INVALID_INPUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// PLAN-39 D3: 실행마다 DART 호출 예산을 두고 다 쓰면 멈춘다
@Tag("REQ-PRE-01")
class CallBudgetTest {

    @Test
    void 한도만큼은_쓰고_그다음은_거절한다() {
        // given
        CallBudget budget = new CallBudget(3);

        // when & then
        assertThat(budget.tryUse()).isTrue();
        assertThat(budget.tryUse()).isTrue();
        assertThat(budget.tryUse()).isTrue();
        assertThat(budget.tryUse()).isFalse();
    }

    @Test
    void 한도가_1이면_한_번만_쓴다() {
        // given
        CallBudget budget = new CallBudget(1);

        // when & then
        assertThat(budget.tryUse()).isTrue();
        assertThat(budget.tryUse()).isFalse();
    }

    @Test
    void 한_번_다_쓰면_계속_거절한다() {
        // given
        CallBudget budget = new CallBudget(1);
        budget.tryUse();
        budget.tryUse();

        // when & then
        assertThat(budget.tryUse()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void 한도가_0_이하면_입력_오류다(int limit) {
        // when & then
        assertThatThrownBy(() -> new CallBudget(limit))
                .isInstanceOf(BayesException.class)
                .extracting(e -> ((BayesException) e).getErrorCode())
                .isEqualTo(INVALID_INPUT);
    }
}
