package bayes.domain.calendar;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class HolidayNames {

    private static final Map<String, String> DISPLAY_NAMES = Map.of("1월1일", "새해 첫날", "기독탄신일", "성탄절");
    private static final Set<String> THREE_DAY_HOLIDAYS = Set.of("설날", "추석");
    private static final Pattern SUBSTITUTE = Pattern.compile("대체공휴일\\((.+)\\)");
    private static final String SUBSTITUTE_SUFFIX = " 대체공휴일";
    private static final String AROUND_SUFFIX = " 연휴";
    private static final String NAME_DELIMITER = ", ";

    private HolidayNames() {
    }

    /** 특일 정보의 이름을 화면에 보일 이름으로 바꾼다. 하루에 하나씩, 날짜순. */
    public static List<Holiday> displayed(List<Holiday> holidays) {
        Set<Holiday> received = Set.copyOf(holidays);
        return holidays.stream()
                .sorted(Comparator.comparing(Holiday::date))
                .collect(Collectors.groupingBy(Holiday::date, TreeMap::new,
                        Collectors.mapping(holiday -> displayName(holiday, received),
                                Collectors.joining(NAME_DELIMITER))))
                .entrySet()
                .stream()
                .map(day -> new Holiday(day.getKey(), day.getValue()))
                .toList();
    }

    private static String displayName(Holiday holiday, Set<Holiday> received) {
        Matcher substitute = SUBSTITUTE.matcher(holiday.name());
        if (substitute.matches()) {
            return plainName(substitute.group(1)) + SUBSTITUTE_SUFFIX;
        }
        return isAroundThreeDayHoliday(holiday, received)
                ? holiday.name() + AROUND_SUFFIX
                : plainName(holiday.name());
    }

    private static String plainName(String name) {
        return DISPLAY_NAMES.getOrDefault(name, name);
    }

    private static boolean isAroundThreeDayHoliday(Holiday holiday, Set<Holiday> received) {
        return THREE_DAY_HOLIDAYS.contains(holiday.name())
                && (isMiddle(holiday, 1, received) || isMiddle(holiday, -1, received));
    }

    private static boolean isMiddle(Holiday holiday, int offset, Set<Holiday> received) {
        LocalDate middle = holiday.date().plusDays(offset);
        return received.contains(new Holiday(middle, holiday.name()))
                && received.contains(new Holiday(middle.plusDays(offset), holiday.name()));
    }
}
