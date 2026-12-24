package bayes.client.publicdata;

import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSourceException;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.domain.calendar.fixture.HolidayFixture.응답_2026년;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("REQ-DATA-16")
class PublicDataHolidaySourceContractTest {

    private static final String PATH = "/B090041/openapi/service/SpcdeInfoService/getRestDeInfo";
    private static final String API_KEY = "TESTPUBLICDATA+NOT/REAL==";
    private static final int YEAR = 2026;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T00:00:00Z"), ZoneId.of("Asia/Seoul"));

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private final PublicDataHolidaySource source = 클라이언트();

    private static PublicDataHolidaySource 클라이언트() {
        PublicDataProperties properties = new PublicDataProperties(
                wireMock.baseUrl(),
                API_KEY,
                Duration.ofSeconds(1),
                Duration.ofSeconds(3),
                new PublicDataProperties.Retry(2, Duration.ofMillis(10), 2.0),
                new PublicDataProperties.RateLimit(100, Duration.ofSeconds(1), Duration.ofSeconds(1)),
                100);
        return new PublicDataHolidaySource(new PublicDataCaller(
                PublicDataClientConfiguration.restClient(properties),
                PublicDataClientConfiguration.retry(properties.retry()),
                PublicDataClientConfiguration.rateLimiter(properties.rateLimit()),
                (source, day, dailyLimit) -> true,
                CLOCK,
                properties));
    }

    private static String 녹화(String name) {
        try {
            return new ClassPathResource("publicdata/holiday/" + name).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void 응답한다(int status, String body) {
        wireMock.stubFor(get(urlPathEqualTo(PATH)).withQueryParam("solYear", equalTo(String.valueOf(YEAR)))
                .withQueryParam("_type", equalTo("json"))
                .withQueryParam("serviceKey", equalTo(API_KEY))
                .willReturn(aResponse().withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private void 실패한다(ErrorCode errorCode) {
        assertThatThrownBy(() -> source.fetch(YEAR)).isInstanceOf(ExternalSourceException.class)
                .extracting(e -> ((ExternalSourceException) e).getErrorCode())
                .isEqualTo(errorCode);
    }

    @Test
    void 녹화_응답의_공휴일을_받은_순서와_이름_그대로_준다() {
        // given
        응답한다(200, 녹화("2026.json"));

        // when & then
        assertThat(source.fetch(YEAR)).containsExactlyElementsOf(응답_2026년());
    }

    @Test
    void 쉬지_않는_기념일은_뺀다() {
        // given: 삼일절만 쉬지 않는 날로 바꾼 합성 응답
        응답한다(200, 녹화("2026.json").replace("\"dateName\":\"삼일절\",\"isHoliday\":\"Y\"",
                "\"dateName\":\"삼일절\",\"isHoliday\":\"N\""));

        // when & then
        assertThat(source.fetch(YEAR)).hasSize(응답_2026년().size() - 1).noneMatch(day -> day.name().equals("삼일절"));
    }

    @Test
    void 자료가_없는_해는_빈_목록이_아니라_실패다() {
        응답한다(200, 녹화("empty.json"));

        실패한다(EXTERNAL_BAD_RESPONSE);
    }

    @Test
    void 받은_행이_전체_건수보다_적으면_실패다() {
        응답한다(200, 녹화("2026.json").replaceAll("\"totalCount\":[0-9]+", "\"totalCount\":99"));

        실패한다(EXTERNAL_BAD_RESPONSE);
    }

    @Test
    void 다른_해의_날짜가_섞이면_실패다() {
        응답한다(200, 녹화("2026.json").replace("20260101", "20250101"));

        실패한다(EXTERNAL_BAD_RESPONSE);
    }

    @ParameterizedTest
    @CsvSource({"error/403-key-not-registered.json, 403, EXTERNAL_AUTH_FAILED",
            "error/400-no-service.json, 400, EXTERNAL_BAD_RESPONSE"})
    void 게이트웨이_오류는_시세와_같은_기준으로_해석한다(String recording, int status, ErrorCode errorCode) {
        응답한다(status, 녹화("../" + recording));

        실패한다(errorCode);
    }
}
