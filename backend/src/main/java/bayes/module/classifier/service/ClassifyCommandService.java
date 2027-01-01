package bayes.module.classifier.service;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureClassifier;
import bayes.domain.disclosure.DisclosureDetail;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.port.DisclosureClassificationRepository;
import bayes.domain.disclosure.port.DisclosureDocumentSource;
import bayes.domain.disclosure.port.DisclosureTypeRepository;
import bayes.domain.disclosure.port.MarketCapBasisQuery;
import bayes.domain.event.DisclosureClassifiedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClassifyCommandService {

    private final DisclosureClassificationRepository disclosures;
    private final DisclosureTypeRepository types;
    private final DisclosureDocumentSource documents;
    private final MarketCapBasisQuery marketCapBases;

    private final DisclosureDetailParsers parsers;

    private final TransactionTemplate transaction;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    /** 원문을 받지 못하면 ExternalSourceException을 그대로 올린다. 공시는 COLLECTED에 남고 복구 경로가 다시 부른다. */
    public void classify(String rceptNo) {
        Optional<Disclosure> target = transaction.execute(status -> assignType(rceptNo));
        if (target.isEmpty()) {
            return;
        }
        Disclosure disclosure = target.get();
        DisclosureTypeCode type = disclosure.getTypeCode();
        DisclosureDetail detail = parsers.supports(type) ? readDetail(disclosure) : null;

        transaction.executeWithoutResult(status -> complete(rceptNo, type, detail));
    }

    private Optional<Disclosure> assignType(String rceptNo) {
        Optional<Disclosure> found = findClassifiable(rceptNo);
        if (found.isEmpty()) {
            return found;
        }
        Disclosure disclosure = found.get();
        DisclosureTypeCode saved = disclosure.getTypeCode();
        DisclosureTypeCode type = DisclosureClassifier.of(types.findAll()).classify(disclosure.getReportNm());
        disclosure.assignType(type);

        if (type != saved && !disclosures.updateType(disclosure)) {
            log.warn("classify skipped version conflict rceptNo={}", rceptNo);
            return Optional.empty();
        }
        return found;
    }

    private Optional<Disclosure> findClassifiable(String rceptNo) {
        Optional<Disclosure> found = disclosures.findByRceptNo(rceptNo);
        if (found.isEmpty()) {
            log.warn("classify skipped missing rceptNo={}", rceptNo);
            return found;
        }
        ProcessingStage stage = found.get().getProcessingStage();
        if (!stage.canTransitionTo(ProcessingStage.CLASSIFIED)) {
            log.debug("classify skipped rceptNo={} stage={}", rceptNo, stage);
            return Optional.empty();
        }
        return found;
    }

    private DisclosureDetail readDetail(Disclosure disclosure) {
        String document = documents.fetch(disclosure.getRceptNo());
        ParseResult result = parsers.parse(disclosure.getTypeCode(), document);
        if (result.reason() != null) {
            log.warn("detail uncertain rceptNo={} type={} reason={}", disclosure.getRceptNo(),
                    disclosure.getTypeCode(), result.reason());
        }

        return marketCapBases.findLatestBefore(disclosure.getStockCode(), disclosure.getRceptDt())
                .map(basis -> result.detail().withMarketCap(basis, disclosure.getRceptDt()))
                .orElse(result.detail());
    }

    // 원문을 받는 동안 다른 처리가 단계를 바꿨을 수 있어 다시 읽는다
    private void complete(String rceptNo, DisclosureTypeCode type, DisclosureDetail detail) {
        Optional<Disclosure> found = findClassifiable(rceptNo);
        if (found.isEmpty()) {
            return;
        }
        Disclosure disclosure = found.get();
        disclosure.classify(type, originalOf(disclosure, type), detail, clock);

        if (!disclosures.updateClassified(disclosure)) {
            log.warn("classify skipped version conflict rceptNo={}", rceptNo);
            return;
        }
        events.publishEvent(DisclosureClassifiedEvent.from(disclosure));
        log.info("classified rceptNo={} type={} subType={} confidence={}", rceptNo, type, disclosure.getSubType(),
                disclosure.getConfidence());
    }

    private String originalOf(Disclosure disclosure, DisclosureTypeCode type) {
        if (!disclosure.isCorrection() || type == DisclosureTypeCode.OTHER) {
            return null;
        }
        return disclosures.findOriginalRceptNo(disclosure.getCorpCode(), type, disclosure.getRceptNo()).orElse(null);
    }
}
