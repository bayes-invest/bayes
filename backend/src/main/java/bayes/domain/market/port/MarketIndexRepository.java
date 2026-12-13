package bayes.domain.market.port;

import bayes.domain.market.IndexQuote;

import java.util.List;

public interface MarketIndexRepository {

    /** (지수, 거래일)이 같으면 값을 덮어쓴다. */
    void upsertAll(List<IndexQuote> quotes);
}
