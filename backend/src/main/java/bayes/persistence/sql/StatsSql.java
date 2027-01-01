package bayes.persistence.sql;

public final class StatsSql {

    public static final String SELECT_EVENT_DAYS_AFTER = """
            SELECT rcept_no, first_seen_at, rcept_dt, d0
            FROM disclosure
            WHERE stock_code IS NOT NULL AND rcept_no > :afterRceptNo
                AND (:all OR d0 IS NULL OR rcept_dt >= :recentFrom)
            ORDER BY rcept_no
            LIMIT :limit
            """;

    public static final String ASSIGN_EVENT_DAY = """
            UPDATE disclosure
            SET d0 = :d0
            WHERE rcept_no = :rceptNo AND d0 IS DISTINCT FROM CAST(:d0 AS date)
            """;

    public static final String SELECT_TARGETS_AFTER = """
            SELECT d.rcept_no, d.stock_code, d.type_code, d.d0
            FROM disclosure d
            LEFT JOIN event_return e ON e.rcept_no = d.rcept_no
            WHERE d.stock_code IS NOT NULL AND d.d0 IS NOT NULL AND d.d0 <= :baseDate AND NOT d.is_correction
                AND d.type_code IN (:types)
                AND (:recompute OR e.rcept_no IS NULL OR NOT e.complete OR e.d0 <> d.d0
                    OR (e.car_0_0 IS NOT NULL AND e.ret_0_0 IS NULL))
                AND (d.stock_code, d.rcept_no) > (:afterStockCode, :afterRceptNo)
            ORDER BY d.stock_code, d.rcept_no
            LIMIT :limit
            """;

    public static final String SELECT_CANDIDATES = """
            SELECT d.rcept_no, d.stock_code, d.type_code, d.d0, d.is_correction, t.is_important
            FROM disclosure d
            JOIN disclosure_type t ON t.type_code = d.type_code
            WHERE d.stock_code IN (:stockCodes) AND d.d0 IS NOT NULL AND d.d0 <= :baseDate AND d.type_code <> 'OTHER'
            ORDER BY d.stock_code, d.rcept_no
            """;

    public static final String UPSERT_EVENT_RETURN = """
            INSERT INTO event_return (
                rcept_no, d0, market, model, car_0_0, car_0_1, car_0_5, car_0_20,
                car_m1_0, car_m1_1, car_m1_5, car_m1_20, ret_0_0, ret_0_1, ret_0_5, ret_0_20, excluded_reason, complete)
            VALUES (
                :rceptNo, :d0, :market, :model, :car00, :car01, :car05, :car020,
                :carM10, :carM11, :carM15, :carM120, :ret00, :ret01, :ret05, :ret020, :excludedReason, :complete)
            ON CONFLICT (rcept_no)
            DO UPDATE SET
                d0 = EXCLUDED.d0, market = EXCLUDED.market, model = EXCLUDED.model,
                car_0_0 = EXCLUDED.car_0_0, car_0_1 = EXCLUDED.car_0_1, car_0_5 = EXCLUDED.car_0_5,
                car_0_20 = EXCLUDED.car_0_20, car_m1_0 = EXCLUDED.car_m1_0, car_m1_1 = EXCLUDED.car_m1_1,
                car_m1_5 = EXCLUDED.car_m1_5, car_m1_20 = EXCLUDED.car_m1_20,
                ret_0_0 = EXCLUDED.ret_0_0, ret_0_1 = EXCLUDED.ret_0_1, ret_0_5 = EXCLUDED.ret_0_5,
                ret_0_20 = EXCLUDED.ret_0_20,
                excluded_reason = EXCLUDED.excluded_reason, complete = EXCLUDED.complete
            """;

    public static final String SELECT_STOCK_BARS = """
            SELECT trade_date, market, close, change, volume
            FROM daily_price
            WHERE stock_code = :stockCode AND trade_date BETWEEN :from AND :to
            ORDER BY trade_date
            """;

    public static final String SELECT_INDEX_QUOTES = """
            SELECT index_code, trade_date, close
            FROM market_index
            WHERE trade_date BETWEEN :from AND :to
            ORDER BY trade_date, index_code
            """;

