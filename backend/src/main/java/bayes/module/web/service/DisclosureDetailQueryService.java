package bayes.module.web.service;

import bayes.common.error.BayesException;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.port.DisclosureDetailQuery;
import bayes.domain.market.Market;
import bayes.module.web.dto.DetailStats;
import bayes.module.web.dto.DisclosureDetailResult;
import bayes.module.web.dto.DisclosureDetailView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import static bayes.common.error.ErrorCode.DISCLOSURE_NOT_FOUND;

@Slf4j
@Service
@RequiredArgsConstructor
public class DisclosureDetailQueryService {

    private final DisclosureDetailQuery disclosures;

    private final DetailStatChooser statChooser;

    /** 통계를 읽지 못해도 공시는 돌려준다. 통계 쿼리의 실패가 번지지 않게 트랜잭션으로 묶지 않는다. */
    public DisclosureDetailResult find(String rceptNo) {
        Disclosure disclosure = disclosures.findByRceptNo(rceptNo)
                .filter(DisclosureDetailQueryService::hasDetailPage)
                .orElseThrow(() -> new BayesException(DISCLOSURE_NOT_FOUND));
        DetailStats stats = statsOf(disclosure);

        return new DisclosureDetailResult(DisclosureDetailView.of(disclosure, stats),
                DetailCacheRule.isSettled(disclosure.getProcessingStage(), stats));
    }

    private static boolean hasDetailPage(Disclosure disclosure) {
        return disclosure.getTypeCode() != null && disclosure.getTypeCode() != DisclosureTypeCode.OTHER;
    }

    private DetailStats statsOf(Disclosure disclosure) {
        try {
            return statChooser.choose(disclosure.getTypeCode(), disclosure.getSubType(), disclosure.getConfidence(),
                    marketOf(disclosure.getCorpCls()));
        } catch (RuntimeException e) {
            log.error("detail stats failed rceptNo={}", disclosure.getRceptNo(), e);
            return null;
        }
    }

    private static Market marketOf(String corpCls) {
        return switch (corpCls) {
            case "Y" -> Market.KOSPI;
            case "K" -> Market.KOSDAQ;
            case null, default -> null;
        };
    }
}
