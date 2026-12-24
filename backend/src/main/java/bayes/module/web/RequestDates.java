package bayes.module.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;

final class RequestDates {

    private static final int MAX_YEAR = 9999;

    private RequestDates() {
    }

    /** 날짜가 없으면 오늘. 저장소가 다루지 못하는 해는 400이다. */
    static LocalDate orToday(LocalDate date, Clock clock) {
        LocalDate target = date == null ? LocalDate.now(clock) : date;
        if (target.getYear() < 1 || target.getYear() > MAX_YEAR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return target;
    }
}
