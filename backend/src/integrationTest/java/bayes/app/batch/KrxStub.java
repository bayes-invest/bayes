package bayes.app.batch;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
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
 * 배치 통합 테스트의 KRX Open API 자리. JVM에서 한 번만 띄워 캐시된 컨텍스트들이 같은 주소를 본다. 녹화하지 않은 요청은 비거래일 응답(200, 빈 OutBlock_1,
 * src/test/resources/krx/README.md)을 받는다.
 */
public final class KrxStub {

    public static final String KOSPI_DAILY = "sto/stk_bydd_trd";
    public static final String KOSDAQ_DAILY = "sto/ksq_bydd_trd";
    public static final String KONEX_DAILY = "sto/knx_bydd_trd";
    public static final String KOSPI_BASE_INFO = "sto/stk_isu_base_info";
    public static final String KOSDAQ_BASE_INFO = "sto/ksq_isu_base_info";
    public static final String KOSPI_INDEX = "idx/kospi_dd_trd";
    public static final String KOSDAQ_INDEX = "idx/kosdaq_dd_trd";

    private static final String API_PREFIX = "/svc/apis/";
    private static final String EMPTY = "{\"OutBlock_1\":[]}";

    private static final WireMockServer SERVER = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        SERVER.start();
    }

    private KrxStub() {
    }

    public static String baseUrl() {
        return SERVER.baseUrl();
    }

    /** 스텁과 요청 기록을 지우고, 모든 요청에 빈 응답을 준다. */
    public static void reset() {
        SERVER.resetAll();
        SERVER.stubFor(get(anyUrl()).atPriority(10).willReturn(json(EMPTY)));
    }

    /** api의 basDd 요청에 src/test/resources/krx/{recording}을 준다. */
    public static void 녹화(String api, String basDd, String recording) {
        응답(api, basDd, json(read(recording)));
    }

    public static void 응답(String api, String basDd, ResponseDefinitionBuilder response) {
        SERVER.stubFor(get(urlPathEqualTo(API_PREFIX + api)).atPriority(1)
                .withQueryParam("basDd", equalTo(basDd))
                .willReturn(response));
    }

    public static String read(String recording) {
        try {
            return new ClassPathResource("krx/" + recording).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static ResponseDefinitionBuilder json(String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(body);
    }

    /** 받은 요청을 받은 순서대로 "{api}?basDd={yyyyMMdd}" 형태로 돌려준다. */
    public static List<String> 요청() {
        return SERVER.getAllServeEvents()
                .reversed()
                .stream()
                .map(ServeEvent::getRequest)
                .map(request -> request.getUrl().substring(API_PREFIX.length()))
                .toList();
    }
}
