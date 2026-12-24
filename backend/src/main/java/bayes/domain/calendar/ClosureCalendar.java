package bayes.domain.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ClosureCalendar {

    private static final String YEAR_END_NAME = "연말 휴장";

    private final TreeMap<LocalDate, String> holidays;
    private final Set<Integer> years;
    private final List<Closure> closures;

    private ClosureCalendar(TreeMap<LocalDate, String> holidays) {
        this.holidays = holidays;
        this.years = holidays.keySet().stream().map(LocalDate::getYear).collect(Collectors.toCollection(TreeSet::new));
        this.closures = closures();
    }

    private List<Closure> closures() {
        TreeMap<LocalDate, Closure> byDate = new TreeMap<>();
        holidays.forEach((date, name) -> {
            if (!isWeekend(date)) {
                byDate.put(date, new Closure(date, name, false));
            }
        });
        for (int year : years) {
            LocalDate yearEnd = lastFilingDate(year);
            byDate.put(yearEnd, new Closure(yearEnd, YEAR_END_NAME, true));
        }
        return List.copyOf(byDate.values());
    }

    private LocalDate lastFilingDate(int year) {
        LocalDate date = LocalDate.of(year, 12, 31);
        while (reasonFor(date).isPresent()) {
            date = date.minusDays(1);
        }
        return date;
    }

    /** 특일 정보에서 받은 이름 그대로 넘긴다. */
    public static ClosureCalendar of(List<Holiday> holidays) {
        TreeMap<LocalDate, String> names = new TreeMap<>();
        HolidayNames.displayed(holidays).forEach(holiday -> names.put(holiday.date(), holiday.name()));
        return new ClosureCalendar(names);
    }

    /** 그해의 휴일 자료가 있는지. */
    public boolean covers(int year) {
        return years.contains(year);
    }

    /** 공시를 접수하지 않는 이유. 접수하는 날이면 빈 값. */
    public Optional<String> reasonFor(LocalDate date) {
        String holiday = holidays.get(date);
        if (holiday != null) {
            return Optional.of(holiday);
        }
        return isWeekend(date)
                ? Optional.of(date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.KOREAN))
                : Optional.empty();
    }

    private static boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    /** 휴일 자료가 없는 해로 넘어가면 빈 값. */
    public Optional<LocalDate> nextFilingDate(LocalDate date) {
        LocalDate next = date.plusDays(1);
        while (covers(next.getYear()) && reasonFor(next).isPresent()) {
            next = next.plusDays(1);
        }
        return covers(next.getYear()) ? Optional.of(next) : Optional.empty();
    }

    /** date 다음 날부터의 평일 휴장일, 날짜순. */
    public List<Closure> upcoming(LocalDate date, int count) {
        return closures.stream().filter(closure -> closure.date().isAfter(date)).limit(count).toList();
    }

    /** 달력에서 넘겨 볼 수 있는 달: 올해 1월부터 휴일 자료가 있는 다음 해 12월까지. */
    public List<YearMonth> browsableMonths(LocalDate today) {
        int lastYear = covers(today.getYear() + 1) ? today.getYear() + 1 : today.getYear();
        YearMonth first = YearMonth.of(today.getYear(), 1);
        return Stream.iterate(first, month -> month.getYear() <= lastYear, month -> month.plusMonths(1)).toList();
    }

    /** 그 달의 평일 휴장일, 날짜순. */
    public List<Closure> inMonth(YearMonth month) {
        return closures.stream().filter(closure -> YearMonth.from(closure.date()).equals(month)).toList();
    }
}
