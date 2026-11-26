package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-DB-03")
class V3SchemaIntegrationTest {

    private final JdbcTemplate jdbc;

    V3SchemaIntegrationTest(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 가격_테이블을_비운다() {
        jdbc.update("DELETE FROM daily_price");
        jdbc.update("DELETE FROM market_index");
        jdbc.update("DELETE FROM stock_master");
    }

    @Test
    void V3가_성공으로_적용된다() {
        // when & then
        assertThat(jdbc.queryForObject("SELECT success FROM flyway_schema_history WHERE version = '3'", Boolean.class))
                .isTrue();
    }

    @Nested
    @DisplayName("daily_price 파티션은")
    @Tag("REQ-DB-11")
    class Partitions {

        @Test
        void 백필_시작_연도_2020부터_2027까지_연_파티션과_DEFAULT가_있다() {
            // when
            List<String> partitions = jdbc.queryForList("""
                    SELECT c.relname
                    FROM pg_inherits i
                    JOIN pg_class c ON c.oid = i.inhrelid
                    WHERE i.inhparent = 'daily_price'::regclass
                    ORDER BY c.relname
                    """, String.class);

            // then
            List<String> years = IntStream.rangeClosed(2020, 2027).mapToObj(year -> "daily_price_" + year).toList();
            assertThat(partitions).containsAll(years).contains("daily_price_default");
        }

        @Test
        void 연_경계의_12월_31일과_1월_1일은_각_연도_파티션에_들어가고_범위_밖은_DEFAULT로_간다() {
            // given
            jdbc.update("""
                    INSERT INTO daily_price (stock_code, trade_date, market, close, change, volume)
                    VALUES ('005930', DATE '2024-12-31', 'KOSPI', 1, 0, 0),
                           ('005930', DATE '2025-01-01', 'KOSPI', 1, 0, 0),
                           ('005930', DATE '2019-12-31', 'KOSPI', 1, 0, 0)
                    """);

            // when
            List<String> placed = jdbc.queryForList(
                    "SELECT tableoid::regclass::text FROM daily_price ORDER BY trade_date", String.class);

            // then
            assertThat(placed).containsExactly("daily_price_default", "daily_price_2024", "daily_price_2025");
        }
    }

    @Nested
    @DisplayName("시장 구분 CHECK는")
    @Tag("REQ-DB-10")
    class MarketCheck {

        @Test
        void daily_price에_KONEX를_막는다() {
            // when & then
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO daily_price (stock_code, trade_date, market, close, change, volume)
                    VALUES ('058970', DATE '2021-08-12', 'KONEX', 1, 0, 0)
                    """)).isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @Tag("REQ-DB-05")
        void stock_master에_KONEX를_막는다() {
            // when & then
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO stock_master (stock_code, name, market, listed)
                    VALUES ('058970', '엠로', 'KONEX', true)
                    """)).isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @Tag("REQ-DB-12")
        void market_index에_KONEX를_막는다() {
            // when & then
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO market_index (index_code, trade_date, close)
                    VALUES ('KONEX', DATE '2025-01-02', 1)
                    """)).isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    @Test
    @Tag("REQ-DB-05")
    void stock_master의_corp_code는_비워_둘_수_있고_채우면_중복을_막는다() {
        // given
        jdbc.update(
                "INSERT INTO stock_master (stock_code, name, market, listed) VALUES ('000001', 'A', 'KOSPI', true)");
        jdbc.update(
                "INSERT INTO stock_master (stock_code, name, market, listed) VALUES ('000002', 'B', 'KOSPI', true)");
        jdbc.update("UPDATE stock_master SET corp_code = '00126380' WHERE stock_code = '000001'");

        // when & then
        assertThatThrownBy(
                () -> jdbc.update("UPDATE stock_master SET corp_code = '00126380' WHERE stock_code = '000002'"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
