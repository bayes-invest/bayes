package bayes.persistence;

import bayes.domain.disclosure.BonusIssueFacts;
import bayes.domain.disclosure.BuybackFacts;
import bayes.domain.disclosure.CbIssueFacts;
import bayes.domain.disclosure.DisclosureFacts;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.MajorStakeFacts;
import bayes.domain.disclosure.RightsIssueFacts;
import bayes.domain.disclosure.StockCancelFacts;
import bayes.domain.disclosure.SupplyContractFacts;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

// 저장 형식이 앱 전역 Jackson 설정에 따라 바뀌지 않게 자체 JsonMapper를 쓴다
final class DisclosureFactsJson {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Map<DisclosureTypeCode, Class<? extends DisclosureFacts>> TYPE_TO_FACTS = Map.of(
            DisclosureTypeCode.RIGHTS_ISSUE, RightsIssueFacts.class, DisclosureTypeCode.CB_ISSUE, CbIssueFacts.class,
            DisclosureTypeCode.BUYBACK, BuybackFacts.class, DisclosureTypeCode.SUPPLY_CONTRACT,
            SupplyContractFacts.class, DisclosureTypeCode.STOCK_CANCEL, StockCancelFacts.class,
            DisclosureTypeCode.BONUS_ISSUE, BonusIssueFacts.class, DisclosureTypeCode.MAJOR_STAKE,
            MajorStakeFacts.class);

    private DisclosureFactsJson() {
    }

    static String write(DisclosureFacts facts) {
        return facts == null ? null : JSON.writeValueAsString(facts);
    }

    static DisclosureFacts read(DisclosureTypeCode type, String json) {
        if (type == null || json == null || !TYPE_TO_FACTS.containsKey(type)) {
            return null;
        }
        return JSON.readValue(json, TYPE_TO_FACTS.get(type));
    }
}
