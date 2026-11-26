package bayes.domain.stats;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 오름차순 거래일 목록. 목록 밖 날짜는 아직 모르는 날이다. */
public final class TradingDays {

    private final List<LocalDate> days;
    private final Map<LocalDate, Integer> dateToIndex;

    private TradingDays(List<LocalDate> days) {
        this.days = List.copyOf(days);
        this.dateToIndex = new HashMap<>();
        for (int i = 0; i < this.days.size(); i++) {
            dateToIndex.put(this.days.get(i), i);
        }
    }

    public static TradingDays of(List<LocalDate> ascendingDays) {
        return new TradingDays(ascendingDays);
    }

    public List<LocalDate> days() {
        return days;
    }

    public boolean contains(LocalDate date) {
        return dateToIndex.containsKey(date);
    }

    /** date에서 offset 거래일 떨어진 날. date는 거래일이어야 하고, 목록 밖이면 empty. */
    public Optional<LocalDate> shift(LocalDate date, int offset) {
        Integer index = dateToIndex.get(date);
        if (index == null) {
            return Optional.empty();
        }
        int target = index + offset;
        return target < 0 || target >= days.size() ? Optional.empty() : Optional.of(days.get(target));
    }

    /** date보다 뒤인 첫 거래일. */
    public Optional<LocalDate> nextAfter(LocalDate date) {
        int position = insertionPoint(date);
        int next = position >= 0 ? position + 1 : -position - 1;
        return next < days.size() ? Optional.of(days.get(next)) : Optional.empty();
    }

    /** date보다 앞인 마지막 거래일. */
    public Optional<LocalDate> previousBefore(LocalDate date) {
        int position = insertionPoint(date);
        int previous = position >= 0 ? position - 1 : -position - 2;
        return previous >= 0 ? Optional.of(days.get(previous)) : Optional.empty();
    }

    private int insertionPoint(LocalDate date) {
        return Collections.binarySearch(days, date);
    }
}
