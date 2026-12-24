package bayes.module.web.dto;

import bayes.domain.calendar.Closure;
import bayes.domain.calendar.ClosureCalendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** reasonText와 nextFilingDateText는 공시를 접수하지 않는 날에만 있다. */
public record ClosureView(
        LocalDate date,
        String reasonText,
        String nextFilingDateText,
        List<Upcoming> upcoming,
        List<Month> months) {

    private static final int UPCOMING_COUNT = 5;
    private static final DateTimeFormatter DATE_TEXT = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN);
    private static final DateTimeFormatter YEAR_TEXT = DateTimeFormatter.ofPattern("yyyy년");
    private static final DateTimeFormatter MONTH_TEXT = DateTimeFormatter.ofPattern("yyyy년 M월");
    private static final DateTimeFormatter DAY_TEXT = DateTimeFormatter.ofPattern("d일");

    /** yearText는 앞줄과 해가 달라지는 줄에만 있다. */
    public record Upcoming(LocalDate date, String dateText, String yearText, String name, boolean marketOnly) {
    }

    /** leadingBlanks는 일요일부터 1일 앞까지의 빈칸 수. */
    public record Month(
            YearMonth month,
            String monthText,
            int leadingBlanks,
            List<String> dayTexts,
            List<ClosedDay> closures) {
    }

    public record ClosedDay(LocalDate date, String dayText, String name, boolean marketOnly) {
    }

    public static ClosureView of(LocalDate date, ClosureCalendar calendar) {
        String reason = calendar.reasonFor(date).orElse(null);
        return new ClosureView(date, reason,
                reason == null ? null : calendar.nextFilingDate(date).map(DATE_TEXT::format).orElse(null),
                upcoming(date, calendar.upcoming(date, UPCOMING_COUNT)),
                calendar.browsableMonths(date).stream().map(month -> month(month, calendar.inMonth(month))).toList());
    }

    private static List<Upcoming> upcoming(LocalDate date, List<Closure> closures) {
        List<Upcoming> rows = new ArrayList<>();
        int year = date.getYear();
        for (Closure closure : closures) {
            boolean yearChanged = closure.date().getYear() != year;
            year = closure.date().getYear();
            rows.add(new Upcoming(closure.date(), DATE_TEXT.format(closure.date()),
                    yearChanged ? YEAR_TEXT.format(closure.date()) : null, closure.name(), closure.marketOnly()));
        }
        return rows;
    }

    private static Month month(YearMonth month, List<Closure> closures) {
        return new Month(month, MONTH_TEXT.format(month),
                month.atDay(1).getDayOfWeek().getValue() % DayOfWeek.values().length,
                IntStream.rangeClosed(1, month.lengthOfMonth()).mapToObj(String::valueOf).toList(),
                closures.stream()
                        .map(closure -> new ClosedDay(closure.date(), DAY_TEXT.format(closure.date()), closure.name(),
                                closure.marketOnly()))
                        .toList());
    }
}
