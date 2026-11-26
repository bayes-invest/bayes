package bayes.persistence;

import bayes.domain.market.IndexQuote;
import bayes.domain.market.Market;
import bayes.domain.stats.PriceBar;
import bayes.domain.stats.port.PriceHistory;
import bayes.persistence.sql.StatsSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JdbcPriceHistory implements PriceHistory {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public List<PriceBar> stockBars(String stockCode, LocalDate from, LocalDate to) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("stockCode", stockCode)
                .addValue("from", from)
                .addValue("to", to);
        return jdbc.query(StatsSql.SELECT_STOCK_BARS, params,
                (rs, rowNum) -> new PriceBar(rs.getObject("trade_date", LocalDate.class),
                        Market.valueOf(rs.getString("market")), rs.getBigDecimal("close"), rs.getBigDecimal("change"),
                        rs.getLong("volume")));
    }

    @Override
    public List<IndexQuote> indexQuotes(LocalDate from, LocalDate to) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("from", from).addValue("to", to);
        return jdbc.query(StatsSql.SELECT_INDEX_QUOTES, params,
                (rs, rowNum) -> new IndexQuote(Market.valueOf(rs.getString("index_code")),
                        rs.getObject("trade_date", LocalDate.class), rs.getBigDecimal("close")));
    }
}
