package bayes.domain.stats;

import bayes.domain.market.Market;

import java.time.LocalDate;

/** car는 CAR(0, +k), carFromPrev는 CAR(-1, +k) (PLAN-50 D1). 제외되지 않은 사건은 excludedReason이 null. */
public record EventReturn(
        LocalDate d0,
        Market market,
        EventModel model,
        Cars car,
        Cars carFromPrev,
        PriceChanges change,
        ExcludedReason excludedReason,
        boolean complete) {
}
