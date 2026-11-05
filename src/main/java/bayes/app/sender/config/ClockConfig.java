package bayes.app.sender.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClockConfig {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul"); // REQ-BASE-09

    @Bean
    public Clock clock() {
        return Clock.system(SEOUL);
    }
}
