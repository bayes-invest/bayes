package bayes.module.collector.service;

import bayes.common.error.BayesException;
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
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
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
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class CollectRoundService {

    private static final String ALERT_TITLE_PREFIX = "공시 수집: ";
    private static final String ROW_SKIPPED_TITLE = ALERT_TITLE_PREFIX + "저장할 수 없는 행을 건너뜀";
    private static final String STORAGE_FAILED_TITLE = ALERT_TITLE_PREFIX + "저장소 오류로 회차 중단";
    private static final String PREVIOUS_DAY_GIVEN_UP_TITLE = ALERT_TITLE_PREFIX + "전날 목록을 읽지 못해 포기";
    private static final Pattern RCEPT_NO_FORMAT = Pattern.compile("\\d{14}");
    private static final String INVALID_RCEPT_NO = "invalid";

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
        LocalDate today = LocalDate.ofInstant(startedAt, clock.getZone());
        RoundPlan plan = nextPlan(LocalDateTime.ofInstant(startedAt, clock.getZone()));
        Tally tally = new Tally();

        try {
            for (RoundTarget target : plan.targets()) {
                if (target.date().isBefore(today)) {
                    collectPreviousDay(target, today, tally);
                } else {
                    collectTarget(target, tally);
                }
            }
            return new CollectResult(tally.registered, tally.pagesRead, Optional.empty());
        } catch (ExternalSourceException e) {
            return new CollectResult(tally.registered, tally.pagesRead, Optional.of(reactTo(e)));
        } catch (DataAccessException e) {
            adminAlert.send(AlertLevel.ERROR, STORAGE_FAILED_TITLE, e.getClass().getSimpleName());
            throw e;
        }
    }

    private synchronized RoundPlan nextPlan(LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        RoundPlan plan = roundPlanner.plan(now, lastSweepAt, lastRoundDate);

        if (plan.targets().contains(new RoundTarget(today, true))) {
            lastSweepAt = now;
        }
        boolean readsPreviousDay = plan.targets().stream().anyMatch(target -> target.date().isBefore(today));
        if (!readsPreviousDay) {
            lastRoundDate = today;
        }
        return plan;
    }

    // 전날 읽기의 실패가 당일 읽기를 막지 않는다. 회차를 멈춰야 하는 반응(한도, 인증, 점검)만 밖으로 던진다
    private void collectPreviousDay(RoundTarget target, LocalDate today, Tally tally) {
        try {
            if (collectTarget(target, tally)) {
                markRoundDate(today);
            }
        } catch (ExternalSourceException e) {
            CollectFailureReaction reaction = failurePolicy.react(e);
            if (reaction.stopCollection() || !reaction.minNextInterval().isZero()) {
                throw e;
            }
            if (e.isRetryable()) {
                log.warn("previous day read deferred code={} detail={}", e.getErrorCode().getCode(), e.getMessage());
                return;
            }
            log.warn("previous day read given up code={} detail={}", e.getErrorCode().getCode(), e.getMessage());
            adminAlert.send(AlertLevel.ERROR, PREVIOUS_DAY_GIVEN_UP_TITLE,
                    "date=" + target.date() + ", " + e.getMessage());
            markRoundDate(today);
        }
    }

    private synchronized void markRoundDate(LocalDate today) {
        lastRoundDate = today;
    }

    // 대상마다 자기 시간 상한을 따로 쓴다 (일반 45초, 전체 읽기 120초)
    private boolean collectTarget(RoundTarget target, Tally tally) {
        PageScan scan = target.fullSweep() ? PageScan.fullSweep() : new PageScan();
        Duration timeLimit = target.fullSweep() ? properties.sweepTimeLimit() : properties.roundTimeLimit();
        Instant startedAt = clock.instant();
        boolean hasNext = true;

        for (int pageNo = 1; hasNext && isWithin(timeLimit, startedAt); pageNo++) {
            DisclosurePage page = source.fetchPage(target.date(), pageNo);
            tally.pagesRead++;
            hasNext = registerPage(target.date(), page, scan, tally);
        }
        return !hasNext;
    }

    private boolean isWithin(Duration timeLimit, Instant startedAt) {
        return Duration.between(startedAt, clock.instant()).compareTo(timeLimit) < 0;
    }

    private boolean registerPage(LocalDate date, DisclosurePage page, PageScan scan, Tally tally) {
        List<String> rceptNos = page.rows().stream().map(RawDisclosure::rceptNo).toList();
        Set<String> unseen = seenFilter.unseen(date, rceptNos);
        PageStep step = scan.next(page, unseen);

        for (RawDisclosure row : step.toRegister()) {
            if (registerOrSkip(row)) {
                tally.registered++;
            }
        }
        seenFilter.markSeen(date, unseen);
        return step.hasNext();
    }

    // 입력이 잘못됐거나 제약을 어긴 행은 다시 시도해도 실패하므로 건너뛰고 본 것으로 둔다. 일시 장애는 회차 밖으로 던진다
    private boolean registerOrSkip(RawDisclosure row) {
        Disclosure disclosure;
        try {
            disclosure = Disclosure.collect(row, clock);
        } catch (BayesException e) {
            return skip(row, e);
        }
        try {
            return insertAndPublish(disclosure);
        } catch (DataIntegrityViolationException e) {
            return skip(row, e);
        }
    }

    private boolean skip(RawDisclosure row, RuntimeException e) {
        String rceptNo = loggable(row.rceptNo());
        log.warn("collect skipped row rceptNo={} cause={}", rceptNo, e.getClass().getSimpleName());
        adminAlert.send(AlertLevel.ERROR, ROW_SKIPPED_TITLE, "rceptNo=" + rceptNo);
        return false;
    }

    // 외부 값이라 개행이나 긴 문자열이 로그와 알림에 그대로 들어가지 않게 형식이 맞을 때만 남긴다
    private static String loggable(String rceptNo) {
        return rceptNo != null && RCEPT_NO_FORMAT.matcher(rceptNo).matches() ? rceptNo : INVALID_RCEPT_NO;
    }

    private boolean insertAndPublish(Disclosure disclosure) {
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
