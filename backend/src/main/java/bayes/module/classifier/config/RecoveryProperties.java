package bayes.module.classifier.config;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("classifier.recovery")
public record RecoveryProperties(
        @NotNull @DurationMin(millis = 1) Duration interval,
        @NotNull @DurationMin(millis = 1) Duration stuckAfter,
        @Min(1) int batchSize) {
}
