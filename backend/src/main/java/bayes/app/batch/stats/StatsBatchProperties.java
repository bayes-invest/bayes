package bayes.app.batch.stats;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;

/**
 * @param chunkSize
 *            한 번에 읽고 쓸 공시 수 (REQ-STAT-31)
 * @param d0RecheckDays
 *            접수일이 기준일에서 이 일수 안인 공시는 D0를 다시 계산한다. 늦게 채워진 거래일 달력을 반영한다
 */
@Validated
@ConfigurationProperties("stats-batch")
public record StatsBatchProperties(@Min(1) int chunkSize, @Min(1) int d0RecheckDays) {
}
