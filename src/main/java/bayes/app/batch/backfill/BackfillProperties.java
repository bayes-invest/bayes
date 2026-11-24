package bayes.app.batch.backfill;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;

@Validated
@ConfigurationProperties("backfill")
public record BackfillProperties(@Min(1) int callBudget) {
}
