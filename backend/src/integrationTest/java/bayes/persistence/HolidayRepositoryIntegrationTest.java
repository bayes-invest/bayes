package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.calendar.port.HolidayRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDate;
import java.util.List;

import static bayes.domain.calendar.fixture.HolidayFixture.휴일;
import static org.assertj.core.api.Assertions.assertThat;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-DATA-16")
class HolidayRepositoryIntegrationTest {

    private static final LocalDate FROM = LocalDate.of(2026, 1, 1);
    private static final LocalDate TO = LocalDate.of(2027, 12, 31);

    private final HolidayRepository holidays;
    private final JdbcTemplate jdbc;

    HolidayRepositoryIntegrationTest(HolidayRepository holidays, JdbcTemplate jdbc) {
        this.holidays = holidays;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 휴일을_비운다() {
        jdbc.update("DELETE FROM holiday");
    }

    @Test
    void 한_해를_바꾸면_사라진_휴일은_없어지고_다른_해는_그대로다() {
        // given
        holidays.replaceYear(2026, List.of(휴일("2026-01-01", "1월1일"), 휴일("2026-12-31", "임시공휴일")));
        holidays.replaceYear(2027, List.of(휴일("2027-01-01", "1월1일")));

        // when
        holidays.replaceYear(2026, List.of(휴일("2026-01-01", "1월1일")));

        // then
        assertThat(holidays.findBetween(FROM, TO))
                .containsExactly(휴일("2026-01-01", "1월1일"), 휴일("2027-01-01", "1월1일"));
    }

    @Test
    void 하루에_둘인_휴일을_받은_순서로_읽고_기간은_양_끝을_포함한다() {
        // given
        holidays.replaceYear(2026, List.of(휴일("2026-05-05", "어린이날"), 휴일("2026-05-05", "부처님오신날"),
                휴일("2026-05-06", "대체공휴일"), 휴일("2026-05-07", "임시공휴일")));

        // when & then
        assertThat(holidays.findBetween(LocalDate.of(2026, 5, 5), LocalDate.of(2026, 5, 6)))
                .containsExactly(휴일("2026-05-05", "어린이날"), 휴일("2026-05-05", "부처님오신날"),
                        휴일("2026-05-06", "대체공휴일"));
    }
}
