package bayes.module.web.dto;

import java.util.List;

public record DetailStatsView(NoStatReason reason, List<WindowStatView> windows) {

    public static DetailStatsView from(DetailStats stats) {
        return new DetailStatsView(stats.reason(), stats.windows().stream().map(WindowStatView::from).toList());
    }
}
