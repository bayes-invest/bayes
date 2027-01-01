package bayes.domain.stats;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.market.Market;
import bayes.domain.stats.port.TypeStatQuery;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
public class TypeStatLookup {

    private final TypeStatQuery query;

    /** 시장 통계의 표본이 부족하거나 시장을 모르면(null) ALL 통계를, ALL도 부족하면 빈 값을 돌려준다. */
    public Optional<StatChoice> find(DisclosureTypeCode type, String subType, Market market, int win) {
        Optional<TypeStat> marketStat = market == null
                ? Optional.empty()
                : enoughSample(query.find(type, subType, StatMarket.from(market)), win);
        if (marketStat.isPresent()) {
            return marketStat.map(stat -> new StatChoice(stat, false));
        }

        // 명세 §10.6 (REQ-STAT-24): 시장별 표본이 30건 미만이면 ALL 통계로 대체한다. 판정은 창마다 (PLAN-54 D1)
        return enoughSample(query.find(type, subType, StatMarket.ALL), win).map(stat -> new StatChoice(stat, true));
    }

    // 명세 §10.4 (REQ-STAT-21): 표본 30건 미만은 노출하지 않는다
    private static Optional<TypeStat> enoughSample(List<TypeStat> rows, int win) {
        return rows.stream()
                .filter(row -> row.win() == win && row.sampleN() >= TypeStatRule.MIN_VISIBLE_SAMPLE)
                .findFirst();
    }
}
