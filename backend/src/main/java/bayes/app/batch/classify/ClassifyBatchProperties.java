package bayes.app.batch.classify;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;

/**
 * @param chunkSize
 *            한 번에 읽고 쓸 공시 수 (REQ-STAT-31)
 */
@Validated
@ConfigurationProperties("classify-batch")
public record ClassifyBatchProperties(@Min(1) int chunkSize) {
}
