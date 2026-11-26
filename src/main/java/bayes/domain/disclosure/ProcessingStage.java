package bayes.domain.disclosure;

import bayes.common.error.BayesException;

import java.util.Set;

import static bayes.common.error.ErrorCode.ILLEGAL_STATE_TRANSITION;

public enum ProcessingStage {

    COLLECTED,
    CLASSIFIED,
    SUMMARIZED,
    COMPLETED,
    FAILED,
    BACKFILLED;

    public boolean canTransitionTo(ProcessingStage next) {
        return nextStages().contains(next);
    }

    private Set<ProcessingStage> nextStages() {
        return switch (this) {
            case COLLECTED -> Set.of(CLASSIFIED, FAILED);
            case CLASSIFIED -> Set.of(SUMMARIZED, FAILED);
            case SUMMARIZED -> Set.of(COMPLETED, FAILED);
            case COMPLETED, FAILED, BACKFILLED -> Set.of();
        };
    }

    public ProcessingStage transitionTo(ProcessingStage next) {
        if (!canTransitionTo(next)) {
            throw new BayesException(ILLEGAL_STATE_TRANSITION, this + " -> " + next);
        }
        return next;
    }
}
