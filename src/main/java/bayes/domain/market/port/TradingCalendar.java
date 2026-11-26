package bayes.domain.market.port;

import java.time.LocalDate;
import java.util.List;

/** 거래일은 코스피 지수 일봉이 있는 날이다. 과거 날짜에만 쓴다 (REQ-DATA-07). */
public interface TradingCalendar {

    /** 양 끝을 포함한 기간의 거래일, 오름차순. */
    List<LocalDate> tradingDaysBetween(LocalDate from, LocalDate to);
}
