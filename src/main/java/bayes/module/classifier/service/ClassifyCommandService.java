package bayes.module.classifier.service;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureClassifier;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.port.DisclosureClassificationRepository;
import bayes.domain.disclosure.port.DisclosureTypeRepository;
import bayes.domain.event.DisclosureClassifiedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClassifyCommandService {

    private final DisclosureClassificationRepository disclosures;
    private final DisclosureTypeRepository types;

    private final Clock clock;
    private final ApplicationEventPublisher events;

    @Transactional
    public void classify(String rceptNo) {
        Optional<Disclosure> found = disclosures.findByRceptNo(rceptNo);
        if (found.isEmpty()) {
            log.warn("classify skipped missing rceptNo={}", rceptNo);
            return;
        }
        Disclosure disclosure = found.get();
        if (!disclosure.getProcessingStage().canTransitionTo(ProcessingStage.CLASSIFIED)) {
            log.debug("classify skipped rceptNo={} stage={}", rceptNo, disclosure.getProcessingStage());
            return;
        }

        DisclosureTypeCode type = DisclosureClassifier.of(types.findAll()).classify(disclosure.getReportNm());
        disclosure.classify(type, originalOf(disclosure, type), clock);

        if (!disclosures.updateClassified(disclosure)) {
            log.warn("classify skipped version conflict rceptNo={}", rceptNo);
            return;
        }
        events.publishEvent(DisclosureClassifiedEvent.from(disclosure));
        log.info("classified rceptNo={} type={}", rceptNo, type);
    }

    private String originalOf(Disclosure disclosure, DisclosureTypeCode type) {
        if (!disclosure.isCorrection() || type == DisclosureTypeCode.OTHER) {
            return null;
        }
        return disclosures.findOriginalRceptNo(disclosure.getCorpCode(), type, disclosure.getRceptNo()).orElse(null);
    }
}
