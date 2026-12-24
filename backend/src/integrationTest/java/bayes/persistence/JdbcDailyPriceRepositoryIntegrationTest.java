package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.market.DailyQuote;
import bayes.domain.market.Market;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-STAT-29")
@Tag("REQ-DB-10")
class JdbcDailyPriceRepositoryIntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2025, 1, 2);

    private final JdbcDailyPriceRepository repository;
    private final JdbcTemplate jdbc;

    JdbcDailyPriceRepositoryIntegrationTest(JdbcDailyPriceRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 시세를_비운다() {
        jdbc.update("DELETE FROM daily_price");
    }

    private static DailyQuote 시세(String stockCode, Market market, String close, String change, long volume) {
        return new DailyQuote(stockCode, "이름", market, DAY, new BigDecimal(close), new BigDecimal(change), volume);
    }

    private List<Map<String, Object>> 저장된_시세() {
        return jdbc.queryForList("SELECT * FROM daily_price ORDER BY stock_code, trade_date");
    }

    @Test
    void 같은_행을_두_번_upsert해도_행_수와_값이_같다() {
        // given
        List<DailyQuote> quotes = List.of(시세("005930", Market.KOSPI, "53400", "200", 16630538L),
                시세("095570", Market.KOSPI, "4295", "-10", 273943L));
        repository.upsertAll(quotes);
        List<Map<String, Object>> first = 저장된_시세();

        // when
        repository.upsertAll(quotes);

        // then
        assertSoftly(s -> {
            s.assertThat(저장된_시세()).hasSize(2).containsExactlyElementsOf(first);
            s.assertThat(first.get(1).get("change").toString()).isEqualTo("-10.00");
        });
    }

    @Test
    void 값이_바뀐_행은_새_값으로_덮어쓴다() {
        // given
        repository.upsertAll(List.of(시세("066970", Market.KOSDAQ, "159400", "0", 1L)));

        // when
        repository.upsertAll(List.of(시세("066970", Market.KOSPI, "160000", "600", 2L)));

        // then
        assertThat(저장된_시세()).singleElement()
                .satisfies(row -> assertSoftly(s -> {
                    s.assertThat(row.get("market")).isEqualTo("KOSPI");
                    s.assertThat(row.get("close").toString()).isEqualTo("160000.00");
                    s.assertThat(row.get("change").toString()).isEqualTo("600.00");
                    s.assertThat(row.get("volume")).isEqualTo(2L);
                }));
    }

    @Test
    @Tag("REQ-STAT-31")
    void 하루치_전_종목_규모를_한_번에_upsert한다() {
        // given
        List<DailyQuote> quotes = IntStream.range(0, 2800)
                .mapToObj(i -> 시세(String.format("%06d", i), Market.KOSDAQ, "1000", "0", 0L))
                .toList();

        // when
        repository.upsertAll(quotes);

        // then
        assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_price", Integer.class)).isEqualTo(2800);
    }

    @Test
    void 빈_목록은_아무것도_하지_않는다() {
        // when
        repository.upsertAll(List.of());

        // then
        assertThat(저장된_시세()).isEmpty();
    }
}
