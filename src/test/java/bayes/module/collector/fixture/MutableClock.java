package bayes.module.collector.fixture;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

public final class MutableClock extends Clock {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private Instant now;

    private MutableClock(Instant now) {
        this.now = now;
    }

    public static MutableClock at(LocalDateTime seoulTime) {
        return new MutableClock(seoulTime.atZone(SEOUL).toInstant());
    }

    public void setTo(LocalDateTime seoulTime) {
        now = seoulTime.atZone(SEOUL).toInstant();
    }

    public void advance(Duration duration) {
        now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
        return SEOUL;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Instant instant() {
        return now;
    }
}
