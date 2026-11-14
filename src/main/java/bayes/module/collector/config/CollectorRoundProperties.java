package bayes.module.collector.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("collector.round")
public record CollectorRoundProperties(Duration roundTimeLimit, Duration sweepInterval, Duration sweepTimeLimit) {
}
