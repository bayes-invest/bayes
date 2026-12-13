package bayes.domain.stats.port;

import java.time.LocalDate;

public interface TypeStatRepository {

    /** event_return을 TypeStatRule대로 유형별로 집계해 type_stat에 upsert하고, 이번 집계에 없는 키의 행은 지운다. 쓴 행 수를 돌려준다. */
    int aggregate(LocalDate baseDate);
}
