package bayes.app.batch.backfill;

import bayes.common.error.BayesException;

import static bayes.common.error.ErrorCode.INVALID_INPUT;

/** 한 번 실행할 때 쓸 수 있는 DART 호출 수 (PLAN-39 D3). */
public class CallBudget {

    private final int limit;
    private int used;

    public CallBudget(int limit) {
        if (limit < 1) {
            throw new BayesException(INVALID_INPUT, "limit=" + limit);
        }
        this.limit = limit;
    }

    public boolean tryUse() {
        if (used >= limit) {
            return false;
        }
        used++;
        return true;
    }
}
