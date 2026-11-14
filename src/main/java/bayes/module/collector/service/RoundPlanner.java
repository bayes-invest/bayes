package bayes.module.collector.service;

import bayes.module.collector.config.CollectorPollProperties;
import bayes.module.collector.config.CollectorRoundProperties;
import bayes.module.collector.dto.RoundPlan;
import bayes.module.collector.dto.RoundTarget;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class RoundPlanner {

    private final CollectorPollProperties pollProperties;
    private final CollectorRoundProperties roundProperties;

    public RoundPlan plan(LocalDateTime now, LocalDateTime lastSweepAt, LocalDate lastRoundDate) {
        LocalDate today = now.toLocalDate();
        List<RoundTarget> targets = new ArrayList<>();

        if (lastRoundDate != null && lastRoundDate.isBefore(today)) {
            targets.add(new RoundTarget(lastRoundDate, true));
        }
        targets.add(new RoundTarget(today, isSweepDue(now, lastSweepAt)));
        return new RoundPlan(List.copyOf(targets));
    }

    private boolean isSweepDue(LocalDateTime now, LocalDateTime lastSweepAt) {
        if (!isInSweepWindow(now)) {
            return false;
        }
        return lastSweepAt == null || !now.isBefore(lastSweepAt.plus(roundProperties.sweepInterval()));
    }

    private boolean isInSweepWindow(LocalDateTime now) {
        DayOfWeek day = now.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return false;
        }
        LocalTime time = now.toLocalTime();
        return !time.isBefore(pollProperties.peakStart()) && time.isBefore(pollProperties.peakEnd());
    }
}
