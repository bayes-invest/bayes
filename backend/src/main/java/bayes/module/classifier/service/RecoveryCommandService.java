package bayes.module.classifier.service;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.port.DisclosureRecoveryRepository;
import bayes.domain.event.DisclosureCollectedEvent;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import bayes.module.classifier.config.RecoveryProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecoveryCommandService {

    private static final String ALERT_TITLE = "공시 분류 실패";

    private final DisclosureRecoveryRepository disclosures;
    private final AdminAlert adminAlert;

    private final TransactionTemplate transaction;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final RecoveryProperties properties;

    public void recoverCollected() {
        Instant updatedBefore = clock.instant().minus(properties.stuckAfter());
        List<Disclosure> stuck = disclosures.findStuck(ProcessingStage.COLLECTED, updatedBefore,
                properties.batchSize());

        List<String> failed = new ArrayList<>();
        try {
            for (Disclosure disclosure : stuck) {
                if (Boolean.TRUE.equals(transaction.execute(status -> recover(disclosure)))) {
                    failed.add(disclosure.getRceptNo());
                }
            }
        } finally {
            // FAILED는 다음 회차에 다시 잡히지 않는다. 도중에 멈춰도 이미 저장한 건은 알린다
            alertFailed(failed);
        }
    }

    /** FAILED로 저장했으면 true를 돌려준다. */
    private boolean recover(Disclosure disclosure) {
        boolean retry = disclosure.retryOrFail(clock);
        if (!disclosures.updateStage(disclosure)) {
            log.warn("recovery skipped version conflict rceptNo={}", disclosure.getRceptNo());
            return false;
        }
        if (!retry) {
            log.warn("recovery gave up rceptNo={} retryCount={}", disclosure.getRceptNo(),
                    disclosure.getRetryCount());
            return true;
        }
        events.publishEvent(new DisclosureCollectedEvent(disclosure.getRceptNo()));
        log.info("recovery republished rceptNo={} retryCount={}", disclosure.getRceptNo(),
                disclosure.getRetryCount());
        return false;
    }

    private void alertFailed(List<String> failed) {
        if (!failed.isEmpty()) {
            adminAlert.send(AlertLevel.ERROR, ALERT_TITLE, "건수=" + failed.size() + ", 첫 접수번호=" + failed.getFirst());
        }
    }
}
