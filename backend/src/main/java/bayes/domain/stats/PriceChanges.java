package bayes.domain.stats;

/** 창별 실제 주가 변화. 공시 전 마지막 종가(D-1) 대비이고 시장은 빼지 않는다 (REQ-STAT-41). 계산할 수 없는 창은 null. */
public record PriceChanges(Double win0, Double win1, Double win5, Double win20) {

    public static PriceChanges empty() {
        return new PriceChanges(null, null, null, null);
    }
}
