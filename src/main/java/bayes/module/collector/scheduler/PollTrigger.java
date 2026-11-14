package bayes.module.collector.scheduler;

import bayes.module.collector.dto.CollectFailureReaction;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.TriggerContext;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

@Component
@RequiredArgsConstructor
public class PollTrigger implements Trigger {

    private final PollIntervalPolicy policy;
    private final Clock clock;
    private final AtomicReference<Duration> pendingMinInterval = new AtomicReference<>(Duration.ZERO);
    private volatile boolean stopped;

    @Override
    public Instant nextExecution(TriggerContext triggerContext) {
        if (stopped) {
            return null;
        }
        Instant lastCompletion = triggerContext.lastCompletion();
        if (lastCompletion == null) {
            return clock.instant();
        }
        LocalDateTime completedAt = LocalDateTime.ofInstant(lastCompletion, clock.getZone());
        LocalDateTime next = policy.nextAfter(completedAt);
        LocalDateTime floor = completedAt.plus(pendingMinInterval.getAndSet(Duration.ZERO));
        LocalDateTime chosen = next.isBefore(floor) ? floor : next;
        return chosen.atZone(clock.getZone()).toInstant();
    }

    public void apply(CollectFailureReaction reaction) {
        if (reaction.stopCollection()) {
            stopped = true;
            return;
        }
        pendingMinInterval.set(reaction.minNextInterval());
    }
}
