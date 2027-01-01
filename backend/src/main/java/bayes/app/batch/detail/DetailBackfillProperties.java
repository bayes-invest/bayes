package bayes.app.batch.detail;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;

@Validated
@ConfigurationProperties("detail-backfill")
public record DetailBackfillProperties(@Min(1) int callBudget, @Min(1) int chunkSize) {
}
