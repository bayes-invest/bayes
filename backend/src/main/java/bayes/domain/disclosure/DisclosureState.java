package bayes.domain.disclosure;

import java.time.Instant;

public record DisclosureState(
        Instant firstSeenAt,
        boolean correction,
        String originalRceptNo,
        DisclosureTypeCode typeCode,
        DisclosureDetail detail,
        ProcessingStage processingStage,
        Instant stageUpdatedAt,
        int retryCount,
        long version) {
}
