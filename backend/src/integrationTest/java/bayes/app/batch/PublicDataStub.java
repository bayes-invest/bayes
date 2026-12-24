package bayes.app.batch;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.http.Request;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

/**
 * 배치 통합 테스트의 공공데이터포털 자리. JVM에서 한 번만 띄워 캐시된 컨텍스트들이 같은 주소를 본다. 따로 정하지 않은 요청은 비거래일 응답(200, 0건,
 * src/test/resources/publicdata/README.md)을 받는다.
 */
public final class PublicDataStub {

    /** 요청 하나를 가리키는 이름. 어느 서비스에 어떤 거르는 값을 보내는지다. */
    public enum Api {

        KOSPI_STOCKS(STOCK_PATH, "mrktCls", "KOSPI"),
        KOSDAQ_STOCKS(STOCK_PATH, "mrktCls", "KOSDAQ"),
        KOSPI_INDEX(INDEX_PATH, "idxNm", "코스피"),
        KOSDAQ_INDEX(INDEX_PATH, "idxNm", "코스닥");

        private final String path;
        private final String filter;
        private final String value;

        Api(String path, String filter, String value) {
            this.path = path;
            this.filter = filter;
            this.value = value;
        }

        private boolean matches(Request request) {
            return request.getUrl().startsWith(path + "?") && request.queryParameter(filter).isPresent()
                    && request.queryParameter(filter).containsValue(value);
        }
    }

    private static final String STOCK_PATH = "/1160100/GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3";
    private static final String INDEX_PATH = "/1160100/GetMarketIndexInfoService_V3/getStockMarketIndex_V3";
    private static final String HOLIDAY_PATH = "/B090041/openapi/service/SpcdeInfoService/getRestDeInfo";
    private static final String BASE_DATE = "basDt";
    private static final String EMPTY = "empty.json";

    private static final WireMockServer SERVER = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        SERVER.start();
    }

    private PublicDataStub() {
    }

    public static String baseUrl() {
        return SERVER.baseUrl();
    }

    /** 스텁과 요청 기록을 지우고, 모든 요청에 빈 응답을 준다. */
    public static void reset() {
        SERVER.resetAll();
        SERVER.stubFor(get(anyUrl()).atPriority(10).willReturn(빈_응답()));
    }

    /** api의 basDt 요청에 src/test/resources/publicdata/{recording}을 준다. */
    public static void 녹화(Api api, String basDt, String recording) {
        응답(api, basDt, json(read(recording)));
    }

    public static void 응답(Api api, String basDt, ResponseDefinitionBuilder response) {
        SERVER.stubFor(get(urlPathEqualTo(api.path)).atPriority(1)
                .withQueryParam(BASE_DATE, equalTo(basDt))
                .withQueryParam(api.filter, equalTo(api.value))
                .willReturn(response));
    }

    public static void 휴일(int year, String recording) {
        SERVER.stubFor(get(urlPathEqualTo(HOLIDAY_PATH)).atPriority(1)
                .withQueryParam("solYear", equalTo(String.valueOf(year)))
                .willReturn(json(read(recording))));
    }

    public static ResponseDefinitionBuilder 빈_응답() {
        return json(read(EMPTY));
    }

    public static String read(String recording) {
        try {
            return new ClassPathResource("publicdata/" + recording).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static ResponseDefinitionBuilder json(String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(body);
    }

    /** 받은 요청을 받은 순서대로 "{api} {yyyyMMdd}" 형태로 돌려준다. 아는 api가 아니면 "UNKNOWN"이다. */
    public static List<String> 요청() {
        return SERVER.getAllServeEvents()
                .reversed()
                .stream()
                .map(ServeEvent::getRequest)
                .map(request -> 이름(request) + " " + request.queryParameter(BASE_DATE).firstValue())
                .toList();
    }

    private static String 이름(Request request) {
        for (Api api : Api.values()) {
            if (api.matches(request)) {
                return api.name();
            }
        }
        return "UNKNOWN";
    }
}
