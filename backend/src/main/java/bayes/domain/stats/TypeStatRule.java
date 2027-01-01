package bayes.domain.stats;

/** 유형 통계 집계 기준. 집계는 SQL 한 쿼리라(REQ-STAT-22) 저장소가 이 값을 쓴다. */
public final class TypeStatRule {

    /** 명세 §10.4 (REQ-STAT-21): 표본 30건 미만은 노출하지 않는다. */
    public static final int MIN_VISIBLE_SAMPLE = 30;

    /** 명세 §10.4 (REQ-STAT-16): 상, 하위 1% 윈저라이즈. */
    public static final double WINSOR_LOWER = 0.01;
    public static final double WINSOR_UPPER = 0.99;

    /** 세부 유형이 없는 집계의 sub_type (REQ-DB-14). */
    public static final String ALL_SUB_TYPES = "-";

    /** REQ-STAT-42: 8구간의 경계. 경계 값은 위 구간에 들어간다. */
    private static final double[] BIN_EDGES = {-0.15, -0.10, -0.05, 0, 0.05, 0.10, 0.15};

    private TypeStatRule() {
    }

    public static double[] binEdges() {
        return BIN_EDGES.clone();
    }
}
