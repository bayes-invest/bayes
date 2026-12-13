package bayes.domain.stats;

/** 창별 누적 초과수익률. 계산할 수 없는 창은 null. */
public record Cars(Double win0, Double win1, Double win5, Double win20) {

    public static Cars empty() {
        return new Cars(null, null, null, null);
    }
}
