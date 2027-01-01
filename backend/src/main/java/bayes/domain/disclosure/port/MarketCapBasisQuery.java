package bayes.domain.disclosure.port;

import bayes.domain.disclosure.MarketCapBasis;

import java.time.LocalDate;
import java.util.Optional;

public interface MarketCapBasisQuery {

    /** date보다 앞선 가장 최근 종가와 현재 상장주식수. 종가가 없으면 빈 Optional이다. */
    Optional<MarketCapBasis> findLatestBefore(String stockCode, LocalDate date);
}
