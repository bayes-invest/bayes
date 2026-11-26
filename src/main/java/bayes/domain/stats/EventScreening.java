package bayes.domain.stats;

import java.time.LocalDate;
import java.util.List;

public final class EventScreening {

    private static final int CONTAMINATION_FROM = -5;
    private static final int CONTAMINATION_TO = 20;

    private EventScreening() {
    }

    /** sameStock에는 event 자신이 들어 있어도 된다. */
    public static boolean contaminated(EventCandidate event, List<EventCandidate> sameStock, TradingDays days) {
        // 명세 §10.3 (REQ-STAT-11): D-5 ~ D+20(양 끝 포함)에 자신 외의 중요 공시. 정정과 같은 사건의 중복은 뺀다 (PLAN-50 D2, D3)
        LocalDate from = days.shift(event.d0(), CONTAMINATION_FROM).orElse(LocalDate.MIN);
        LocalDate to = days.shift(event.d0(), CONTAMINATION_TO).orElse(LocalDate.MAX);
        return sameStock.stream()
                .filter(other -> !other.rceptNo().equals(event.rceptNo()))
                .filter(other -> other.important() && !other.correction())
                .filter(other -> !sameEvent(event, other))
                .anyMatch(other -> !other.d0().isBefore(from) && !other.d0().isAfter(to));
    }

    /** 같은 유형, 같은 D0에 접수번호가 더 앞선 정정 아닌 공시가 있으면 중복이다. */
    public static boolean duplicate(EventCandidate event, List<EventCandidate> sameStock) {
        return sameStock.stream()
                .filter(other -> !other.correction())
                .filter(other -> sameEvent(event, other))
                .anyMatch(other -> other.rceptNo().compareTo(event.rceptNo()) < 0);
    }

    private static boolean sameEvent(EventCandidate event, EventCandidate other) {
        return other.type() == event.type() && other.d0().equals(event.d0());
    }
}
