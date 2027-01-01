package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-DB-03")
class V5SchemaIntegrationTest {

    private static final String RCEPT_NO = "20250102000001";
    private static final LocalDate D0 = LocalDate.of(2025, 1, 3);

    private final JdbcTemplate jdbc;

    V5SchemaIntegrationTest(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 공시_하나를_준비한다() {
        StatsRows.비운다(jdbc);
        StatsRows.공시(jdbc, RCEPT_NO, "005930", "RIGHTS_ISSUE", LocalDate.of(2025, 1, 2), false, D0);
    }

    @AfterEach
    void 비운다() {
        StatsRows.비운다(jdbc);
    }

    @Test
    void V5가_성공으로_적용된다() {
        // when & then
        assertThat(jdbc.queryForObject("SELECT success FROM flyway_schema_history WHERE version = '5'", Boolean.class))
                .isTrue();
    }

    @Nested
    @DisplayName("event_return은")
    @Tag("REQ-DB-13")
    class EventReturn {

        @Test
        void 제외_사유_네_가지와_NULL을_받는다() {
            // given
            List<String> reasons = List.of("CONTAMINATED", "NO_PRICE", "NO_ESTIMATION", "DUPLICATE");

            // when & then
            for (String reason : reasons) {
                StatsRows.이벤트_수익률(jdbc, RCEPT_NO, D0, "KOSPI", 0.01, null, null, null, reason, true);
                jdbc.update("DELETE FROM event_return");
            }
            StatsRows.이벤트_수익률(jdbc, RCEPT_NO, D0, null, null, null, null, null, null, false);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM event_return", Integer.class)).isOne();
        }

        @Test
        void CHECK_밖의_제외_사유를_막는다() {
            // when & then
            assertThatThrownBy(
                    () -> StatsRows.이벤트_수익률(jdbc, RCEPT_NO, D0, "KOSPI", null, null, null, null, "DELISTED", true))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void CHECK_밖의_모형을_막는다() {
            // when & then
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO event_return (rcept_no, d0, model, complete) VALUES (?, ?, 'FAMA_FRENCH', true)
                    """, RCEPT_NO, java.sql.Date.valueOf(D0))).isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @Tag("REQ-STAT-40")
        void CHECK_밖의_시장을_막는다() {
            // when & then
            assertThatThrownBy(
                    () -> StatsRows.이벤트_수익률(jdbc, RCEPT_NO, D0, "KONEX", null, null, null, null, null, true))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void 없는_공시를_참조하면_막는다() {
            // when & then
            assertThatThrownBy(() -> StatsRows.이벤트_수익률(jdbc, "20990101000001", D0, "KOSPI", null, null, null, null,
                    null, true)).isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    @Nested
    @DisplayName("type_stat은")
    @Tag("REQ-DB-14")
    class TypeStat {

        private void 넣는다(String typeCode, String market, int win) {
            jdbc.update(
                    """
                            INSERT INTO type_stat (
                                type_code, market, win, mean_car, median_car, win_rate, mean_ret, median_ret, ret_win_rate,
                                car_bins, ret_bins, sample_n, period_from, period_to, visible)
                            VALUES (?, ?, ?, 0, 0, 0, 0, 0, 0, '{0,0,0,0,1,0,0,0}', '{0,0,0,0,1,0,0,0}', 1, DATE '2025-01-03', DATE '2025-01-03', false)
                            """,
                    typeCode, market, win);
        }

        @Test
        @Tag("REQ-STAT-42")
        void 구간별_건수는_8개만_받는다() {
            // given
            넣는다("RIGHTS_ISSUE", "ALL", 0);

            // when & then
            assertThatThrownBy(() -> jdbc.update("UPDATE type_stat SET ret_bins = '{1,0,0,0,0,0,0}'"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void sub_type을_주지_않으면_대시다() {
            // when
            넣는다("RIGHTS_ISSUE", "ALL", 0);

            // then
            assertThat(jdbc.queryForObject("SELECT sub_type FROM type_stat", String.class)).isEqualTo("-");
        }

        @Test
        @Tag("REQ-STAT-15")
        void 시장은_KOSPI_KOSDAQ_ALL만_받는다() {
            // when
            넣는다("RIGHTS_ISSUE", "KOSPI", 0);
            넣는다("RIGHTS_ISSUE", "KOSDAQ", 0);
            넣는다("RIGHTS_ISSUE", "ALL", 0);

            // then
            assertThatThrownBy(() -> 넣는다("RIGHTS_ISSUE", "KONEX", 0))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @Tag("REQ-STAT-09")
        void 창은_0_1_5_20만_받는다() {
            // when
            for (int win : List.of(0, 1, 5, 20)) {
                넣는다("CB_ISSUE", "ALL", win);
            }

            // then
            assertThatThrownBy(() -> 넣는다("CB_ISSUE", "ALL", 2)).isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void 없는_유형을_막는다() {
            // when & then
            assertThatThrownBy(() -> 넣는다("SPIN_OFF", "ALL", 0)).isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    @Test
    @Tag("REQ-DB-09")
    void 공시의_종목_D0_인덱스와_유형_D0_인덱스가_있다() {
        // when
        List<String> indexes = jdbc.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE tablename = 'disclosure' ORDER BY indexname", String.class);

        // then
        assertThat(indexes).anySatisfy(def -> assertThat(def).contains("(stock_code, d0 DESC)"))
                .anySatisfy(def -> assertThat(def).contains("(type_code, sub_type, d0)"));
    }
}
