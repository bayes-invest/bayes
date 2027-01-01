package bayes.fixture;

import bayes.domain.market.IndexQuote;
import bayes.domain.stats.PriceBar;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/** 통계 저장소, 배치 테스트가 공시, 시세, 지수, 이벤트 수익률 행을 직접 넣는다. 테스트 컨텍스트를 늘리지 않으려고 빈이 아닌 정적 도우미로 둔다. */
public final class StatsRows {

    private StatsRows() {
    }

    /** event_return이 disclosure를 참조하므로 먼저 지운다. */
    public static void 비운다(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM type_stat");
        jdbc.update("DELETE FROM event_return");
        jdbc.update("DELETE FROM disclosure");
        jdbc.update("DELETE FROM daily_price");
        jdbc.update("DELETE FROM market_index");
    }

    /** 백필 공시(수집 시각 없음). */
    public static void 공시(
            JdbcTemplate jdbc,
            String rceptNo,
            String stockCode,
            String typeCode,
            LocalDate rceptDt,
            boolean correction,
            LocalDate d0) {
        jdbc.update("""
                INSERT INTO disclosure (
                    rcept_no, corp_code, stock_code, corp_name, report_nm, rcept_dt, is_correction, type_code, d0,
                    processing_stage, stage_updated_at)
                VALUES (?, '00126380', ?, '테스트회사', '테스트 공시', ?, ?, ?, ?, 'BACKFILLED', now())
                """, rceptNo, stockCode, Date.valueOf(rceptDt), correction, typeCode,
                d0 == null ? null : Date.valueOf(d0));
    }

    public static void 지수(JdbcTemplate jdbc, List<IndexQuote> quotes) {
        jdbc.batchUpdate("INSERT INTO market_index (index_code, trade_date, close) VALUES (?, ?, ?)",
                quotes.stream()
                        .map(q -> new Object[]{q.market().name(), Date.valueOf(q.tradeDate()), q.close()})
                        .toList());
    }

    public static void 시세(JdbcTemplate jdbc, String stockCode, List<PriceBar> bars) {
        jdbc.batchUpdate(
                "INSERT INTO daily_price (stock_code, trade_date, market, close, change, volume) VALUES (?, ?, ?, ?, ?, ?)",
                bars.stream()
                        .map(b -> new Object[]{stockCode, Date.valueOf(b.tradeDate()), b.market().name(), b.close(),
                                b.change(), b.volume()})
                        .toList());
    }

    /** 조회 테스트용 유형 통계 한 행. 세부 유형은 '-', visible은 표본 30건 이상이면 true (REQ-STAT-21). */
    public static void 유형_통계(JdbcTemplate jdbc, String typeCode, String market, int win, double meanCar, int sampleN) {
        jdbc.update(
                """
                        INSERT INTO type_stat (
                            type_code, sub_type, market, win, mean_car, median_car, win_rate, std_car, t_stat,
                            mean_ret, median_ret, ret_win_rate, car_bins, ret_bins, sample_n, period_from, period_to, visible)
                        VALUES (?, '-', ?, ?, ?, 0.004, 0.55, 0.08, 2.1,
                            0.015, 0.006, 0.53, '{1,2,3,4,5,6,7,8}', '{8,7,6,5,4,3,2,1}', ?, DATE '2021-01-04', DATE '2025-10-31', ?)
                        """,
                typeCode, market, win, meanCar, sampleN, sampleN >= 30);
    }

    /** 집계 테스트용 이벤트 수익률. car_m1_*는 비우고 실제 주가 변화는 CAR와 같게 둔다. */
    public static void 이벤트_수익률(
            JdbcTemplate jdbc,
            String rceptNo,
            LocalDate d0,
            String market,
            Double car00,
            Double car01,
            Double car05,
            Double car020,
            String excludedReason,
            boolean complete) {
        jdbc.update("""
                INSERT INTO event_return (
                    rcept_no, d0, market, model, car_0_0, car_0_1, car_0_5, car_0_20,
                    ret_0_0, ret_0_1, ret_0_5, ret_0_20, excluded_reason, complete)
                VALUES (?, ?, ?, 'MARKET_MODEL', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, rceptNo, Date.valueOf(d0), market, car00, car01, car05, car020, car00, car01, car05, car020,
                excludedReason, complete);
    }
}
