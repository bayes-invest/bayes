package bayes.persistence;

import bayes.domain.disclosure.MarketCapBasis;
import bayes.domain.disclosure.port.MarketCapBasisQuery;
import bayes.persistence.sql.DisclosureSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcMarketCapBasisQuery implements MarketCapBasisQuery {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public Optional<MarketCapBasis> findLatestBefore(String stockCode, LocalDate date) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("stockCode", stockCode)
                .addValue("date", date);
        return jdbc.query(DisclosureSql.SELECT_MARKET_CAP_BASIS, params,
                (rs, rowNum) -> new MarketCapBasis(rs.getObject("trade_date", LocalDate.class),
                        rs.getBigDecimal("close"), rs.getObject("listed_shares", Long.class)))
                .stream()
                .findFirst();
    }
}
