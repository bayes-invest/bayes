package bayes.module.web;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.common.error.BayesException;
import bayes.common.error.ErrorCode;
import bayes.module.web.service.DisclosureQueryService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@BayesIntegrationTest
@AutoConfigureMockMvc
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-BASE-27")
@Tag("REQ-BASE-28")
class ApiErrorIntegrationTest {

    private static final String INTERNAL_DETAIL = "내부 사정";

    @MockitoBean
    private DisclosureQueryService disclosures;

    private final MockMvc mvc;

    ApiErrorIntegrationTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    private void 실패하면_상태와_코드만_나간다(RuntimeException failure, int expectedStatus, String expectedCode) throws Exception {
        // given
        willThrow(failure).given(disclosures).findByDate(any(), anyBoolean());

        // when
        String body = mvc.perform(get("/api/disclosures"))
                .andExpect(status().is(expectedStatus))
                .andExpect(header().doesNotExist(HttpHeaders.CACHE_CONTROL))
                .andExpect(jsonPath("$.code").value(expectedCode))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(body).doesNotContain(INTERNAL_DETAIL, "Exception", "at bayes", "trace");
    }

    @Test
    void 예상하지_못한_예외는_500이다() throws Exception {
        실패하면_상태와_코드만_나간다(new IllegalStateException(INTERNAL_DETAIL), 500, "COM-999");
    }

    @Test
    void 서비스_예외는_정해진_상태와_코드로_나간다() throws Exception {
        실패하면_상태와_코드만_나간다(new BayesException(ErrorCode.DISCLOSURE_NOT_FOUND, INTERNAL_DETAIL), 404, "DSC-001");
        실패하면_상태와_코드만_나간다(new BayesException(ErrorCode.EXTERNAL_UNAVAILABLE, INTERNAL_DETAIL), 503, "EXT-003");
    }
}
