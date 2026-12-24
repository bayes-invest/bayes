package bayes.domain.stats;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

public final class EventDay {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalTime MARKET_CLOSE = LocalTime.of(15, 30);

    private EventDay() {
    }

    /** 수집 시각이 없으면 백필 공시다. 달력이 아직 D0까지 없으면 empty. */
    public static Optional<LocalDate> resolve(Instant firstSeenAt, LocalDate rceptDt, TradingDays days) {
        // 명세 §10.2 (REQ-STAT-03): 백필 공시는 rcept_dt가 거래일이면 그날, 아니면 다음 거래일
        if (firstSeenAt == null) {
            return days.contains(rceptDt) ? Optional.of(rceptDt) : days.nextAfter(rceptDt);
        }

        // 명세 §10.2 (REQ-STAT-02): 거래일 15:30 전 수집은 그날, 그 밖은 다음 거래일
        ZonedDateTime seen = firstSeenAt.atZone(KST);
        LocalDate seenDate = seen.toLocalDate();
        if (days.contains(seenDate) && seen.toLocalTime().isBefore(MARKET_CLOSE)) {
            return Optional.of(seenDate);
        }
        return days.nextAfter(seenDate);
    }
}
