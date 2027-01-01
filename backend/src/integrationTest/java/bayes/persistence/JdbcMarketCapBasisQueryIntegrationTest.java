package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.MarketCapBasis;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-CLS-26")
class JdbcMarketCapBasisQueryIntegrationTest {

    private static final String STOCK_CODE = "005930";
    private static final LocalDate RCEPT_DT = LocalDate.of(2026, 1, 5);

    private final JdbcMarketCapBasisQuery query;
    private final JdbcTemplate jdbc;

    JdbcMarketCapBasisQueryIntegrationTest(JdbcMarketCapBasisQuery query, JdbcTemplate jdbc) {
        this.query = query;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 시세와_종목을_비운다() {
        jdbc.update("DELETE FROM daily_price");
        jdbc.update("DELETE FROM stock_master");
    }

    private void 종가(LocalDate date, int close) {
        jdbc.update("INSERT INTO daily_price (stock_code, trade_date, market, close, change, volume) "
                + "VALUES (?, ?, 'KOSPI', ?, 0, 1)", STOCK_CODE, date, close);
    }

    private void 상장주식수(Long shares) {
        jdbc.update("INSERT INTO stock_master (stock_code, name, market, listed, listed_shares) "
                + "VALUES (?, '테스트회사', 'KOSPI', true, ?)", STOCK_CODE, shares);
    }

    @Test
    void 접수일_당일과_이후는_빼고_가장_최근_종가와_주식수를_준다() {
        // given
        상장주식수(10_000_000L);
        종가(LocalDate.of(2025, 12, 29), 900);
        종가(LocalDate.of(2025, 12, 30), 1000);
        종가(RCEPT_DT, 2000);
        종가(RCEPT_DT.plusDays(1), 3000);

        // when
        MarketCapBasis basis = query.findLatestBefore(STOCK_CODE, RCEPT_DT).orElseThrow();

        // then
        assertSoftly(s -> {
            s.assertThat(basis.priceDate()).isEqualTo(LocalDate.of(2025, 12, 30));
            s.assertThat(basis.close()).isEqualByComparingTo("1000");
            s.assertThat(basis.listedShares()).isEqualTo(10_000_000L);
        });
    }

    @Test
    void 종목_마스터에_없으면_주식수가_빈다() {
        // given
        종가(LocalDate.of(2025, 12, 30), 1000);

        // when & then
        assertThat(query.findLatestBefore(STOCK_CODE, RCEPT_DT).orElseThrow().listedShares()).isNull();
    }

    @Test
    @Tag("REQ-CLS-27")
    void 접수일_전_종가가_없거나_종목코드가_없으면_빈_값이다() {
        // given
        종가(RCEPT_DT, 2000);

        // when & then
        assertSoftly(s -> {
            s.assertThat(query.findLatestBefore(STOCK_CODE, RCEPT_DT)).isEmpty();
            s.assertThat(query.findLatestBefore(null, RCEPT_DT)).isEmpty();
        });
    }
}