    // 명세 §10.4: 집계 대상은 제외 사유가 없고 complete인 사건(REQ-STAT-12, PLAN-50 D4). 창마다 CAR가 있는 사건만 센다.
    // mean_car는 상, 하위 1% 분위로 깎은 평균(REQ-STAT-16), median_car는 원값 중앙값(REQ-STAT-17),
    // win_rate는 CAR > 0 비율(REQ-STAT-18), t_stat = mean_car / (std_car / sqrt(n))(REQ-STAT-19, 깎은 값의 표준편차),
    // period는 D0 최소, 최대(REQ-STAT-20), visible은 표본 하한 이상(REQ-STAT-21). market에 ALL(REQ-STAT-15).
    // 사건마다 유형 전체('-')와, 상세가 CERTAIN이면 세부 유형에 한 번씩 들어간다(PLAN-89 D3).
    // 실제 주가 변화(ret)도 같은 표본에서 같은 방법으로 집계한다. *_bins는 깎지 않은 값의 구간별 건수로,
    // width_bucket이 경계 이상을 위 구간에 넣는다(REQ-STAT-42).
    // 이번 집계에 없는 키의 행은 지운다. 갱신된 행은 upserted에 있어 한 문장에서 두 번 바뀌지 않는다
    public static final String AGGREGATE_TYPE_STAT = """
            WITH base AS (
                SELECT
                    d.type_code, CASE WHEN d.confidence = 'CERTAIN' THEN d.sub_type END AS sub_type,
                    e.market, w.win, w.car, w.ret, e.d0
                FROM event_return e
                JOIN disclosure d ON d.rcept_no = e.rcept_no
                CROSS JOIN LATERAL (VALUES
                    (0, e.car_0_0, e.ret_0_0), (1, e.car_0_1, e.ret_0_1),
                    (5, e.car_0_5, e.ret_0_5), (20, e.car_0_20, e.ret_0_20)) AS w (win, car, ret)
                WHERE e.excluded_reason IS NULL AND e.complete AND e.d0 <= :baseDate AND w.car IS NOT NULL
                    AND NOT d.is_correction AND d.type_code IN (:types)
            ),
            samples AS (
                SELECT
                    b.type_code, s.sub_type, m.market, b.win, b.car, b.ret, b.d0,
                    width_bucket(b.car, CAST(:binEdges AS double precision[])) AS car_bin,
                    width_bucket(b.ret, CAST(:binEdges AS double precision[])) AS ret_bin
                FROM base b
                CROSS JOIN LATERAL (VALUES (b.market), ('ALL')) AS m (market)
                CROSS JOIN LATERAL (VALUES (:allSubTypes), (b.sub_type)) AS s (sub_type)
                WHERE s.sub_type IS NOT NULL
            ),
            bounds AS (
                SELECT
                    type_code, sub_type, market, win,
                    percentile_cont(:lower) WITHIN GROUP (ORDER BY car) AS lo,
                    percentile_cont(:upper) WITHIN GROUP (ORDER BY car) AS hi,
                    percentile_cont(0.5) WITHIN GROUP (ORDER BY car) AS median_car,
                    percentile_cont(:lower) WITHIN GROUP (ORDER BY ret) AS ret_lo,
                    percentile_cont(:upper) WITHIN GROUP (ORDER BY ret) AS ret_hi,
                    percentile_cont(0.5) WITHIN GROUP (ORDER BY ret) AS median_ret
                FROM samples
                GROUP BY type_code, sub_type, market, win
            ),
            agg AS (
                SELECT
                    s.type_code, s.sub_type, s.market, s.win,
                    avg(LEAST(GREATEST(s.car, b.lo), b.hi)) AS mean_car,
                    min(b.median_car) AS median_car,
                    avg(CASE WHEN s.car > 0 THEN 1.0 ELSE 0.0 END) AS win_rate,
                    stddev_samp(LEAST(GREATEST(s.car, b.lo), b.hi)) AS std_car,
                    avg(LEAST(GREATEST(s.ret, b.ret_lo), b.ret_hi)) AS mean_ret,
                    min(b.median_ret) AS median_ret,
                    avg(CASE WHEN s.ret > 0 THEN 1.0 ELSE 0.0 END) AS ret_win_rate,
                    CAST(ARRAY[
                        count(*) FILTER (WHERE s.car_bin = 0),
                        count(*) FILTER (WHERE s.car_bin = 1),
                        count(*) FILTER (WHERE s.car_bin = 2),
                        count(*) FILTER (WHERE s.car_bin = 3),
                        count(*) FILTER (WHERE s.car_bin = 4),
                        count(*) FILTER (WHERE s.car_bin = 5),
                        count(*) FILTER (WHERE s.car_bin = 6),
                        count(*) FILTER (WHERE s.car_bin = 7)] AS integer[]) AS car_bins,
                    CAST(ARRAY[
                        count(*) FILTER (WHERE s.ret_bin = 0),
                        count(*) FILTER (WHERE s.ret_bin = 1),
                        count(*) FILTER (WHERE s.ret_bin = 2),
                        count(*) FILTER (WHERE s.ret_bin = 3),
                        count(*) FILTER (WHERE s.ret_bin = 4),
                        count(*) FILTER (WHERE s.ret_bin = 5),
                        count(*) FILTER (WHERE s.ret_bin = 6),
                        count(*) FILTER (WHERE s.ret_bin = 7)] AS integer[]) AS ret_bins,
                    count(*) AS sample_n,
                    min(s.d0) AS period_from,
                    max(s.d0) AS period_to
                FROM samples s
                JOIN bounds b
                    ON b.type_code = s.type_code AND b.sub_type = s.sub_type AND b.market = s.market AND b.win = s.win
                GROUP BY s.type_code, s.sub_type, s.market, s.win
            ),
            upserted AS (
                INSERT INTO type_stat (
                    type_code, sub_type, market, win, mean_car, median_car, win_rate, std_car, t_stat,
                    mean_ret, median_ret, ret_win_rate, car_bins, ret_bins,
                    sample_n, period_from, period_to, visible)
                SELECT
                    type_code, sub_type, market, win, mean_car, median_car, win_rate, std_car,
                    CASE WHEN std_car > 0 THEN mean_car / (std_car / sqrt(sample_n)) END,
                    mean_ret, median_ret, ret_win_rate, car_bins, ret_bins,
                    sample_n, period_from, period_to, sample_n >= :minSample
                FROM agg
                ON CONFLICT (type_code, sub_type, market, win)
                DO UPDATE SET
                    mean_car = EXCLUDED.mean_car, median_car = EXCLUDED.median_car, win_rate = EXCLUDED.win_rate,
                    std_car = EXCLUDED.std_car, t_stat = EXCLUDED.t_stat, mean_ret = EXCLUDED.mean_ret,
                    median_ret = EXCLUDED.median_ret, ret_win_rate = EXCLUDED.ret_win_rate,
                    car_bins = EXCLUDED.car_bins, ret_bins = EXCLUDED.ret_bins, sample_n = EXCLUDED.sample_n,
                    period_from = EXCLUDED.period_from, period_to = EXCLUDED.period_to, visible = EXCLUDED.visible
                RETURNING type_code, sub_type, market, win
            ),
            removed AS (
                DELETE FROM type_stat t
                WHERE NOT EXISTS (
                    SELECT 1 FROM upserted u
                    WHERE u.type_code = t.type_code AND u.sub_type = t.sub_type AND u.market = t.market AND u.win = t.win)
                RETURNING 1
            )
            SELECT count(*) FROM upserted
            """;

    public static final String SELECT_TYPE_STAT = """
            SELECT
                type_code, sub_type, market, win, mean_car, median_car, win_rate, std_car, t_stat,
                mean_ret, median_ret, ret_win_rate, car_bins, ret_bins, sample_n, period_from, period_to, visible
            FROM type_stat
            WHERE type_code = :typeCode AND sub_type = :subType AND market = :market
            ORDER BY win
            """;

    private StatsSql() {
    }
}
