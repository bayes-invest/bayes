package bayes;

import bayes.module.collector.dto.CollectFailureReaction;
import bayes.module.collector.scheduler.PollIntervalPolicy;
import bayes.module.collector.scheduler.PollTrigger;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;

// app-server 컨텍스트가 뜨자마자 실제 DART를 부르지 않게, 처음부터 멈춘 트리거로 바꾼다
@TestConfiguration(proxyBeanMethods = false)
public class StoppedPollingConfig {

    @Bean
    @Primary
    PollTrigger stoppedPollTrigger(PollIntervalPolicy policy, Clock clock) {
        PollTrigger trigger = new PollTrigger(policy, clock);
        trigger.apply(new CollectFailureReaction(false, true, Duration.ZERO));
        return trigger;
    }
}
