package bayes.module.collector.service;

import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.disclosure.port.DisclosureSource;
import bayes.domain.disclosure.port.SeenFilter;
import bayes.domain.event.DisclosureCollectedEvent;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import bayes.module.collector.config.CollectorRoundProperties;
import bayes.module.collector.dto.CollectFailureReaction;
import bayes.module.collector.dto.CollectResult;
import bayes.module.collector.dto.PageStep;
import bayes.module.collector.dto.RoundPlan;
import bayes.module.collector.dto.RoundTarget;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CollectRoundService {

    private static final String ALERT_TITLE_PREFIX = "공시 수집: ";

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

    private LocalDateTime lastSweepAt;
    private LocalDate lastRoundDate;

    public CollectResult collectRound() {
        Instant startedAt = clock.instant();
        RoundPlan plan = nextPlan(LocalDateTime.ofInstant(startedAt, clock.getZone()));
        Duration timeLimit = timeLimitOf(plan);
        Tally tally = new Tally();

        try {
            for (RoundTarget target : plan.targets()) {
                collectTarget(target, startedAt, timeLimit, tally);
            }
            return new CollectResult(tally.registered, tally.pagesRead, Optional.empty());
        } catch (ExternalSourceException e) {
            return new CollectResult(tally.registered, tally.pagesRead, Optional.of(reactTo(e)));
        }
    }

    private synchronized RoundPlan nextPlan(LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        RoundPlan plan = roundPlanner.plan(now, lastSweepAt, lastRoundDate);

        if (plan.targets().contains(new RoundTarget(today, true))) {
            lastSweepAt = now;
        }
        lastRoundDate = today;
        return plan;
    }

    private Duration timeLimitOf(RoundPlan plan) {
        boolean sweeping = plan.targets().stream().anyMatch(RoundTarget::fullSweep);
        return sweeping ? properties.sweepTimeLimit() : properties.roundTimeLimit();
    }

    private void collectTarget(RoundTarget target, Instant startedAt, Duration timeLimit, Tally tally) {
        PageScan scan = target.fullSweep() ? PageScan.fullSweep() : new PageScan();
        boolean hasNext = true;

        for (int pageNo = 1; hasNext && isWithin(timeLimit, startedAt); pageNo++) {
            DisclosurePage page = source.fetchPage(target.date(), pageNo);
            tally.pagesRead++;
            hasNext = registerPage(target.date(), page, scan, tally);
        }
    }

    private boolean isWithin(Duration timeLimit, Instant startedAt) {
        return Duration.between(startedAt, clock.instant()).compareTo(timeLimit) < 0;
    }

    private boolean registerPage(LocalDate date, DisclosurePage page, PageScan scan, Tally tally) {
        List<String> rceptNos = page.rows().stream().map(RawDisclosure::rceptNo).toList();
        Set<String> unseen = seenFilter.unseen(date, rceptNos);
        PageStep step = scan.next(page, unseen);

        for (RawDisclosure row : step.toRegister()) {
            if (register(row)) {
                tally.registered++;
            }
        }
        seenFilter.markSeen(date, unseen);
        return step.hasNext();
    }

    private boolean register(RawDisclosure row) {
        Disclosure disclosure = Disclosure.collect(row, clock);

        return Boolean.TRUE.equals(tx.execute(status -> {
            boolean inserted = repository.insertIfAbsent(disclosure);
            if (inserted) {
                events.publishEvent(new DisclosureCollectedEvent(disclosure.getRceptNo()));
            }
            return inserted;
        }));
    }

    private CollectFailureReaction reactTo(ExternalSourceException e) {
        CollectFailureReaction reaction = failurePolicy.react(e);
        log.warn("collect round aborted code={} detail={}", e.getErrorCode().getCode(), e.getMessage());

        if (reaction.alert()) {
            adminAlert.send(AlertLevel.ERROR, ALERT_TITLE_PREFIX + e.getErrorCode().getMessage(), e.getMessage());
        }
        return reaction;
    }

    private static final class Tally {

        private int registered;
        private int pagesRead;
    }
}
