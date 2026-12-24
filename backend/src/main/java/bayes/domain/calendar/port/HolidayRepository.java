package bayes.domain.calendar.port;

import bayes.domain.calendar.Holiday;

import java.time.LocalDate;
import java.util.List;

public interface HolidayRepository {

    /** 그해의 휴일을 받은 것으로 통째로 바꾼다. 취소되거나 옮겨진 휴일이 남지 않는다. */
    void replaceYear(int year, List<Holiday> holidays);

    /** 양 끝을 포함한 기간의 휴일. 날짜순이고 같은 날은 받은 순서다. */
    List<Holiday> findBetween(LocalDate from, LocalDate to);
}
