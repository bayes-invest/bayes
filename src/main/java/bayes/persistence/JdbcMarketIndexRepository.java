package bayes.persistence;

import bayes.domain.market.IndexQuote;
import bayes.domain.market.port.MarketIndexRepository;
import bayes.domain.market.port.TradingCalendar;
import bayes.persistence.sql.MarketSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

// 거래일 캘린더는 별도 테이블 없이 코스피 지수 행으로 읽는다 (PLAN-46 D3)
@Repository
@RequiredArgsConstructor
public class JdbcMarketIndexRepository implements MarketIndexRepository, TradingCalendar {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public void upsertAll(List<IndexQuote> quotes) {
        if (quotes.isEmpty()) {
            return;
        }
        SqlParameterSource[] batch = quotes.stream()
                .map(JdbcMarketIndexRepository::parametersOf)
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate(MarketSql.UPSERT_MARKET_INDEX, batch);
    }

    @Override
    public List<LocalDate> tradingDaysBetween(LocalDate from, LocalDate to) {
        return jdbc.queryForList(MarketSql.SELECT_TRADING_DAYS,
                new MapSqlParameterSource().addValue("from", from).addValue("to", to), LocalDate.class);
    }

    private static SqlParameterSource parametersOf(IndexQuote quote) {
        return new MapSqlParameterSource().addValue("indexCode", quote.market().name())
                .addValue("tradeDate", quote.tradeDate())
                .addValue("close", quote.close());
    }
}
