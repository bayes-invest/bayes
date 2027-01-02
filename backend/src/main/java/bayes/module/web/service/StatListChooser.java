package bayes.module.web.service;

import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.market.Market;
import bayes.domain.stats.StatChoice;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStatLookup;
import bayes.domain.stats.TypeStatRule;
import bayes.module.web.dto.MarketStats;
import bayes.module.web.dto.TypeStats;
import bayes.module.web.dto.WindowStat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class StatListChooser {

    private static final List<Integer> WINDOWS = List.of(0, 1, 5, 20);
    private static final List<Target> TARGETS = List.of(
            new Target(DisclosureTypeCode.RIGHTS_ISSUE, DisclosureSubType.THIRD_PARTY),
            new Target(DisclosureTypeCode.RIGHTS_ISSUE, DisclosureSubType.SHAREHOLDER),
            new Target(DisclosureTypeCode.RIGHTS_ISSUE, DisclosureSubType.PUBLIC),
            new Target(DisclosureTypeCode.CB_ISSUE, DisclosureSubType.PRIVATE),
            new Target(DisclosureTypeCode.CB_ISSUE, DisclosureSubType.PUBLIC),
            new Target(DisclosureTypeCode.BUYBACK, DisclosureSubType.DIRECT),
            new Target(DisclosureTypeCode.BUYBACK, DisclosureSubType.TRUST),
            new Target(DisclosureTypeCode.STOCK_CANCEL, null),
            new Target(DisclosureTypeCode.BONUS_ISSUE, null),
            new Target(DisclosureTypeCode.SUPPLY_CONTRACT, null),
            new Target(DisclosureTypeCode.MAJOR_STAKE, null));

    private final TypeStatLookup lookup;

    private record Target(DisclosureTypeCode type, DisclosureSubType subType) {

        String subTypeKey() {
            return subType == null ? TypeStatRule.ALL_SUB_TYPES : subType.name();
        }
    }

    /** 전체 시장에서 한 기간이라도 표본이 모자란 유형은 뺀다. 그래서 돌려준 모든 기간에 통계가 있다. */
    public List<TypeStats> choose() {
        return TARGETS.stream().map(this::statsOf).flatMap(Optional::stream).toList();
    }

    private Optional<TypeStats> statsOf(Target target) {
        List<WindowStat> allMarket = allMarketWindows(target);
        if (allMarket.size() < WINDOWS.size()) {
            return Optional.empty();
        }
        return Optional.of(new TypeStats(target.type(), target.subType(),
                List.of(new MarketStats(StatMarket.ALL, allMarket),
                        new MarketStats(StatMarket.KOSPI, marketWindows(target, Market.KOSPI)),
                        new MarketStats(StatMarket.KOSDAQ, marketWindows(target, Market.KOSDAQ)))));
    }

    // 사용자가 전체 시장을 고른 것이라 대체로 표시하지 않는다
    private List<WindowStat> allMarketWindows(Target target) {
        return marketWindows(target, null).stream()
                .map(window -> new WindowStat(window.win(), new StatChoice(window.choice().stat(), false),
                        window.sampleN()))
                .toList();
    }

    private List<WindowStat> marketWindows(Target target, Market market) {
        return WINDOWS.stream()
                .flatMap(win -> lookup.find(target.type(), target.subTypeKey(), market, win)
                        .map(choice -> new WindowStat(win, choice, choice.stat().sampleN()))
                        .stream())
                .toList();
    }
}
