package bayes.domain.stats;

/** allMarketBasis가 true면 시장 통계 대신 ALL 통계를 고른 것이다 (REQ-STAT-24, "전체 시장 기준" 표시). */
public record StatChoice(TypeStat stat, boolean allMarketBasis) {
}
