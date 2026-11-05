package bayes.module.collector.service;

import bayes.common.error.ExternalSourceException;
import bayes.module.collector.config.CollectorPollProperties;
import bayes.module.collector.dto.CollectFailureReaction;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class CollectFailurePolicy {

    private final CollectorPollProperties properties;

    public CollectFailureReaction react(ExternalSourceException e) {
        throw new UnsupportedOperationException();
    }
}
