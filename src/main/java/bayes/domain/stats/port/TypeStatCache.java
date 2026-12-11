package bayes.domain.stats.port;

public interface TypeStatCache {

    /** 유형 통계 캐시를 모두 지운다. 지우지 못하면 예외를 던진다 (PLAN-54 D3). */
    void evictAll();
}
