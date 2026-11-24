package bayes.client.krx;

import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.market.DailyQuote;
import bayes.domain.market.FetchResult;
import bayes.domain.market.IndexQuote;
import bayes.domain.market.ListedStock;
import bayes.domain.market.Market;
import bayes.domain.market.port.CallQuota;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-DATA-11")
class KrxMarketDataSourceContractTest {

    private static final String KOSPI_DAILY = "/svc/apis/sto/stk_bydd_trd";
    private static final String KOSDAQ_DAILY = "/svc/apis/sto/ksq_bydd_trd";
    private static final String KOSPI_BASE_INFO = "/svc/apis/sto/stk_isu_base_info";
    private static final String KOSPI_INDEX = "/svc/apis/idx/kospi_dd_trd";
    private static final String KOSDAQ_INDEX = "/svc/apis/idx/kosdaq_dd_trd";

    private static final String API_KEY = "TESTKRXKEYNOTREAL00000000000000000000000";
    private static final int RETRY_ATTEMPTS = 4;
    private static final int DAILY_LIMIT = 9000;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneId.of("Asia/Seoul"));

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private CountingQuota quota;
    private KrxMarketDataSource source;

    @BeforeEach
    void 클라이언트를_만든다() {
        quota = new CountingQuota(0);
        source = 클라이언트(quota);
    }

    private static KrxMarketDataSource 클라이언트(CallQuota quota) {
        KrxProperties properties = new KrxProperties(
                wireMock.baseUrl(),
                API_KEY,
                Duration.ofSeconds(1),
                Duration.ofSeconds(3),
                new KrxProperties.Retry(RETRY_ATTEMPTS, Duration.ofMillis(10), 2.0),
                new KrxProperties.RateLimit(100, Duration.ofSeconds(1), Duration.ofSeconds(1)),
                DAILY_LIMIT);
        return new KrxMarketDataSource(
                KrxClientConfiguration.restClient(properties),
                KrxClientConfiguration.retry(properties.retry()),
                KrxClientConfiguration.rateLimiter(properties.rateLimit()),
                quota,
                CLOCK,
                properties);
    }

    private static String 녹화(String path) {
        try {
            return new ClassPathResource("krx/" + path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void 응답한다(String path, String basDd, int httpStatus, String body) {
        wireMock.stubFor(get(urlPathEqualTo(path)).withQueryParam("basDd", equalTo(basDd))
                .willReturn(aResponse()
                        .withStatus(httpStatus)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private ExternalSourceException 일별시세_실패를_받는다(LocalDate date) {
        Throwable thrown = catchThrowable(() -> source.fetchDailyQuotes(date, Market.KOSPI));
        assertThat(thrown).isInstanceOf(ExternalSourceException.class);
        return (ExternalSourceException) thrown;
    }

    private static DailyQuote 종목(FetchResult<DailyQuote> result, String stockCode) {
        return result.rows().stream().filter(q -> q.stockCode().equals(stockCode)).findFirst().orElseThrow();
    }

    private static final class CountingQuota implements CallQuota {

        private int used;

        private CountingQuota(int used) {
            this.used = used;
        }

        @Override
        public boolean tryAcquire(ExternalSource source, LocalDate day, int dailyLimit) {
            used++;
            return used <= dailyLimit;
        }
    }

    @Nested
    @DisplayName("일별매매정보를 받을 때")
    class DailyQuotes {

        @Test
        void 녹화_응답의_필드를_도메인_값으로_바꾼다() {
            // given
            응답한다(KOSPI_DAILY, "20250102", 200, 녹화("stk_bydd_trd/20250102-normal.json"));

            // when
            FetchResult<DailyQuote> result = source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            DailyQuote quote = 종목(result, "095570");
            assertSoftly(s -> {
                s.assertThat(result.rows()).hasSize(2);
                s.assertThat(result.skippedCodes()).isEmpty();
                s.assertThat(quote.name()).isEqualTo("AJ네트웍스");
                s.assertThat(quote.market()).isEqualTo(Market.KOSPI);
                s.assertThat(quote.tradeDate()).isEqualTo(LocalDate.of(2025, 1, 2));
                s.assertThat(quote.close()).isEqualByComparingTo("4295");
                s.assertThat(quote.change()).isEqualByComparingTo("-10");
                s.assertThat(quote.volume()).isEqualTo(273943L);
            });
        }

        @Test
        void 인증키는_헤더로만_보내고_쿼리에는_싣지_않는다() {
            // given
            응답한다(KOSPI_DAILY, "20250102", 200, 녹화("stk_bydd_trd/20250102-normal.json"));

            // when
            source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            wireMock.verify(getRequestedFor(urlPathEqualTo(KOSPI_DAILY))
                    .withHeader("AUTH_KEY", equalTo(API_KEY))
                    .withQueryParam("AUTH_KEY", absent())
                    .withQueryParam("basDd", equalTo("20250102")));
        }

        @Test
        void 분할일은_조정된_기준가로_계산한_전일대비를_그대로_담는다() {
            // given
            응답한다(KOSPI_DAILY, "20210415", 200, 녹화("stk_bydd_trd/20210415-split.json"));

            // when
            DailyQuote kakao = 종목(source.fetchDailyQuotes(LocalDate.of(2021, 4, 15), Market.KOSPI), "035720");

            // then
            assertSoftly(s -> {
                s.assertThat(kakao.close()).isEqualByComparingTo("120500");
                s.assertThat(kakao.change()).isEqualByComparingTo("8500");
            });
        }

        @Test
        void 거래정지_행은_거래량_0으로_담는다() {
            // given
            응답한다(KOSPI_DAILY, "20250730", 200, 녹화("stk_bydd_trd/20250730-halted.json"));

            // when
            DailyQuote halted = 종목(source.fetchDailyQuotes(LocalDate.of(2025, 7, 30), Market.KOSPI), "049770");

            // then
            assertSoftly(s -> {
                s.assertThat(halted.volume()).isZero();
                s.assertThat(halted.change()).isEqualByComparingTo(BigDecimal.ZERO);
                s.assertThat(halted.close()).isEqualByComparingTo("44700");
            });
        }

        @Test
        void 상장_첫날_행도_그대로_담는다() {
            // given
            응답한다(KOSPI_DAILY, "20220127", 200, 녹화("stk_bydd_trd/20220127-new-listing-before-2023-reform.json"));

            // when
            DailyQuote listed = 종목(source.fetchDailyQuotes(LocalDate.of(2022, 1, 27), Market.KOSPI), "373220");

            // then
            assertSoftly(s -> {
                s.assertThat(listed.close()).isEqualByComparingTo("505000");
                s.assertThat(listed.change()).isEqualByComparingTo("-92000");
            });
        }

        @Test
        void 코스닥은_코스닥_경로로_요청하고_폐지된_종목은_결과에_없다() {
            // given
            응답한다(KOSDAQ_DAILY, "20250910", 200, 녹화("ksq_bydd_trd/20250910-after-delisting.json"));

            // when
            FetchResult<DailyQuote> result = source.fetchDailyQuotes(LocalDate.of(2025, 9, 10), Market.KOSDAQ);

            // then
            assertThat(result.rows()).extracting(DailyQuote::stockCode).containsExactly("060310");
        }

        @Test
        void 당일분이_없는_빈_응답은_빈_결과다() {
            // given
            응답한다(KOSPI_DAILY, "20261124", 200, 녹화("stk_bydd_trd/20261124-same-day-empty.json"));

            // when
            FetchResult<DailyQuote> result = source.fetchDailyQuotes(LocalDate.of(2026, 11, 24), Market.KOSPI);

            // then
            assertSoftly(s -> {
                s.assertThat(result.rows()).isEmpty();
                s.assertThat(result.skippedCodes()).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("형식이 다른 행이 섞여 있을 때")
    class MalformedRows {

        @Test
        void 종가가_빈_행은_건너뛰고_종목코드를_남긴다() {
            // given
            String body = 녹화("stk_bydd_trd/20250102-normal.json")
                    .replace("\"TDD_CLSPRC\": \"4295\"", "\"TDD_CLSPRC\": \"\"");
            응답한다(KOSPI_DAILY, "20250102", 200, body);

            // when
            FetchResult<DailyQuote> result = source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            assertSoftly(s -> {
                s.assertThat(result.rows()).extracting(DailyQuote::stockCode).containsExactly("005930");
                s.assertThat(result.skippedCodes()).containsExactly("095570");
            });
        }

        @Test
        void 거래량에_문자가_섞인_행은_건너뛴다() {
            // given
            String body = 녹화("stk_bydd_trd/20250102-normal.json")
                    .replace("\"ACC_TRDVOL\": \"273943\"", "\"ACC_TRDVOL\": \"273,943\"");
            응답한다(KOSPI_DAILY, "20250102", 200, body);

            // when & then
            assertThat(source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI).skippedCodes())
                    .containsExactly("095570");
        }

        @Test
        void 요청한_시장과_다른_행은_건너뛴다() {
            // given
            String body = 녹화("stk_bydd_trd/20250102-normal.json")
                    .replaceFirst("\"MKT_NM\": \"KOSPI\"", "\"MKT_NM\": \"KONEX\"");
            응답한다(KOSPI_DAILY, "20250102", 200, body);

            // when & then
            assertThat(source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI).skippedCodes())
                    .containsExactly("095570");
        }
    }

    @Nested
    @DisplayName("지수 일별시세를 받을 때")
    @Tag("REQ-DATA-07")
    class Index {

        @Test
        void 코스피_행만_고르고_외국주포함_행은_쓰지_않는다() {
            // given
            응답한다(KOSPI_INDEX, "20250102", 200, 녹화("kospi_dd_trd/20250102.json"));

            // when
            Optional<IndexQuote> index = source.fetchIndex(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            assertThat(index).hasValueSatisfying(q -> assertSoftly(s -> {
                s.assertThat(q.market()).isEqualTo(Market.KOSPI);
                s.assertThat(q.close()).isEqualByComparingTo("2398.94");
            }));
        }

        @Test
        void 코스닥은_코스닥_행을_고른다() {
            // given
            응답한다(KOSDAQ_INDEX, "20250102", 200, 녹화("kosdaq_dd_trd/20250102.json"));

            // when & then
            assertThat(source.fetchIndex(LocalDate.of(2025, 1, 2), Market.KOSDAQ))
                    .hasValueSatisfying(q -> assertThat(q.close()).isEqualByComparingTo("686.63"));
        }

        @Test
        void 비거래일_빈_응답은_빈_값이다() {
            // given
            응답한다(KOSPI_INDEX, "20261124", 200, 녹화("stk_bydd_trd/20261124-same-day-empty.json"));

            // when & then
            assertThat(source.fetchIndex(LocalDate.of(2026, 11, 24), Market.KOSPI)).isEmpty();
        }
    }

    @Nested
    @DisplayName("종목기본정보를 받을 때")
    class ListedStocks {

        @Test
        void 단축코드를_종목코드로_쓰고_상장일과_상장주식수를_담는다() {
            // given
            응답한다(KOSPI_BASE_INFO, "20250102", 200, 녹화("stk_isu_base_info/20250102.json"));

            // when
            FetchResult<ListedStock> result = source.fetchListedStocks(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            ListedStock aj = result.rows()
                    .stream()
                    .filter(r -> r.stockCode().equals("095570"))
                    .findFirst()
                    .orElseThrow();
            assertSoftly(s -> {
                s.assertThat(result.rows()).hasSize(2);
                s.assertThat(aj.name()).isEqualTo("AJ네트웍스");
                s.assertThat(aj.market()).isEqualTo(Market.KOSPI);
                s.assertThat(aj.listedDate()).isEqualTo(LocalDate.of(2015, 8, 21));
                s.assertThat(aj.listedShares()).isEqualTo(45252759L);
            });
        }
    }

    @Nested
    @DisplayName("오류 응답을 받을 때")
    class Errors {

        @ParameterizedTest
        @ValueSource(strings = {"error/401-no-key.json", "error/401-api-not-approved.json"})
        void 인증_실패는_재시도하지_않고_응답_문구를_담지_않는다(String recording) {
            // given
            응답한다(KOSPI_DAILY, "20250102", 401, 녹화(recording));

            // when
            ExternalSourceException e = 일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_AUTH_FAILED);
                s.assertThat(e.isRetryable()).isFalse();
                s.assertThat(e.getExternalStatus()).contains("401");
                s.assertThat(e.getMessage()).doesNotContain("Unauthorized");
                s.assertThat(wireMock.getAllServeEvents()).hasSize(1);
            });
        }

        @Test
        void 서버_오류는_재시도한_뒤_일시_사용_불가로_올린다() {
            // given
            응답한다(KOSPI_DAILY, "20250102", 503, "");

            // when
            ExternalSourceException e = 일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_UNAVAILABLE);
                s.assertThat(wireMock.getAllServeEvents()).hasSize(RETRY_ATTEMPTS);
            });
        }

        @Test
        void 깨진_JSON은_응답_해석_실패다() {
            // given
            응답한다(KOSPI_DAILY, "20250102", 200, "{\"OutBlock_1\": [");

            // when & then
            assertThat(일별시세_실패를_받는다(LocalDate.of(2025, 1, 2)).getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
        }

        @Test
        void 배열이_없는_본문은_응답_해석_실패다() {
            // given
            응답한다(KOSPI_DAILY, "20250102", 200, "{}");

            // when & then
            assertThat(일별시세_실패를_받는다(LocalDate.of(2025, 1, 2)).getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
        }
    }

    @Nested
    @DisplayName("하루 호출 수 상한에 닿을 때")
    @Tag("REQ-STAT-38")
    class DailyLimit {

        @Test
        void 상한번째_호출은_보낸다() {
            // given
            KrxMarketDataSource nearLimit = 클라이언트(new CountingQuota(DAILY_LIMIT - 1));
            응답한다(KOSPI_DAILY, "20250102", 200, 녹화("stk_bydd_trd/20250102-normal.json"));

            // when
            FetchResult<DailyQuote> result = nearLimit.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            assertSoftly(s -> {
                s.assertThat(result.rows()).hasSize(2);
                s.assertThat(wireMock.getAllServeEvents()).hasSize(1);
            });
        }

        @Test
        void 상한을_넘는_호출은_보내지_않고_재시도하지_않는다() {
            // given
            KrxMarketDataSource atLimit = 클라이언트(new CountingQuota(DAILY_LIMIT));
            응답한다(KOSPI_DAILY, "20250102", 200, 녹화("stk_bydd_trd/20250102-normal.json"));

            // when
            Throwable thrown = catchThrowable(() -> atLimit.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI));

            // then
            assertSoftly(s -> {
                s.assertThat(thrown).isInstanceOf(ExternalSourceException.class);
                s.assertThat(((ExternalSourceException) thrown).getErrorCode()).isEqualTo(EXTERNAL_RATE_LIMITED);
                s.assertThat(((ExternalSourceException) thrown).isRetryable()).isFalse();
                s.assertThat(wireMock.getAllServeEvents()).isEmpty();
            });
        }

        @Test
        void 재시도도_호출_수에_들어간다() {
            // given
            응답한다(KOSPI_DAILY, "20250102", 503, "");

            // when
            일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertThat(quota.used).isEqualTo(RETRY_ATTEMPTS);
        }
    }
}
