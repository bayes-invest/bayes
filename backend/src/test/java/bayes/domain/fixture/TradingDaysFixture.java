package bayes.domain.fixture;

import bayes.domain.stats.TradingDays;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class TradingDaysFixture {

    private TradingDaysFixture() {
    }

    /** 양 끝을 포함한 평일에서 휴일을 뺀 날, 오름차순. */
    public static List<LocalDate> 평일(LocalDate from, LocalDate to, LocalDate... holidays) {
        Set<LocalDate> skip = Set.of(holidays);
        List<LocalDate> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            boolean weekend = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
            if (!weekend && !skip.contains(d)) {
                days.add(d);
            }
        }
        return days;
    }

    public static TradingDays 평일_달력(LocalDate from, LocalDate to, LocalDate... holidays) {
        return TradingDays.of(평일(from, to, holidays));
    }

    /** 2024-01-01 ~ 2025-12-31 평일. 사건 계산용으로 D0 앞뒤 거래일이 충분하다. */
    public static List<LocalDate> 이년치_평일() {
        return 평일(LocalDate.of(2024, 1, 1), LocalDate.of(2025, 12, 31));
    }
}
