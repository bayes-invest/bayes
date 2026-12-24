package bayes.module.web;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.common.disclaimer.Disclaimer;
import bayes.domain.calendar.port.HolidayRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static bayes.domain.calendar.fixture.HolidayFixture.응답_2026년;
import static bayes.domain.calendar.fixture.HolidayFixture.응답_2027년;
import static bayes.domain.calendar.fixture.HolidayFixture.휴일;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@BayesIntegrationTest
@AutoConfigureMockMvc
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-WEB-38")
class ClosureApiIntegrationTest {

    private final MockMvc mvc;
    private final HolidayRepository holidays;
    private final JdbcTemplate jdbc;

    ClosureApiIntegrationTest(MockMvc mvc, HolidayRepository holidays, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.holidays = holidays;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 두_해의_휴일을_넣는다() {
        jdbc.update("DELETE FROM holiday");
        holidays.replaceYear(2026, 응답_2026년());
        holidays.replaceYear(2027, 응답_2027년());
    }

    private ResultActions 조회한다(String date) throws Exception {
        return mvc.perform(get("/api/closures").param("date", date)).andExpect(status().isOk());
    }

    @Test
    @Tag("REQ-WEB-24")
    void 공휴일이면_이유와_다음_접수일을_준다() throws Exception {
        조회한다("2026-09-24").andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, public"))
                .andExpect(jsonPath("$.meta.disclaimer").value(Disclaimer.SHORT))
                .andExpect(jsonPath("$.data.date").value("2026-09-24"))
                .andExpect(jsonPath("$.data.reasonText").value("추석 연휴"))
                .andExpect(jsonPath("$.data.nextFilingDateText").value("9월 28일 (월)"));
    }

    @Test
    @Tag("REQ-WEB-34")
    void 올해_1월부터_다음_해_12월까지의_달력과_휴장일_이름을_준다() throws Exception {
        조회한다("2026-09-24").andExpect(jsonPath("$.data.months", hasSize(24)))
                .andExpect(jsonPath("$.data.months[0].month").value("2026-01"))
                .andExpect(jsonPath("$.data.months[23].month").value("2027-12"))
                .andExpect(jsonPath("$.data.months[9].monthText").value("2026년 10월"))
                .andExpect(jsonPath("$.data.months[9].leadingBlanks").value(4))
                .andExpect(jsonPath("$.data.months[9].dayTexts", hasSize(31)))
                .andExpect(jsonPath("$.data.months[9].closures[*].date", contains("2026-10-05", "2026-10-09")))
                .andExpect(jsonPath("$.data.months[9].closures[*].dayText", contains("5일", "9일")))
                .andExpect(jsonPath("$.data.months[9].closures[*].name", contains("개천절 대체공휴일", "한글날")))
                .andExpect(jsonPath("$.data.months[10].closures", hasSize(0)))
                .andExpect(jsonPath("$.data.months[11].closures[*].marketOnly", contains(false, true)));
    }

    @Test
    void 다가오는_휴장일은_해가_바뀌는_줄에만_연도를_붙이고_시장만_쉬는_날을_구분한다() throws Exception {
        조회한다("2026-12-24")
                .andExpect(jsonPath("$.data.upcoming[*].dateText",
                        contains("12월 25일 (금)", "12월 31일 (목)", "1월 1일 (금)", "2월 8일 (월)", "2월 9일 (화)")))
                .andExpect(jsonPath("$.data.upcoming[*].name",
                        contains("성탄절", "연말 휴장", "새해 첫날", "설날 연휴", "설날 대체공휴일")))
                .andExpect(jsonPath("$.data.upcoming[*].yearText",
                        contains(nullValue(), nullValue(), is("2027년"), nullValue(),
                                nullValue())))
                .andExpect(jsonPath("$.data.upcoming[*].marketOnly", contains(false, true, false, false, false)));
    }

    @Test
    void 평일이면_이유와_다음_접수일이_없다() throws Exception {
        조회한다("2026-10-12").andExpect(jsonPath("$.data.date").value("2026-10-12"))
                .andExpect(jsonPath("$.data.reasonText").value(nullValue()))
                .andExpect(jsonPath("$.data.nextFilingDateText").value(nullValue()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2025-12-31", "2028-03-02"})
    void 자료가_없는_해는_비운다(String date) throws Exception {
        조회한다(date).andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void 다음_접수일을_모르면_비우고_평일이면_다음_해를_몰라도_답한다() throws Exception {
        // given
        jdbc.update("DELETE FROM holiday WHERE holiday_date >= DATE '2027-01-01'");
        holidays.replaceYear(2026, List.of(휴일("2026-12-31", "임시공휴일")));

        // when & then
        조회한다("2026-12-31").andExpect(jsonPath("$.data").value(nullValue()));
        조회한다("2026-12-30").andExpect(jsonPath("$.data.date").value("2026-12-30"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "abc", "+10000-01-01"})
    void 날짜가_잘못되면_400이다(String date) throws Exception {
        mvc.perform(get("/api/closures").param("date", date)).andExpect(status().isBadRequest());
    }
}
