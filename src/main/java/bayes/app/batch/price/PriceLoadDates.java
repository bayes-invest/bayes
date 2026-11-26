package bayes.app.batch.price;

import bayes.common.error.BayesException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static bayes.common.error.ErrorCode.INVALID_INPUT;

/** 가격 적재 날짜. 공휴일은 거르지 않는다. 비거래일은 코스피 지수 응답이 비어 적재 단계에서 건너뛴다 (PLAN-46 D5). */
public final class PriceLoadDates {

    private PriceLoadDates() {
    }

    /** date를 끝으로 한 최근 평일 weekdays개를 오름차순으로 돌려준다. date가 주말이면 그 앞 평일부터 센다. */
    public static List<LocalDate> window(LocalDate date, int weekdays) {
        if (weekdays < 1) {
            throw new BayesException(INVALID_INPUT, "weekdays=" + weekdays);
        }
        List<LocalDate> dates = new ArrayList<>(weekdays);
        for (LocalDate day = date; dates.size() < weekdays; day = day.minusDays(1)) {
            if (isWeekday(day)) {
                dates.add(day);
            }
        }
        Collections.reverse(dates);
        return List.copyOf(dates);
    }

    /** 양 끝을 포함한 기간의 평일, 오름차순. */
    public static List<LocalDate> weekdaysBetween(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BayesException(INVALID_INPUT, "from=" + from + ", to=" + to);
        }
        return Stream.iterate(from, day -> !day.isAfter(to), day -> day.plusDays(1))
                .filter(PriceLoadDates::isWeekday)
                .toList();
    }

    private static boolean isWeekday(LocalDate day) {
        DayOfWeek dayOfWeek = day.getDayOfWeek();
        return dayOfWeek != DayOfWeek.SATURDAY && dayOfWeek != DayOfWeek.SUNDAY;
    }
}
