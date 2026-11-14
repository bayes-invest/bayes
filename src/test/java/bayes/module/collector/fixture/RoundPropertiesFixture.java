package bayes.module.collector.fixture;

import bayes.module.collector.config.CollectorRoundProperties;

import java.time.Duration;

public final class RoundPropertiesFixture {

    private RoundPropertiesFixture() {
    }

    // REQ-COL-18, REQ-COL-32
    public static CollectorRoundProperties 명세_기준() {
        return new CollectorRoundProperties(Duration.ofSeconds(45), Duration.ofMinutes(10), Duration.ofSeconds(120));
    }
}
