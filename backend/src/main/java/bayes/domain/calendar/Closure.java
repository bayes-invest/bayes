package bayes.domain.calendar;

import java.time.LocalDate;

/** marketOnly면 주식시장만 쉬고 공시는 접수한다. */
public record Closure(LocalDate date, String name, boolean marketOnly) {
}
