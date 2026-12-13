package bayes.app.server.config;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-BASE-09")
class ClockConfigTest {

    private final ClockConfig clockConfig = new ClockConfig();

    @Test
    void 기준_시간대는_Asia_Seoul이다() {
        // when
        Clock clock = clockConfig.clock();

        // then
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Seoul"));
    }

    @Test
    void UTC나_고정_오프셋이_아니라_지역_시간대다() {
        // when
        Clock clock = clockConfig.clock();

        // then
        assertThat(clock.getZone()).isNotEqualTo(ZoneOffset.UTC).isNotInstanceOf(ZoneOffset.class);
    }
}
