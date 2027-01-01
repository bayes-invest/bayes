package bayes.module.web.dto;

import bayes.module.web.StatNumberFormat;

import java.util.List;
import java.util.function.DoubleFunction;

/** bins는 하락이 큰 구간부터 차례로 8개다 (REQ-STAT-42). */
public record StatMeasureView(
        double mean,
        String meanText,
        double median,
        String medianText,
        double positive,
        String positiveText,
        List<BinView> bins) {

    public record BinView(int count, String countText) {
    }

    static StatMeasureView of(
            double mean,
            double median,
            double positive,
            List<Integer> bins,
            DoubleFunction<String> format) {
        return new StatMeasureView(mean, format.apply(mean), median, format.apply(median), positive,
                StatNumberFormat.share(positive),
                bins.stream().map(count -> new BinView(count, StatNumberFormat.count(count))).toList());
    }
}
