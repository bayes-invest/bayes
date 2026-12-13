package bayes.app.sender;

import bayes.BayesIntegrationTest;
import bayes.module.collector.scheduler.CollectorPollScheduler;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.config.TaskManagementConfigUtils;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@BayesIntegrationTest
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

    @Test
    @Tag("REQ-BASE-07")
    void SenderApplication에는_스케줄링도_수집_스케줄러도_없다() {
        // when & then
        assertThat(context.containsBean(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME)).isFalse();
        assertThat(context.getBeansOfType(CollectorPollScheduler.class)).isEmpty();
    }
}
