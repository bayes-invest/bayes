package bayes.domain.calendar.port;

import bayes.domain.calendar.Holiday;

import java.util.List;

public interface HolidaySource {

    /** 그해의 공휴일. 비어 있으면 받지 못한 것으로 보고 ExternalSourceException을 던진다. */
    List<Holiday> fetch(int year);
}
