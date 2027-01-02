package bayes.module.web;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.common.disclaimer.Disclaimer;
import bayes.domain.stats.TypeStatRule;
import bayes.domain.stats.port.TypeStatCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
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
@Tag("REQ-WEB-42")
class StatApiIntegrationTest {

    private static final int[] WINDOWS = {0, 1, 5, 20};

    private final MockMvc mvc;
    private final TypeStatCache cache;
    private final JdbcTemplate jdbc;

    StatApiIntegrationTest(MockMvc mvc, TypeStatCache cache, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.cache = cache;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 통계를_비운다() {
        jdbc.update("DELETE FROM type_stat");
        cache.evictAll();
    }

    private void 모든_기간의_통계(String type, String subType, String market, int sampleN) {
        for (int win : WINDOWS) {
            jdbc.update("""
                    INSERT INTO type_stat (
                        type_code, sub_type, market, win, mean_car, median_car, win_rate, std_car, t_stat,
                        mean_ret, median_ret, ret_win_rate, car_bins, ret_bins, sample_n, period_from, period_to,
                        visible)
                    VALUES (?, ?, ?, ?, 0.018, -0.006, 0.46, 0.1, 1.5,
                        0.015, -0.008, 0.45, '{1,2,3,4,5,6,7,8}', '{8,7,6,5,4,3,2,1}', ?, '2021-01-04', '2025-10-31', ?)
                    """, type, subType, market, win, sampleN, sampleN >= 30);
        }
    }

    private ResultActions 조회한다() throws Exception {
        return mvc.perform(get("/api/stats"));
    }

    @Test
    @Tag("REQ-WEB-17")
    @Tag("REQ-WEB-34")
    @Tag("REQ-DIS-07")
    void 시장과_기간마다_표시_문자열과_고지를_주고_1시간_캐시한다() throws Exception {
        // given
        모든_기간의_통계("RIGHTS_ISSUE", "THIRD_PARTY", "ALL", 1612);
        모든_기간의_통계("RIGHTS_ISSUE", "THIRD_PARTY", "KOSPI", 29);
        모든_기간의_통계("RIGHTS_ISSUE", "THIRD_PARTY", "KOSDAQ", 1583);

        // when & then
        조회한다().andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=3600, public"))
                .andExpect(jsonPath("$.meta.disclaimer").value(Disclaimer.SHORT))
                .andExpect(jsonPath("$.data.statNotice").value(Disclaimer.STAT_NOTICE))
                .andExpect(jsonPath("$.data.periodText").value("2021년~2025년"))
                .andExpect(jsonPath("$.data.types", hasSize(1)))
                .andExpect(jsonPath("$.data.types[0].type").value("RIGHTS_ISSUE"))
                .andExpect(jsonPath("$.data.types[0].sub").value("THIRD_PARTY"))
                .andExpect(jsonPath("$.data.types[0].name").value("제3자배정 유상증자"))
                .andExpect(jsonPath("$.data.types[0].markets[*].market", contains("ALL", "KOSPI", "KOSDAQ")))
                .andExpect(jsonPath("$.data.types[0].markets[0].windows[*].win", contains(0, 1, 5, 20)))
                .andExpect(jsonPath("$.data.types[0].markets[0].windows[2].sampleText").value("1,612건"))
                .andExpect(jsonPath("$.data.types[0].markets[0].windows[2].mean").value(0.015))
                .andExpect(jsonPath("$.data.types[0].markets[0].windows[2].meanText").value("+1.5%"))
                .andExpect(jsonPath("$.data.types[0].markets[0].windows[2].median").value(-0.008))
                .andExpect(jsonPath("$.data.types[0].markets[0].windows[2].medianText").value("−0.8%"));
    }

    @Test
    @Tag("REQ-STAT-24")
    void 표본이_모자란_시장만_전체_시장으로_대신했다고_알린다() throws Exception {
        // given
        모든_기간의_통계("BONUS_ISSUE", TypeStatRule.ALL_SUB_TYPES, "ALL", 129);
        모든_기간의_통계("BONUS_ISSUE", TypeStatRule.ALL_SUB_TYPES, "KOSPI", 29);
        모든_기간의_통계("BONUS_ISSUE", TypeStatRule.ALL_SUB_TYPES, "KOSDAQ", 100);

        // when & then
        조회한다().andExpect(jsonPath("$.data.types[0].sub").value(nullValue()))
                .andExpect(jsonPath("$.data.types[0].markets[0].windows[*].allMarketBasis", everyItem(is(false))))
                .andExpect(jsonPath("$.data.types[0].markets[1].windows[*].allMarketBasis", everyItem(is(true))))
                .andExpect(jsonPath("$.data.types[0].markets[1].windows[*].sampleText", everyItem(is("129건"))))
                .andExpect(jsonPath("$.data.types[0].markets[2].windows[*].allMarketBasis", everyItem(is(false))));
    }

    @Test
    @Tag("REQ-WEB-05")
    void 보일_통계가_없으면_빈_목록과_고지를_준다() throws Exception {
        // given
        모든_기간의_통계("BONUS_ISSUE", TypeStatRule.ALL_SUB_TYPES, "ALL", 29);

        // when & then
        조회한다().andExpect(status().isOk())
                .andExpect(jsonPath("$.data.types", hasSize(0)))
                .andExpect(jsonPath("$.data.periodText").value(nullValue()))
                .andExpect(jsonPath("$.data.statNotice").value(Disclaimer.STAT_NOTICE));
    }
}
