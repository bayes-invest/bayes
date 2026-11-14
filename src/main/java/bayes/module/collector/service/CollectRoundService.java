package bayes.module.collector.service;

import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.disclosure.port.DisclosureSource;
import bayes.domain.disclosure.port.SeenFilter;
import bayes.domain.notify.port.AdminAlert;
import bayes.module.collector.config.CollectorRoundProperties;
import bayes.module.collector.dto.CollectResult;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;

@RequiredArgsConstructor
public class CollectRoundService {

    private final DisclosureSource source;
    private final DisclosureRepository repository;
    private final SeenFilter seenFilter;
    private final AdminAlert adminAlert;

    private final RoundPlanner roundPlanner;
    private final CollectFailurePolicy failurePolicy;

    private final TransactionOperations tx;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final CollectorRoundProperties properties;

    public CollectResult collectRound() {
        throw new UnsupportedOperationException();
    }
}
