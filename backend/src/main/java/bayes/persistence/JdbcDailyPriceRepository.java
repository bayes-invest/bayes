package bayes.persistence;

import bayes.domain.market.DailyQuote;
import bayes.domain.market.port.DailyPriceRepository;
import bayes.persistence.sql.MarketSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.List;

// 대량 upsert라 JDBC로 쓴다. 청크 크기는 부르는 쪽(배치)이 정한다 (REQ-STAT-31)
@Repository
@RequiredArgsConstructor
public class JdbcDailyPriceRepository implements DailyPriceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public void upsertAll(List<DailyQuote> quotes) {
        if (quotes.isEmpty()) {
            return;
        }
        SqlParameterSource[] batch = quotes.stream()
                .map(JdbcDailyPriceRepository::parametersOf)
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate(MarketSql.UPSERT_DAILY_PRICE, batch);
    }

    @Override
    public void createPartition(int year) {
        jdbc.execute(MarketSql.CREATE_PARTITION, new MapSqlParameterSource("year", year),
                (PreparedStatementCallback<Boolean>) statement -> statement.execute());
    }

    private static SqlParameterSource parametersOf(DailyQuote quote) {
        return new MapSqlParameterSource().addValue("stockCode", quote.stockCode())
                .addValue("tradeDate", quote.tradeDate())
                .addValue("market", quote.market().name())
                .addValue("close", quote.close())
                .addValue("change", quote.change())
                .addValue("volume", quote.volume());
    }
}
