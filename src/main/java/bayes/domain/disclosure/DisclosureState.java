package bayes.domain.disclosure;

import java.time.Instant;

public record DisclosureState(
        Instant firstSeenAt,
        boolean correction,
        String originalRceptNo,
        DisclosureTypeCode typeCode,
        ProcessingStage processingStage,
        Instant stageUpdatedAt,
        int retryCount,
        long version) {
}
