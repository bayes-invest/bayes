package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.market.IndexQuote;
import bayes.domain.market.Market;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
class JdbcMarketIndexRepositoryIntegrationTest {

    private final JdbcMarketIndexRepository repository;
    private final JdbcTemplate jdbc;

    JdbcMarketIndexRepositoryIntegrationTest(JdbcMarketIndexRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 지수를_비운다() {
        jdbc.update("DELETE FROM market_index");
    }

    private static IndexQuote 지수(Market market, int month, int day, String close) {
        return new IndexQuote(market, LocalDate.of(2025, month, day), new BigDecimal(close));
    }

    @Nested
    @DisplayName("upsert하면")
    @Tag("REQ-DB-12")
    @Tag("REQ-STAT-29")
    class Upsert {

        @Test
        void 같은_행을_두_번_넣어도_행_수와_값이_같고_바뀐_값은_덮어쓴다() {
            // given
            repository.upsertAll(List.of(지수(Market.KOSPI, 1, 2, "2398.94"), 지수(Market.KOSDAQ, 1, 2, "686.63")));
            repository.upsertAll(List.of(지수(Market.KOSPI, 1, 2, "2398.94"), 지수(Market.KOSDAQ, 1, 2, "686.63")));

            // when
            repository.upsertAll(List.of(지수(Market.KOSDAQ, 1, 2, "700.00")));

            // then
            List<Map<String, Object>> rows = jdbc
                    .queryForList("SELECT index_code, close::text AS close FROM market_index ORDER BY index_code");
            assertThat(rows).extracting(row -> row.get("index_code") + " " + row.get("close"))
                    .containsExactly("KOSDAQ 700.00", "KOSPI 2398.94");
        }
    }

    @Nested
    @DisplayName("거래일을 조회하면")
    @Tag("REQ-DATA-07")
    class TradingDays {

        @BeforeEach
        void 지수_행을_넣는다() {
            // 1/1 신정은 행이 없다. 1/6은 코스닥 행만 있는 가상의 날이다
            repository.upsertAll(List.of(지수(Market.KOSPI, 1, 3, "2441.92"), 지수(Market.KOSPI, 1, 2, "2398.94"),
                    지수(Market.KOSDAQ, 1, 2, "686.63"), 지수(Market.KOSDAQ, 1, 6, "700.00"),
                    지수(Market.KOSPI, 1, 7, "2492.10")));
        }

        @Test
        void 코스피_행이_있는_날만_양_끝을_포함해_오름차순으로_돌려준다() {
            // when & then
            assertThat(repository.tradingDaysBetween(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 7)))
                    .containsExactly(LocalDate.of(2025, 1, 2), LocalDate.of(2025, 1, 3), LocalDate.of(2025, 1, 7));
        }

        @Test
        void 시작과_끝이_거래일이면_둘_다_넣는다() {
            // when & then
            assertThat(repository.tradingDaysBetween(LocalDate.of(2025, 1, 2), LocalDate.of(2025, 1, 3)))
                    .containsExactly(LocalDate.of(2025, 1, 2), LocalDate.of(2025, 1, 3));
        }

        @Test
        void 거래일이_없는_기간이면_빈_목록이다() {
            // when & then
            assertThat(repository.tradingDaysBetween(LocalDate.of(2025, 1, 4), LocalDate.of(2025, 1, 6))).isEmpty();
        }
    }
}
