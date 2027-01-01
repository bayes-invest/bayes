package bayes.domain.disclosure;

import java.math.BigDecimal;
import java.util.Optional;

public sealed interface DisclosureFacts permits RightsIssueFacts, CbIssueFacts, BuybackFacts,
        SupplyContractFacts, StockCancelFacts, BonusIssueFacts, MajorStakeFacts {

    /** 시가총액과 비교할 금액. 비교하지 않는 유형이거나 금액을 못 읽었으면 비어 있다. */
    Optional<BigDecimal> amountForMarketCap();

    DisclosureFacts withMarketCapRatio(MarketCapRatio ratio);
}
