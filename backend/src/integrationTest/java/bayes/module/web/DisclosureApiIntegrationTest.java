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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@BayesIntegrationTest
@AutoConfigureMockMvc
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
class DisclosureApiIntegrationTest {

    // KST 2026-12-23 09:12
    private static final Instant SEEN_AT = Instant.parse("2026-12-23T00:12:00Z");

    private final MockMvc mvc;
    private final DisclosureRepository disclosures;
    private final DisclosureTypeAssignmentRepository types;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final RequestMappingHandlerMapping mappings;

    DisclosureApiIntegrationTest(
            MockMvc mvc,
            DisclosureRepository disclosures,
            DisclosureTypeAssignmentRepository types,
            JdbcTemplate jdbc,
            Clock clock,
            @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
        this.mvc = mvc;
        this.disclosures = disclosures;
        this.types = types;
        this.jdbc = jdbc;
        this.clock = clock;
        this.mappings = mappings;
    }

    @BeforeEach
    void 공시_원장을_비운다() {
        jdbc.update("DELETE FROM disclosure");
    }

    private void 수집(String rceptNo, LocalDate rceptDt, DisclosureTypeCode type) {
        RawDisclosure row = new RawDisclosure(rceptNo, "00126380", "테스트회사", "005930", "K", "유상증자결정", "테스트회사",
                rceptDt, "");
        disclosures.insertIfAbsent(Disclosure.collect(row, Clock.fixed(SEEN_AT, ZoneId.of("Asia/Seoul"))));
        types.assignTypes(Map.of(rceptNo, type));
    }

    @Test
    @Tag("REQ-WEB-21")
    @Tag("REQ-WEB-24")
    @Tag("REQ-DIS-08")
    void 날짜의_중요_공시를_공통_응답에_담는다() throws Exception {
        // given
        LocalDate date = LocalDate.of(2026, 12, 23);
        수집("20261223000001", date, DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223000002", date, DisclosureTypeCode.OTHER);

        // when & then
        mvc.perform(get("/api/disclosures").param("date", "2026-12-23").param("important", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.date").value("2026-12-23"))
                .andExpect(jsonPath("$.data.dateText").value("2026년 12월 23일"))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].rceptNo").value("20261223000001"))
                .andExpect(jsonPath("$.data.items[0].corpName").value("테스트회사"))
                .andExpect(jsonPath("$.data.items[0].typeLabel").value("유상증자"))
                .andExpect(jsonPath("$.data.items[0].marketText").value("코스닥"))
                .andExpect(jsonPath("$.data.items[0].correction").value(false))
                .andExpect(jsonPath("$.data.items[0].seenAtText").value("09:12"))
                .andExpect(jsonPath("$.meta.asOf").isString())
                .andExpect(jsonPath("$.meta.disclaimer").value(Disclaimer.SHORT));
    }

    @Test
    @Tag("REQ-WEB-21")
    void 날짜와_중요_여부를_빼면_오늘의_모든_공시다() throws Exception {
        // given
        LocalDate today = LocalDate.now(clock);
        수집("20261223000001", today, DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223000002", today, DisclosureTypeCode.OTHER);
        수집("20261223000003", today.minusDays(1), DisclosureTypeCode.RIGHTS_ISSUE);

        // when & then
        mvc.perform(get("/api/disclosures"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.date").value(today.toString()))
                .andExpect(jsonPath("$.data.items.length()").value(2));
    }

    @Test
    @Tag("REQ-WEB-17")
    void 응답을_30초_동안_공용으로_캐시할_수_있다() throws Exception {
        // when & then
        mvc.perform(get("/api/disclosures"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=30, public"));
    }

    @Test
    @Tag("REQ-WEB-25")
    void 다른_출처에_허용_헤더를_주지_않는다() throws Exception {
        // when & then
        mvc.perform(get("/api/disclosures").header(HttpHeaders.ORIGIN, "https://other.example.test"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        mvc.perform(request(HttpMethod.OPTIONS, "/api/disclosures")
                .header(HttpHeaders.ORIGIN, "https://other.example.test")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "2026-02-30", "20261223", "어제", "+999999999-01-01", "0000-01-01"})
    @Tag("REQ-BASE-30")
    @Tag("REQ-BASE-28")
    void 날짜_형식이_틀리면_400이고_보낸_값을_되돌려주지_않는다(String date) throws Exception {
        // when
        String body = mvc.perform(get("/api/disclosures").param("date", date))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COM-001"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(body).doesNotContain(date);
    }

    @Test
    @Tag("REQ-BASE-28")
    void 없는_API_경로는_code가_담긴_404다() throws Exception {
        // when & then
        mvc.perform(get("/api/none"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/problem+json"))
                .andExpect(jsonPath("$.code").value("COM-001"));
    }

    @Test
    @Tag("REQ-WEB-02")
    void 웹_모듈에는_GET만_있다() {
        // when & then
        assertThat(mappings.getHandlerMethods().entrySet())
                .filteredOn(entry -> entry.getValue().getBeanType().getPackageName().startsWith("bayes."))
                .isNotEmpty()
                .allSatisfy(entry -> assertThat(entry.getKey().getMethodsCondition().getMethods())
                        .containsExactly(RequestMethod.GET));
    }
}
