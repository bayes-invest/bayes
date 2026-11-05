package bayes.module.collector.dto;

import java.time.Duration;

public record CollectFailureReaction(boolean alert, boolean stopCollection, Duration minNextInterval) {
}
