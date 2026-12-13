package bayes.app.batch.backfill;

import bayes.common.error.BayesException;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static bayes.common.error.ErrorCode.INVALID_INPUT;

/** 백필 기간의 날짜. 양 끝을 포함하고 최근 날짜부터 돌려준다 (PLAN-39 D4). */
public final class BackfillDates {

    private BackfillDates() {
    }

    public static List<LocalDate> between(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BayesException(INVALID_INPUT, "from=" + from + ", to=" + to);
        }
        return Stream.iterate(to, date -> !date.isBefore(from), date -> date.minusDays(1)).toList();
    }
}
