package bayes.module.collector.scheduler;

import bayes.module.collector.config.CollectorPollProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PollIntervalPolicy {

    private final CollectorPollProperties properties;

    public Duration intervalAfter(LocalDateTime completedAt) {
        if (isWeekend(completedAt.getDayOfWeek())) {
            return properties.weekendInterval();
        }
        LocalTime time = completedAt.toLocalTime();
        boolean peak = !time.isBefore(properties.peakStart()) && time.isBefore(properties.peakEnd());
        return peak ? properties.peakInterval() : properties.offPeakInterval();
    }

    private static boolean isWeekend(DayOfWeek day) {
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    public LocalDateTime nextAfter(LocalDateTime completedAt) {
        Duration current = intervalAfter(completedAt);
        LocalDateTime candidate = completedAt.plus(current);
        for (LocalDateTime boundary : boundariesWithin(completedAt, candidate)) {
            if (intervalAfter(boundary).compareTo(current) < 0) {
                return boundary;
            }
        }
        return candidate;
    }

    private List<LocalDateTime> boundariesWithin(LocalDateTime from, LocalDateTime to) {
        List<LocalDateTime> boundaries = new ArrayList<>();
        for (LocalDate day = from.toLocalDate(); !day.isAfter(to.toLocalDate()); day = day.plusDays(1)) {
            for (LocalTime time : List.of(LocalTime.MIDNIGHT, properties.peakStart(), properties.peakEnd())) {
                LocalDateTime boundary = day.atTime(time);
                if (boundary.isAfter(from) && !boundary.isAfter(to)) {
                    boundaries.add(boundary);
                }
            }
        }
        boundaries.sort(null);
        return boundaries;
    }
}
