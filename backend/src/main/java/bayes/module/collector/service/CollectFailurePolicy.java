package bayes.module.collector.service;

import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.module.collector.config.CollectorPollProperties;
import bayes.module.collector.dto.CollectFailureReaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

@Component
@RequiredArgsConstructor
public class CollectFailurePolicy {

    private static final String DART_MAINTENANCE_STATUS = "800";

    private final CollectorPollProperties properties;

    public CollectFailureReaction react(ExternalSourceException e) {
        if (e.getErrorCode() == EXTERNAL_RATE_LIMITED) {
            return new CollectFailureReaction(true, false, properties.rateLimitedInterval());
        }
        if (e.getErrorCode() == EXTERNAL_AUTH_FAILED) {
            return new CollectFailureReaction(true, true, Duration.ZERO);
        }
        if (isDartMaintenance(e)) {
            return new CollectFailureReaction(false, false, properties.maintenanceInterval());
        }
        return new CollectFailureReaction(false, false, Duration.ZERO);
    }

    private static boolean isDartMaintenance(ExternalSourceException e) {
        return e.getErrorCode() == EXTERNAL_UNAVAILABLE
                && e.getSource() == ExternalSource.DART
                && e.getExternalStatus().filter(DART_MAINTENANCE_STATUS::equals).isPresent();
    }
}
