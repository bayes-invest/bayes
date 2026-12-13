package bayes.app.batch.stats;

import java.time.LocalDate;

final class StatsCalendar {

    /** 달력을 읽기 시작하는 날. 적재한 가장 이른 거래일보다 앞이면 된다. */
    static final LocalDate START = LocalDate.of(2000, 1, 1);

    private StatsCalendar() {
    }
}
