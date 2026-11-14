package bayes.module.collector.config;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.time.LocalTime;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("collector.poll")
public record CollectorPollProperties(
        @NotNull @DurationMin(millis = 1) Duration peakInterval,
        @NotNull @DurationMin(millis = 1) Duration offPeakInterval,
        @NotNull @DurationMin(millis = 1) Duration weekendInterval,
        @NotNull LocalTime peakStart,
        @NotNull LocalTime peakEnd,
        @NotNull @DurationMin(millis = 1) Duration rateLimitedInterval,
        @NotNull @DurationMin(millis = 1) Duration maintenanceInterval) {

    @AssertTrue(message = "peak-start는 peak-end보다 앞서야 한다")
    public boolean isPeakWindowOrdered() {
        return peakStart == null || peakEnd == null || peakStart.isBefore(peakEnd);
    }
}
