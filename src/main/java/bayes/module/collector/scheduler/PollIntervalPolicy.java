package bayes.module.collector.scheduler;

import bayes.module.collector.config.CollectorPollProperties;
import lombok.RequiredArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

@RequiredArgsConstructor
public class PollIntervalPolicy {

    private final CollectorPollProperties properties;

    public Duration intervalAfter(LocalDateTime completedAt) {
        throw new UnsupportedOperationException();
    }

    public LocalDateTime nextAfter(LocalDateTime completedAt) {
        throw new UnsupportedOperationException();
    }
}
