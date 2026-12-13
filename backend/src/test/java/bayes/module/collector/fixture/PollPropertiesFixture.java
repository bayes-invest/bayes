package bayes.module.collector.fixture;

import bayes.module.collector.config.CollectorPollProperties;

import java.time.Duration;
import java.time.LocalTime;

public final class PollPropertiesFixture {

    private PollPropertiesFixture() {
    }

    // REQ-COL-02~04, REQ-COL-20, REQ-COL-22
    public static CollectorPollProperties 명세_기준() {
        return new CollectorPollProperties(
                Duration.ofSeconds(60),
                Duration.ofMinutes(10),
                Duration.ofMinutes(30),
                LocalTime.of(7, 0),
                LocalTime.of(20, 0),
                Duration.ofMinutes(10),
                Duration.ofMinutes(5));
    }
}
