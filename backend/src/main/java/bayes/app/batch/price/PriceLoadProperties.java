package bayes.app.batch.price;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;

/**
 * @param dailyWindow
 *            dailyPriceJob이 기준일을 끝으로 다시 적재할 평일 수 (PLAN-46 D5)
 * @param writeChunkSize
 *            한 번에 upsert할 행 수 (REQ-STAT-31)
 */
@Validated
@ConfigurationProperties("price-load")
public record PriceLoadProperties(@Min(1) int dailyWindow, @Min(1) int writeChunkSize) {
}
