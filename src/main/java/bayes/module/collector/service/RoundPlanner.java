package bayes.module.collector.service;

import bayes.module.collector.config.CollectorPollProperties;
import bayes.module.collector.config.CollectorRoundProperties;
import bayes.module.collector.dto.RoundPlan;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@RequiredArgsConstructor
public class RoundPlanner {

    private final CollectorPollProperties pollProperties;
    private final CollectorRoundProperties roundProperties;

    public RoundPlan plan(LocalDateTime now, LocalDateTime lastSweepAt, LocalDate lastRoundDate) {
        throw new UnsupportedOperationException();
    }
}
