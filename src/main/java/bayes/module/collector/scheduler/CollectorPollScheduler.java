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
import java.time.Instant;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class CollectorPollScheduler implements SchedulingConfigurer {

    private static final String LOCK_NAME = "collector-poll";
    private static final Duration LOCK_MARGIN = Duration.ofMinutes(3);
    private static final Duration LOCK_SKEW = Duration.ofSeconds(5);
    private static final int MAX_TARGETS_PER_ROUND = 2;

    private final CollectRoundService collectRoundService;

    private final PollTrigger pollTrigger;
    private final PollIntervalPolicy pollIntervalPolicy;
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

    // 다른 인스턴스가 같은 주기에 한 번 더 돌지 않게, 다음 회차까지의 최소 간격 동안 잠금을 남긴다 (REQ-COL-17)
    LockConfiguration lockConfiguration() {
        Instant now = clock.instant();
        LocalDateTime startedAt = LocalDateTime.ofInstant(now, clock.getZone());
        Duration untilNextRound = Duration.between(startedAt, pollIntervalPolicy.nextAfter(startedAt));
        Duration atLeast = max(untilNextRound.minus(LOCK_SKEW), Duration.ZERO);

        // 회차는 전날 읽기와 당일 읽기 두 대상까지 갖고, 대상마다 자기 상한을 따로 쓴다
        Duration longestTarget = max(properties.roundTimeLimit(), properties.sweepTimeLimit());
        Duration roundBudget = longestTarget.multipliedBy(MAX_TARGETS_PER_ROUND);
        Duration atMost = max(roundBudget.plus(LOCK_MARGIN), atLeast);
        return new LockConfiguration(now, LOCK_NAME, atMost, atLeast);
    }

    private static Duration max(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}
