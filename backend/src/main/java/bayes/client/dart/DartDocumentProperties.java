package bayes.client.dart;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("client.dart.document")
public record DartDocumentProperties(
        @Min(1) int limitForPeriod,
        @NotNull @DurationMin(millis = 1) Duration refreshPeriod,
        @NotNull Duration timeout,
        @Min(1) int maxBytes) {
}
