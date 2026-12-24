package bayes.domain.stats;

import java.time.Instant;
import java.time.LocalDate;

/** D0를 정할 공시. firstSeenAt이 null이면 백필 공시, d0가 null이면 아직 정하지 않았다. */
public record EventDayRow(String rceptNo, Instant firstSeenAt, LocalDate rceptDt, LocalDate d0) {
}
