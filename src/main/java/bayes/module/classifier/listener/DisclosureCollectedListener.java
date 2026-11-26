package bayes.module.classifier.listener;

import bayes.domain.event.DisclosureCollectedEvent;
import bayes.module.classifier.service.ClassifyCommandService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class DisclosureCollectedListener {

    private final ClassifyCommandService classifyCommandService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(DisclosureCollectedEvent event) {
        classifyCommandService.classify(event.rceptNo());
    }
}
