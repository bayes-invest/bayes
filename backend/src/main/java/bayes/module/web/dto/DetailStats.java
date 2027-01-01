package bayes.module.web.dto;

import java.util.List;

/** 모든 기간을 보일 수 없을 때만 reason이 있다. 한 기간이라도 보일 수 있으면 null이다. */
public record DetailStats(NoStatReason reason, List<WindowStat> windows) {
}
