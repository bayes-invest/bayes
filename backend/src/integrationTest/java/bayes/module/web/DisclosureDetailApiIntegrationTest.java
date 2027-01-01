package bayes.module.web;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.common.disclaimer.Disclaimer;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.disclosure.port.DisclosureTypeAssignmentRepository;
import bayes.domain.stats.port.TypeStatCache;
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

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@BayesIntegrationTest
@AutoConfigureMockMvc
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-WEB-22")
class DisclosureDetailApiIntegrationTest {

    private static final String RCEPT_NO = "20261223000001";
    // KST 2026-12-23 09:12
    private static final Instant SEEN_AT = Instant.parse("2026-12-23T00:12:00Z");

    private final MockMvc mvc;
    private final DisclosureRepository disclosures;
    private final DisclosureTypeAssignmentRepository types;
    private final TypeStatCache cache;
    private final JdbcTemplate jdbc;

    DisclosureDetailApiIntegrationTest(
            MockMvc mvc,
            DisclosureRepository disclosures,
            DisclosureTypeAssignmentRepository types,
            TypeStatCache cache,
            JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.disclosures = disclosures;
        this.types = types;
        this.cache = cache;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 공시와_통계를_비운다() {
        jdbc.update("DELETE FROM disclosure");
        jdbc.update("DELETE FROM type_stat");
        cache.evictAll();
    }

    private void 수집(DisclosureTypeCode type) {
        RawDisclosure row = new RawDisclosure(RCEPT_NO, "00126380", "테스트회사", "005930", "K", "유상증자결정", "테스트회사",
                LocalDate.of(2026, 12, 23), "");
        disclosures.insertIfAbsent(Disclosure.collect(row, Clock.fixed(SEEN_AT, ZoneId.of("Asia/Seoul"))));
        if (type != null) {
            types.assignTypes(Map.of(RCEPT_NO, type));
        }
    }

    private void 제3자배정_300억_원을_읽었다() {
        jdbc.update("""
                UPDATE disclosure
                SET processing_stage = 'CLASSIFIED', sub_type = 'THIRD_PARTY', confidence = 'CERTAIN',
                    facts = '{"totalAmount": 30000000000, "facility": 30000000000}'::jsonb
                """);
    }

    private void 통계(String market, int win, int sampleN) {
        jdbc.update("""
                INSERT INTO type_stat (
                    type_code, sub_type, market, win, mean_car, median_car, win_rate, std_car, t_stat,
                    mean_ret, median_ret, ret_win_rate, car_bins, ret_bins, sample_n, period_from, period_to, visible)
                VALUES ('RIGHTS_ISSUE', 'THIRD_PARTY', ?, ?, 0.018, -0.006, 0.46, 0.1, 1.5,
                    0.015, -0.008, 0.45, '{1,2,3,4,5,6,7,8}', '{8,7,6,5,4,3,2,1}', ?, '2021-01-04', '2025-10-31', ?)
                """, market, win, sampleN, sampleN >= 30);
    }

    private ResultActions 조회한다() throws Exception {
        return mvc.perform(get("/api/disclosures/{rceptNo}", RCEPT_NO));
    }

    @Test
    @Tag("REQ-WEB-24")
    @Tag("REQ-WEB-34")
    @Tag("REQ-DIS-07")
    void 공시와_핵심_숫자와_통계와_고지를_준다() throws Exception {
        // given
        수집(DisclosureTypeCode.RIGHTS_ISSUE);
        제3자배정_300억_원을_읽었다();
        통계("KOSDAQ", 5, 1612);
        통계("KOSDAQ", 20, 29);
        통계("ALL", 20, 40);

        // when & then
        조회한다().andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, public"))
                .andExpect(jsonPath("$.meta.disclaimer").value(Disclaimer.SHORT))
                .andExpect(jsonPath("$.data.statNotice").value(Disclaimer.STAT_NOTICE))
                .andExpect(jsonPath("$.data.corpName").value("테스트회사"))
                .andExpect(jsonPath("$.data.marketText").value("코스닥"))
                .andExpect(jsonPath("$.data.typeName").value("제3자배정 유상증자"))
                .andExpect(jsonPath("$.data.filedAtText").value("2026년 12월 23일 09:12"))
                .andExpect(jsonPath("$.data.facts[*].text", contains("300억 원", "시설 자금")))
                .andExpect(jsonPath("$.data.facts[0].value").value(30000000000L))
                .andExpect(jsonPath("$.data.stats.reason").value(nullValue()))
                .andExpect(jsonPath("$.data.stats.windows[*].win", contains(0, 1, 5, 20)))
                .andExpect(jsonPath("$.data.stats.windows[0].priceChange").value(nullValue()))
                .andExpect(jsonPath("$.data.stats.windows[2].sampleText").value("1,612건"))
                .andExpect(jsonPath("$.data.stats.windows[2].periodText").value("2021년~2025년"))
                .andExpect(jsonPath("$.data.stats.windows[2].allMarketBasis").value(false))
                .andExpect(jsonPath("$.data.stats.windows[2].priceChange.mean").value(0.015))
                .andExpect(jsonPath("$.data.stats.windows[2].priceChange.meanText").value("+1.5%"))
                .andExpect(jsonPath("$.data.stats.windows[2].priceChange.positiveText").value("45%"))
                .andExpect(jsonPath("$.data.stats.windows[2].priceChange.bins[0].countText").value("8건"))
                .andExpect(jsonPath("$.data.stats.windows[2].marketRelative.medianText").value("−0.6%p"))
                .andExpect(jsonPath("$.data.stats.windows[2].marketRelative.bins[0].count").value(1))
                .andExpect(jsonPath("$.data.stats.windows[3].allMarketBasis").value(true));
    }

    @Test
    @Tag("REQ-WEB-39")
    void 상세를_읽지_못했으면_핵심_숫자가_없고_이유를_준다() throws Exception {
        // given
        수집(DisclosureTypeCode.RIGHTS_ISSUE);

        // when & then
        조회한다().andExpect(status().isOk())
                .andExpect(jsonPath("$.data.typeName").value("유상증자"))
                .andExpect(jsonPath("$.data.facts", hasSize(0)))
                .andExpect(jsonPath("$.data.stats.reason").value("UNREAD"));
    }

    @Test
    @Tag("REQ-WEB-17")
    void 원문을_읽는_중이면_캐시하지_않게_한다() throws Exception {
        // given
        수집(DisclosureTypeCode.RIGHTS_ISSUE);

        // when & then
        조회한다().andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.settled").doesNotExist());
    }

    @Test
    @Tag("REQ-WEB-17")
    void 끝내_읽지_못한_공시는_5분_캐시한다() throws Exception {
        // given
        수집(DisclosureTypeCode.RIGHTS_ISSUE);
        jdbc.update("UPDATE disclosure SET processing_stage = 'FAILED'");

        // when & then
        조회한다().andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, public"))
                .andExpect(jsonPath("$.data.stats.reason").value("UNREAD"));
    }

    @Test
    void 없는_공시는_404다() throws Exception {
        // when & then
        조회한다().andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DSC-001"));
    }

    @Test
    void 다루지_않는_유형과_분류_전_공시는_404다() throws Exception {
        // given
        수집(null);

        // when & then
        조회한다().andExpect(status().isNotFound());
        types.assignTypes(Map.of(RCEPT_NO, DisclosureTypeCode.OTHER));
        조회한다().andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026122300001", "202612230000011", "2026122300000a"})
    @Tag("REQ-WEB-12")
    void 접수번호가_14자리_숫자가_아니면_404다(String rceptNo) throws Exception {
        // when & then
        mvc.perform(get("/api/disclosures/{rceptNo}", rceptNo)).andExpect(status().isNotFound());
    }
}
