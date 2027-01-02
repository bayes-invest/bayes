package bayes.module.web.dto;

import bayes.common.disclaimer.Disclaimer;
import bayes.domain.disclosure.Confidence;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import bayes.module.web.DetailTypeName;
import bayes.module.web.StatNumberFormat;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** periodText는 모든 유형의 표본 기간을 합친 것이고, 보일 유형이 없으면 null이다. */
public record StatListView(String periodText, List<TypeView> types, String statNotice) {

    /** sub는 세부 유형으로 나누지 않는 유형이면 null이다. */
    public record TypeView(String type, String sub, String name, String periodText, List<MarketView> markets) {
    }

    public record MarketView(StatMarket market, List<PeriodView> windows) {
    }

    public record PeriodView(
            int win,
            int sampleN,
            String sampleText,
            boolean allMarketBasis,
            double mean,
            String meanText,
            double median,
            String medianText) {
    }

    public static StatListView from(List<TypeStats> types) {
        return new StatListView(periodText(types), types.stream().map(StatListView::typeView).toList(),
                Disclaimer.STAT_NOTICE);
    }

    private static String periodText(List<TypeStats> types) {
        List<TypeStat> stats = types.stream()
                .map(TypeStats::markets)
                .flatMap(Collection::stream)
                .map(MarketStats::windows)
                .flatMap(Collection::stream)
                .map(window -> window.choice().stat())
                .toList();
        if (stats.isEmpty()) {
            return null;
        }

        LocalDate from = stats.stream().map(TypeStat::periodFrom).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate to = stats.stream().map(TypeStat::periodTo).max(Comparator.naturalOrder()).orElseThrow();
        return StatNumberFormat.period(from, to);
    }

    private static TypeView typeView(TypeStats stats) {
        return new TypeView(stats.type().name(), stats.subType() == null ? null : stats.subType().name(),
                DetailTypeName.of(stats.type(), stats.subType(), Confidence.CERTAIN), periodText(List.of(stats)),
                stats.markets().stream().map(StatListView::marketView).toList());
    }

    private static MarketView marketView(MarketStats market) {
        return new MarketView(market.market(), market.windows().stream().map(StatListView::periodView).toList());
    }

    private static PeriodView periodView(WindowStat window) {
        TypeStat stat = window.choice().stat();
        return new PeriodView(window.win(), window.sampleN(), StatNumberFormat.count(window.sampleN()),
                window.choice().allMarketBasis(), stat.meanRet(), StatNumberFormat.signedPercent(stat.meanRet()),
                stat.medianRet(), StatNumberFormat.signedPercent(stat.medianRet()));
    }
}
