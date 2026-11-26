package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.common.error.BayesException;
import bayes.domain.market.ListedStock;
import bayes.domain.market.Market;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDate;
import java.util.List;

import static bayes.common.error.ErrorCode.INVALID_INPUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-DATA-08")
@Tag("REQ-COL-27")
class JdbcStockMasterRepositoryIntegrationTest {

    private static final LocalDate LISTED = LocalDate.of(2000, 1, 1);

    private final JdbcStockMasterRepository repository;
    private final JdbcTemplate jdbc;

    JdbcStockMasterRepositoryIntegrationTest(JdbcStockMasterRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 마스터를_비운다() {
        jdbc.update("DELETE FROM stock_master");
    }

    private static ListedStock 종목(String code, String name, Market market, long shares) {
        return new ListedStock(code, name, market, LISTED, shares);
    }

    private List<String> 마스터() {
        return jdbc.queryForList(
                "SELECT stock_code || ' ' || name || ' ' || market || ' ' || listed || ' ' || listed_shares "
                        + "FROM stock_master ORDER BY stock_code",
                String.class);
    }

    @Test
    void 이름_시장_상장주식수를_현재_값으로_갱신한다() {
        // given
        repository.replaceListed(List.of(종목("066970", "엘앤에프", Market.KOSDAQ, 100L)));

        // when
        repository.replaceListed(List.of(종목("066970", "엘앤에프", Market.KOSPI, 200L)));

        // then
        assertThat(마스터()).containsExactly("066970 엘앤에프 KOSPI true 200");
    }

    @Test
    @Tag("REQ-DATA-12")
    void 목록에서_빠진_종목은_listed_false로_남기고_다시_나타나면_true로_돌린다() {
        // given
        repository.replaceListed(List.of(종목("005930", "삼성전자", Market.KOSPI, 1L),
                종목("024810", "이화전기", Market.KOSDAQ, 2L)));

        // when
        repository.replaceListed(List.of(종목("005930", "삼성전자", Market.KOSPI, 1L)));
        List<String> afterDelisting = 마스터();
        repository.replaceListed(List.of(종목("005930", "삼성전자", Market.KOSPI, 1L),
                종목("024810", "이화전기", Market.KOSDAQ, 2L)));

        // then
        assertThat(afterDelisting).containsExactly("005930 삼성전자 KOSPI true 1", "024810 이화전기 KOSDAQ false 2");
        assertThat(마스터()).containsExactly("005930 삼성전자 KOSPI true 1", "024810 이화전기 KOSDAQ true 2");
    }

    @Test
    void 빈_목록은_받지_않고_마스터를_그대로_둔다() {
        // given
        repository.replaceListed(List.of(종목("005930", "삼성전자", Market.KOSPI, 1L)));

        // when & then
        assertThatThrownBy(() -> repository.replaceListed(List.of())).isInstanceOf(BayesException.class)
                .extracting(e -> ((BayesException) e).getErrorCode())
                .isEqualTo(INVALID_INPUT);
        assertThat(마스터()).containsExactly("005930 삼성전자 KOSPI true 1");
    }

    @Test
    void 폐지_표시_없는_갱신은_목록에_없는_종목을_건드리지_않는다() {
        // given
        repository.replaceListed(List.of(종목("005930", "삼성전자", Market.KOSPI, 1L),
                종목("024810", "이화전기", Market.KOSDAQ, 2L)));

        // when
        repository.upsertListed(List.of(종목("005930", "삼성전자", Market.KOSPI, 3L)));

        // then
        assertThat(마스터()).containsExactly("005930 삼성전자 KOSPI true 3", "024810 이화전기 KOSDAQ true 2");
    }
}
