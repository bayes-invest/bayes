package bayes.module.web.dto;

import bayes.domain.stats.StatMarket;

import java.util.List;

public record MarketStats(StatMarket market, List<WindowStat> windows) {
}
