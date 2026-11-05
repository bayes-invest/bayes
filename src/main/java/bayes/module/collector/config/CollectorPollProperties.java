package bayes.module.collector.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.time.LocalTime;

@ConfigurationProperties("collector.poll")
public record CollectorPollProperties(
        Duration peakInterval,
        Duration offPeakInterval,
        Duration weekendInterval,
        LocalTime peakStart,
        LocalTime peakEnd,
        Duration rateLimitedInterval,
        Duration maintenanceInterval) {
}
