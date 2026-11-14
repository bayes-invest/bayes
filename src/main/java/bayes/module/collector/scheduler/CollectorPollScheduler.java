package bayes.module.collector.scheduler;

import bayes.module.collector.config.CollectorRoundProperties;
import bayes.module.collector.service.CollectRoundService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockingTaskExecutor;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

@Component
@RequiredArgsConstructor
public class CollectorPollScheduler implements SchedulingConfigurer {

    private static final String LOCK_NAME = "collector-poll";
    private static final Duration LOCK_MARGIN = Duration.ofMinutes(3);

    private final CollectRoundService collectRoundService;

    private final PollTrigger pollTrigger;
    private final LockingTaskExecutor lockingTaskExecutor;

    private final Clock clock;
    private final CollectorRoundProperties properties;

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        taskRegistrar.addTriggerTask(this::pollOnce, pollTrigger);
    }

    public void pollOnce() {
        lockingTaskExecutor.executeWithLock((Runnable) this::runRound, lockConfiguration());
    }

    private void runRound() {
        collectRoundService.collectRound().failure().ifPresent(pollTrigger::apply);
    }

    private LockConfiguration lockConfiguration() {
        Duration longestRound = properties.sweepTimeLimit().compareTo(properties.roundTimeLimit()) > 0
                ? properties.sweepTimeLimit()
                : properties.roundTimeLimit();
        return new LockConfiguration(clock.instant(), LOCK_NAME, longestRound.plus(LOCK_MARGIN), Duration.ZERO);
    }
}
