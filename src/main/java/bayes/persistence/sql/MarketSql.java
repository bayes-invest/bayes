package bayes.persistence.sql;

public final class MarketSql {

    public static final String UPSERT_DAILY_PRICE = """
            INSERT INTO daily_price (stock_code, trade_date, market, close, change, volume)
            VALUES (:stockCode, :tradeDate, :market, :close, :change, :volume)
            ON CONFLICT (stock_code, trade_date)
            DO UPDATE SET
                market = EXCLUDED.market, close = EXCLUDED.close, change = EXCLUDED.change, volume = EXCLUDED.volume
            """;

    public static final String CREATE_PARTITION = """
            SELECT create_daily_price_partition(:year)
            """;

    public static final String UPSERT_MARKET_INDEX = """
            INSERT INTO market_index (index_code, trade_date, close)
            VALUES (:indexCode, :tradeDate, :close)
            ON CONFLICT (index_code, trade_date)
            DO UPDATE SET
                close = EXCLUDED.close
            """;

    public static final String SELECT_TRADING_DAYS = """
            SELECT trade_date
            FROM market_index
            WHERE index_code = 'KOSPI' AND trade_date BETWEEN :from AND :to
            ORDER BY trade_date
            """;

    public static final String UPSERT_STOCK_MASTER = """
            INSERT INTO stock_master (stock_code, name, market, listed, listed_shares, updated_at)
            VALUES (:stockCode, :name, :market, true, :listedShares, now())
            ON CONFLICT (stock_code)
            DO UPDATE SET
                name = EXCLUDED.name, market = EXCLUDED.market, listed = true,
                listed_shares = EXCLUDED.listed_shares, updated_at = now()
            """;

    public static final String MARK_UNLISTED = """
            UPDATE stock_master
            SET listed = false, updated_at = now()
            WHERE listed AND stock_code NOT IN (:stockCodes)
            """;

    private MarketSql() {
    }
}
