package bayes.module.collector.dto;

import java.util.Optional;

public record CollectResult(int registered, int pagesRead, Optional<CollectFailureReaction> failure) {
}
