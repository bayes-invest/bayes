package bayes.module.web.service;

import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.market.Market;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import bayes.domain.stats.TypeStatLookup;
import bayes.domain.stats.TypeStatRule;
import bayes.domain.stats.port.TypeStatQuery;
import bayes.module.web.dto.DetailStats;
import bayes.module.web.dto.NoStatReason;
import bayes.module.web.dto.WindowStat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class DetailStatChooser {

    private static final List<Integer> WINDOWS = List.of(0, 1, 5, 20);
    private static final Set<DisclosureTypeCode> SUB_TYPED = Set.of(DisclosureTypeCode.RIGHTS_ISSUE,
            DisclosureTypeCode.CB_ISSUE, DisclosureTypeCode.BUYBACK);

    private final TypeStatLookup lookup;
    private final TypeStatQuery query;

    /** market이 null이면 전체 시장 통계를 고른다. */
    public DetailStats choose(
            DisclosureTypeCode type,
            DisclosureSubType subType,
            Confidence confidence,
            Market market) {
        if (!SUB_TYPED.contains(type)) {
            return statsOf(type, TypeStatRule.ALL_SUB_TYPES, market);
        }
        if (subType == DisclosureSubType.MIXED) {
            return new DetailStats(NoStatReason.MIXED, List.of());
        }
        if (subType == null || confidence != Confidence.CERTAIN) {
            return new DetailStats(NoStatReason.UNREAD, List.of());
        }
        return statsOf(type, subType.name(), market);
    }

    private DetailStats statsOf(DisclosureTypeCode type, String subType, Market market) {
        List<WindowStat> windows = WINDOWS.stream().map(win -> windowOf(type, subType, market, win)).toList();
        boolean nothingToShow = windows.stream().allMatch(window -> window.choice() == null);
        return new DetailStats(nothingToShow ? NoStatReason.SMALL_SAMPLE : null, windows);
    }

    private WindowStat windowOf(DisclosureTypeCode type, String subType, Market market, int win) {
        return lookup.find(type, subType, market, win)
                .map(choice -> new WindowStat(win, choice, choice.stat().sampleN()))
                .orElseGet(() -> new WindowStat(win, null, allMarketSample(type, subType, win)));
    }

    private int allMarketSample(DisclosureTypeCode type, String subType, int win) {
        return query.find(type, subType, StatMarket.ALL)
                .stream()
                .filter(row -> row.win() == win)
                .mapToInt(TypeStat::sampleN)
                .findFirst()
                .orElse(0);
    }
}
