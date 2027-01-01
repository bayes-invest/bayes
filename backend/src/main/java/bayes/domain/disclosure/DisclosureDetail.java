package bayes.domain.disclosure;

import java.time.LocalDate;

public record DisclosureDetail(DisclosureSubType subType, Confidence confidence, DisclosureFacts facts) {

    public DisclosureDetail withMarketCap(MarketCapBasis basis, LocalDate rceptDt) {
        if (facts == null) {
            return this;
        }
        return facts.amountForMarketCap()
                .flatMap(amount -> MarketCapRatio.of(amount, basis, rceptDt))
                .map(ratio -> new DisclosureDetail(subType, confidence, facts.withMarketCapRatio(ratio)))
                .orElse(this);
    }
}
