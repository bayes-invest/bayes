package bayes.persistence;

import bayes.common.error.BayesException;
import bayes.domain.market.ListedStock;
import bayes.domain.market.port.StockMasterRepository;
import bayes.persistence.sql.MarketSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static bayes.common.error.ErrorCode.INVALID_INPUT;

@Repository
@RequiredArgsConstructor
public class JdbcStockMasterRepository implements StockMasterRepository {

    private final NamedParameterJdbcTemplate jdbc;

    // upsert와 폐지 표시가 한 트랜잭션이라, 중간에 실패하면 전 종목이 그대로 남는다 (PLAN-46 D2)
    @Override
    @Transactional
    public void replaceListed(List<ListedStock> stocks) {
        if (stocks.isEmpty()) {
            throw new BayesException(INVALID_INPUT, "empty listed stocks");
        }
        upsertListed(stocks);
        List<String> codes = stocks.stream().map(ListedStock::stockCode).toList();
        jdbc.update(MarketSql.MARK_UNLISTED, new MapSqlParameterSource("stockCodes", codes));
    }

    @Override
    public void upsertListed(List<ListedStock> stocks) {
        if (stocks.isEmpty()) {
            return;
        }
        SqlParameterSource[] batch = stocks.stream()
                .map(JdbcStockMasterRepository::parametersOf)
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate(MarketSql.UPSERT_STOCK_MASTER, batch);
    }

    private static SqlParameterSource parametersOf(ListedStock stock) {
        return new MapSqlParameterSource().addValue("stockCode", stock.stockCode())
                .addValue("name", stock.name())
                .addValue("market", stock.market().name())
                .addValue("listedShares", stock.listedShares());
    }
}
