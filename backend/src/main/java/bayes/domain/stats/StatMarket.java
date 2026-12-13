package bayes.domain.stats;

import bayes.domain.market.Market;

public enum StatMarket {

    KOSPI,
    KOSDAQ,
    ALL;

    public static StatMarket from(Market market) {
        return switch (market) {
            case KOSPI -> KOSPI;
            case KOSDAQ -> KOSDAQ;
        };
    }
}
