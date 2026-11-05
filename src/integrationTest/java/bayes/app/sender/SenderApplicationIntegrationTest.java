package bayes.app.sender;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.TestConstructor.AutowireMode;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestConstructor(autowireMode = AutowireMode.ALL)
@Tag("REQ-BASE-09")
@Tag("REQ-ARCH-21")
class SenderApplicationIntegrationTest {

    private final ApplicationContext context;

    SenderApplicationIntegrationTest(ApplicationContext context) {
        this.context = context;
    }

    @Test
    void SenderApplication으로_기동하면_Clock_빈은_하나이고_Asia_Seoul이다() {
        // when
        Map<String, Clock> clocks = context.getBeansOfType(Clock.class);

        // then
        assertThat(clocks).hasSize(1);
        assertThat(clocks.values().iterator().next().getZone()).isEqualTo(ZoneId.of("Asia/Seoul"));
    }

    @Test
    void 기동한_애플리케이션은_SenderApplication이다() {
        // when & then
        assertThat(context.getBeansWithAnnotation(SpringBootApplication.class))
                .containsOnlyKeys("senderApplication");
    }
}
