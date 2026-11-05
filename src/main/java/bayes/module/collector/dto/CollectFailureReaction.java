package bayes.module.collector.dto;

import java.time.Duration;

/** minNextInterval이 Duration.ZERO면 다음 간격에 하한을 걸지 않는다. */
public record CollectFailureReaction(boolean alert, boolean stopCollection, Duration minNextInterval) {
}
