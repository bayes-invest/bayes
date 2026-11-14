package bayes.module.collector.config;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("collector.round")
public record CollectorRoundProperties(
        @NotNull @DurationMin(millis = 1) Duration roundTimeLimit,
        @NotNull @DurationMin(millis = 1) Duration sweepInterval,
        @NotNull @DurationMin(millis = 1) Duration sweepTimeLimit) {
}
