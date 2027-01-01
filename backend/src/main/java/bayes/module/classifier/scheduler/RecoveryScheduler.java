package bayes.module.classifier.scheduler;

import bayes.module.classifier.config.RecoveryProperties;
import bayes.module.classifier.service.RecoveryCommandService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockingTaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RecoveryScheduler {

    private static final String LOCK_NAME = "classifier-recovery";

    private final RecoveryCommandService recoveryCommandService;

    private final LockingTaskExecutor lockingTaskExecutor;

    private final Clock clock;
    private final RecoveryProperties properties;

    @Scheduled(fixedDelayString = "${classifier.recovery.interval}", initialDelayString = "${classifier.recovery.interval}")
    public void recover() {
        LockConfiguration lock = new LockConfiguration(clock.instant(), LOCK_NAME, properties.interval(),
                Duration.ZERO);
        lockingTaskExecutor.executeWithLock((Runnable) recoveryCommandService::recoverCollected, lock);
    }
}
