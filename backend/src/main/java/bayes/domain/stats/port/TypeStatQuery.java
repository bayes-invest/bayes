package bayes.domain.stats.port;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;

import java.util.List;

public interface TypeStatQuery {

    /** 키의 창별 통계 행을 돌려준다. 행이 없으면 빈 목록. */
    List<TypeStat> find(DisclosureTypeCode type, String subType, StatMarket market);
}
