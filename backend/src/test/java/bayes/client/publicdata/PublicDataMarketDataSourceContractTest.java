package bayes.client.publicdata;

import bayes.common.error.ErrorCode;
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
import org.junit.jupiter.params.provider.CsvSource;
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
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-DATA-14")
class PublicDataMarketDataSourceContractTest {

    private static final String STOCK_PATH = "/1160100/GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3";
    private static final String INDEX_PATH = "/1160100/GetMarketIndexInfoService_V3/getStockMarketIndex_V3";
    private static final String NORMAL_DAY = "stock/kospi-20250102-normal.json";

    private static final String API_KEY = "TESTPUBLICDATA+NOT/REAL==";
    private static final int RETRY_ATTEMPTS = 4;
    private static final int DAILY_LIMIT = 9000;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneId.of("Asia/Seoul"));

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private CountingQuota quota;
    private PublicDataMarketDataSource source;

    @BeforeEach
    void 클라이언트를_만든다() {
        quota = new CountingQuota(0);
        source = 클라이언트(quota);
    }

    private static PublicDataMarketDataSource 클라이언트(CallQuota quota) {
        PublicDataProperties properties = new PublicDataProperties(
                wireMock.baseUrl(),
                API_KEY,
                Duration.ofSeconds(1),
                Duration.ofSeconds(3),
                new PublicDataProperties.Retry(RETRY_ATTEMPTS, Duration.ofMillis(10), 2.0),
                new PublicDataProperties.RateLimit(100, Duration.ofSeconds(1), Duration.ofSeconds(1)),
                DAILY_LIMIT);
        return new PublicDataMarketDataSource(new PublicDataCaller(
                PublicDataClientConfiguration.restClient(properties),
                PublicDataClientConfiguration.retry(properties.retry()),
                PublicDataClientConfiguration.rateLimiter(properties.rateLimit()),
                quota,
                CLOCK,
                properties));
    }

    private static String 녹화(String path) {
        try {
            return new ClassPathResource("publicdata/" + path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void 시세를_준다(Market market, String basDt, int httpStatus, String body) {
        응답한다(STOCK_PATH, "mrktCls", market.name(), basDt, httpStatus, body);
    }

    private static void 지수를_준다(String indexName, String basDt, String body) {
        응답한다(INDEX_PATH, "idxNm", indexName, basDt, 200, body);
    }

    private static void 응답한다(
            String path,
            String filter,
            String value,
            String basDt,
            int httpStatus,
            String body) {
        wireMock.stubFor(get(urlPathEqualTo(path)).withQueryParam("basDt", equalTo(basDt))
                .withQueryParam(filter, equalTo(value))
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
    @DisplayName("일별 시세를 받을 때")
    class DailyQuotes {

        @Test
        void 녹화_응답의_필드를_도메인_값으로_바꾼다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200, 녹화(NORMAL_DAY));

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
                s.assertThat(quote.close()).isEqualByComparingTo("5180");
                s.assertThat(quote.change()).isEqualByComparingTo("20");
                s.assertThat(quote.volume()).isEqualTo(312580L);
            });
        }

        @Test
        @Tag("REQ-BASE-53")
        void 인증키의_특수문자는_한_번만_인코딩해_보낸다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200, 녹화(NORMAL_DAY));

            // when
            source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            assertThat(wireMock.getAllServeEvents())
                    .singleElement()
                    .satisfies(event -> assertThat(event.getRequest().getUrl())
                            .contains("serviceKey=TESTPUBLICDATA%2BNOT%2FREAL%3D%3D&")
                            .contains("resultType=json"));
        }

        @Test
        void 받은_행이_전체_건수보다_적으면_일부만_쓰지_않고_실패한다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200,
                    녹화(NORMAL_DAY).replace("\"totalCount\": 2", "\"totalCount\": 3"));

            // when & then
            assertThat(일별시세_실패를_받는다(LocalDate.of(2025, 1, 2)).getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
        }

        @Test
        void 앞의_0이_없는_소수도_값으로_담는다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200,
                    녹화(NORMAL_DAY).replace("\"vs\": \"20\"", "\"vs\": \"-.55\""));

            // when & then
            assertThat(종목(source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI), "095570").change())
                    .isEqualByComparingTo("-0.55");
        }

        @Test
        void 분할일은_조정된_기준가로_계산한_전일대비를_그대로_담는다() {
            // given
            시세를_준다(Market.KOSPI, "20210415", 200, 녹화("stock/kospi-20210415-split.json"));

            // when
            DailyQuote kakao = 종목(source.fetchDailyQuotes(LocalDate.of(2021, 4, 15), Market.KOSPI), "035720");

            // then
            assertSoftly(s -> {
                s.assertThat(kakao.close()).isEqualByComparingTo("110000");
                s.assertThat(kakao.change()).isEqualByComparingTo("7500");
            });
        }

        @Test
        void 거래정지_행은_거래량_0으로_담는다() {
            // given
            시세를_준다(Market.KOSPI, "20250730", 200, 녹화("stock/kospi-20250730-halted.json"));

            // when
            DailyQuote halted = 종목(source.fetchDailyQuotes(LocalDate.of(2025, 7, 30), Market.KOSPI), "049770");

            // then
            assertSoftly(s -> {
                s.assertThat(halted.volume()).isZero();
                s.assertThat(halted.change()).isEqualByComparingTo(BigDecimal.ZERO);
                s.assertThat(halted.close()).isEqualByComparingTo("38250");
            });
        }

        @Test
        void 상장_첫날_행도_그대로_담는다() {
            // given
            시세를_준다(Market.KOSPI, "20220127", 200, 녹화("stock/kospi-20220127-new-listing-before-2023-reform.json"));

            // when
            DailyQuote listed = 종목(source.fetchDailyQuotes(LocalDate.of(2022, 1, 27), Market.KOSPI), "373220");

            // then
            assertSoftly(s -> {
                s.assertThat(listed.close()).isEqualByComparingTo("351500");
                s.assertThat(listed.change()).isEqualByComparingTo("-60500");
            });
        }

        @Test
        void 코스닥은_코스닥만_요청하고_폐지된_종목은_결과에_없다() {
            // given
            시세를_준다(Market.KOSDAQ, "20250910", 200, 녹화("stock/kosdaq-20250910-after-delisting.json"));

            // when
            FetchResult<DailyQuote> result = source.fetchDailyQuotes(LocalDate.of(2025, 9, 10), Market.KOSDAQ);

            // then
            assertThat(result.rows()).extracting(DailyQuote::stockCode).containsExactly("060310");
        }

        @Test
        void 당일분이_없는_빈_응답은_빈_결과다() {
            // given
            시세를_준다(Market.KOSPI, "20261124", 200, 녹화("empty.json"));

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
            String body = 녹화(NORMAL_DAY)
                    .replace("\"clpr\": \"5180\"", "\"clpr\": \"\"");
            시세를_준다(Market.KOSPI, "20250102", 200, body);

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
            String body = 녹화(NORMAL_DAY)
                    .replace("\"trqu\": \"312580\"", "\"trqu\": \"312,580\"");
            시세를_준다(Market.KOSPI, "20250102", 200, body);

            // when & then
            assertThat(source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI).skippedCodes())
                    .containsExactly("095570");
        }

        @Test
        void 요청한_시장과_다른_행은_건너뛴다() {
            // given
            String body = 녹화(NORMAL_DAY)
                    .replaceFirst("\"mrktCtg\": \"KOSPI\"", "\"mrktCtg\": \"KONEX\"");
            시세를_준다(Market.KOSPI, "20250102", 200, body);

            // when & then
            assertThat(source.fetchDailyQuotes(LocalDate.of(2025, 1, 2), Market.KOSPI).skippedCodes())
                    .containsExactly("095570");
        }
    }

    @Nested
    @DisplayName("지수 시세를 받을 때")
    @Tag("REQ-DATA-07")
    class Index {

        @Test
        void 코스피_종가를_담는다() {
            // given
            지수를_준다("코스피", "20250102", 녹화("index/kospi-20250102.json"));

            // when
            Optional<IndexQuote> index = source.fetchIndex(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            assertThat(index).hasValueSatisfying(q -> assertSoftly(s -> {
                s.assertThat(q.market()).isEqualTo(Market.KOSPI);
                s.assertThat(q.close()).isEqualByComparingTo("2512.37");
            }));
        }

        @Test
        void 코스닥은_코스닥_지수를_요청한다() {
            // given
            지수를_준다("코스닥", "20250102", 녹화("index/kosdaq-20250102.json"));

            // when & then
            assertThat(source.fetchIndex(LocalDate.of(2025, 1, 2), Market.KOSDAQ))
                    .hasValueSatisfying(q -> assertThat(q.close()).isEqualByComparingTo("712.48"));
        }

        @Test
        void 비거래일_빈_응답은_빈_값이다() {
            // given
            지수를_준다("코스피", "20261124", 녹화("empty.json"));

            // when & then
            assertThat(source.fetchIndex(LocalDate.of(2026, 11, 24), Market.KOSPI)).isEmpty();
        }
    }

    @Nested
    @DisplayName("상장 종목을 받을 때")
    @Tag("REQ-COL-27")
    class ListedStocks {

        @Test
        void 그날_시세의_종목코드와_이름_시장_상장주식수를_담는다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200, 녹화(NORMAL_DAY));

            // when
            FetchResult<ListedStock> result = source.fetchListedStocks(LocalDate.of(2025, 1, 2), Market.KOSPI);

            // then
            assertThat(result.rows()).containsExactly(
                    new ListedStock("095570", "AJ네트웍스", Market.KOSPI, 39817260L),
                    new ListedStock("005930", "삼성전자", Market.KOSPI, 5812467300L));
        }

        @Test
        void 상장주식수가_숫자가_아닌_행은_건너뛰고_종목코드를_남긴다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200,
                    녹화(NORMAL_DAY).replace("\"lstgStCnt\": \"39817260\"", "\"lstgStCnt\": \"\""));

            // when & then
            assertThat(source.fetchListedStocks(LocalDate.of(2025, 1, 2), Market.KOSPI).skippedCodes())
                    .containsExactly("095570");
        }
    }

    @Nested
    @DisplayName("오류 응답을 받을 때")
    class Errors {

        @ParameterizedTest
        @CsvSource({"401, error/401-no-key.json, 20", "403, error/403-key-not-registered.json, 30"})
        void 인증_실패는_재시도하지_않고_응답_문구와_키를_담지_않는다(int httpStatus, String recording, String code) {
            // given
            시세를_준다(Market.KOSPI, "20250102", httpStatus, 녹화(recording));

            // when
            ExternalSourceException e = 일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_AUTH_FAILED);
                s.assertThat(e.isRetryable()).isFalse();
                s.assertThat(e.getExternalStatus()).contains(code);
                s.assertThat(e.getMessage()).doesNotContain("SERVICE_KEY", "서비스", "TESTPUBLICDATA");
                s.assertThat(wireMock.getAllServeEvents()).hasSize(1);
            });
        }

        @Test
        void 폐기된_주소의_400은_재시도하지_않는_응답_오류다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 400, 녹화("error/400-no-service.json"));

            // when
            ExternalSourceException e = 일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
                s.assertThat(e.getExternalStatus()).contains("12");
                s.assertThat(wireMock.getAllServeEvents()).hasSize(1);
            });
        }

        // 본문 모양은 받아 둔 오류 응답과 같고 코드만 포털 코드표의 값으로 바꿨다
        @ParameterizedTest
        @CsvSource({"22, EXTERNAL_RATE_LIMITED, 1", "23, EXTERNAL_RATE_LIMITED, 4", "05, EXTERNAL_UNAVAILABLE, 4",
                "31, EXTERNAL_AUTH_FAILED, 1", "10, EXTERNAL_BAD_RESPONSE, 1"})
        void 게이트웨이_코드에_따라_오류와_재시도를_정한다(String code, ErrorCode expected, int calls) {
            // given
            시세를_준다(Market.KOSPI, "20250102", 400,
                    녹화("error/400-no-service.json").replace("\"12\"", "\"" + code + "\""));

            // when
            ExternalSourceException e = 일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(expected);
                s.assertThat(wireMock.getAllServeEvents()).hasSize(calls);
            });
        }

        @Test
        void 모르는_코드가_붙은_5xx는_일시_장애로_보고_재시도한다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 500,
                    녹화("error/400-no-service.json").replace("\"12\"", "\"99\""));

            // when
            ExternalSourceException e = 일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_UNAVAILABLE);
                s.assertThat(wireMock.getAllServeEvents()).hasSize(4);
            });
        }

        @ParameterizedTest
        @CsvSource({"22, EXTERNAL_RATE_LIMITED", "99, EXTERNAL_BAD_RESPONSE", "원문, EXTERNAL_BAD_RESPONSE"})
        void 응답은_200이어도_결과_코드가_정상이_아니면_실패다(String code, ErrorCode expected) {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200,
                    녹화("empty.json").replace("\"resultCode\": \"00\"", "\"resultCode\": \"" + code + "\""));

            // when
            ExternalSourceException e = 일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertSoftly(s -> {
                s.assertThat(e.getErrorCode()).isEqualTo(expected);
                s.assertThat(e.getMessage()).doesNotContain("원문");
            });
        }

        @Test
        void 서버_오류는_재시도한_뒤_일시_사용_불가로_올린다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 503, "");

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
            시세를_준다(Market.KOSPI, "20250102", 200, "{\"response\": {");

            // when & then
            assertThat(일별시세_실패를_받는다(LocalDate.of(2025, 1, 2)).getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
        }

        @Test
        void 결과_코드가_없는_본문은_응답_해석_실패다() {
            // given
            시세를_준다(Market.KOSPI, "20250102", 200, "{}");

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
            PublicDataMarketDataSource nearLimit = 클라이언트(new CountingQuota(DAILY_LIMIT - 1));
            시세를_준다(Market.KOSPI, "20250102", 200, 녹화(NORMAL_DAY));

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
            PublicDataMarketDataSource atLimit = 클라이언트(new CountingQuota(DAILY_LIMIT));
            시세를_준다(Market.KOSPI, "20250102", 200, 녹화(NORMAL_DAY));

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
            시세를_준다(Market.KOSPI, "20250102", 503, "");

            // when
            일별시세_실패를_받는다(LocalDate.of(2025, 1, 2));

            // then
            assertThat(quota.used).isEqualTo(RETRY_ATTEMPTS);
        }
    }
}
