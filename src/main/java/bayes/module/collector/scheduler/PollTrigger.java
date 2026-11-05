package bayes.module.collector.scheduler;

import bayes.module.collector.dto.CollectFailureReaction;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.TriggerContext;

import java.time.Clock;
import java.time.Instant;

@RequiredArgsConstructor
public class PollTrigger implements Trigger {

    private final PollIntervalPolicy policy;

    private final Clock clock;

    @Override
    public Instant nextExecution(TriggerContext triggerContext) {
        throw new UnsupportedOperationException();
    }

    public void apply(CollectFailureReaction reaction) {
        throw new UnsupportedOperationException();
    }
}
