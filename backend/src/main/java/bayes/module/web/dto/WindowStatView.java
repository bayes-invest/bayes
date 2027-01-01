package bayes.module.web.dto;

import bayes.domain.stats.TypeStat;
import bayes.module.web.StatNumberFormat;

/** 표본이 모자란 기간은 기간과 두 통계가 null이고 sampleText는 전체 시장의 건수다. */
public record WindowStatView(
        int win,
        int sampleN,
        String sampleText,
        String periodText,
        boolean allMarketBasis,
        StatMeasureView priceChange,
        StatMeasureView marketRelative) {

    static WindowStatView from(WindowStat window) {
        String sampleText = StatNumberFormat.count(window.sampleN());
        if (window.choice() == null) {
            return new WindowStatView(window.win(), window.sampleN(), sampleText, null, false, null, null);
        }

        TypeStat stat = window.choice().stat();
        return new WindowStatView(window.win(), window.sampleN(), sampleText,
                StatNumberFormat.period(stat.periodFrom(), stat.periodTo()), window.choice().allMarketBasis(),
                StatMeasureView.of(stat.meanRet(), stat.medianRet(), stat.retWinRate(), stat.retBins(),
                        StatNumberFormat::signedPercent),
                StatMeasureView.of(stat.meanCar(), stat.medianCar(), stat.winRate(), stat.carBins(),
                        StatNumberFormat::signedPoint));
    }
}
