package bayes.common.http;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-BASE-53")
class SecretMaskingTest {

    private static final String DART_KEY = "TESTKEYNOTREAL00000000000000000000000000";
    private static final String KRX_KEY = "TESTKRXKEYNOTREAL00000000000000000000000";
    private static final String PUBLIC_DATA_KEY = "TESTPUBLICDATA%2BNOT%2FREAL0000000000%3D%3D";
    private static final String PUBLIC_DATA_URL = "https://apis.data.go.kr/1160100/GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3";
    private static final String BOT_TOKEN = "123456789:TESTTOKENNOTREAL_abc-DEF0123456789xyz";
    private static final String MASKED = "****";

    @Nested
    @DisplayName("DART 인증키를 가릴 때")
    class DartKey {

        @Test
        void 쿼리_맨_앞의_crtfc_key_값을_가리고_다른_쿼리는_그대로_둔다() {
            // given
            URI uri = URI.create("https://opendart.fss.or.kr/api/list.json?crtfc_key=" + DART_KEY
                    + "&bgn_de=20261124&page_no=1");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo(
                    "https://opendart.fss.or.kr/api/list.json?crtfc_key=" + MASKED + "&bgn_de=20261124&page_no=1");
        }

        @Test
        void 쿼리_중간의_crtfc_key_값을_가린다() {
            // given
            URI uri = URI.create("https://opendart.fss.or.kr/api/list.json?bgn_de=20261124&crtfc_key=" + DART_KEY
                    + "&page_no=1");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo(
                    "https://opendart.fss.or.kr/api/list.json?bgn_de=20261124&crtfc_key=" + MASKED + "&page_no=1");
        }

        @Test
        void 쿼리_끝의_crtfc_key_값을_가린다() {
            // given
            URI uri = URI.create("https://opendart.fss.or.kr/api/list.json?bgn_de=20261124&crtfc_key=" + DART_KEY);

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo(
                    "https://opendart.fss.or.kr/api/list.json?bgn_de=20261124&crtfc_key=" + MASKED);
        }

        @Test
        void 대소문자가_달라도_인증키를_가린다() {
            // given
            URI uri = URI.create("https://opendart.fss.or.kr/api/list.json?CRTFC_KEY=" + DART_KEY + "&page_no=1");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo("https://opendart.fss.or.kr/api/list.json?CRTFC_KEY=" + MASKED + "&page_no=1");
        }

        @Test
        void 인증키가_없는_쿼리는_그대로_둔다() {
            // given
            URI uri = URI.create("https://opendart.fss.or.kr/api/list.json?bgn_de=20261124&page_no=1");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo("https://opendart.fss.or.kr/api/list.json?bgn_de=20261124&page_no=1");
        }
    }

    @Nested
    @DisplayName("텔레그램 봇 토큰을 가릴 때")
    class BotToken {

        @Test
        void 경로의_bot_뒤_토큰을_가린다() {
            // given
            URI uri = URI.create("https://api.telegram.org/bot" + BOT_TOKEN + "/sendMessage");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo("https://api.telegram.org/bot" + MASKED + "/sendMessage");
        }

        @Test
        void 게이트웨이_경로_접두가_붙어도_토큰을_가린다() {
            // given
            URI uri = URI.create("https://gateway.example/telegram/bot" + BOT_TOKEN + "/sendMessage");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo("https://gateway.example/telegram/bot" + MASKED + "/sendMessage");
        }

        @Test
        void 콜론이_인코딩된_토큰도_가린다() {
            // given
            URI uri = URI.create(
                    "https://api.telegram.org/bot123456789%3ATESTTOKENNOTREAL_abc-DEF0123456789xyz/sendMessage");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo("https://api.telegram.org/bot" + MASKED + "/sendMessage");
        }

        @Test
        void bot으로_시작하지_않는_경로는_그대로_둔다() {
            // given
            URI uri = URI.create("https://api.telegram.org/file/sendMessage");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo("https://api.telegram.org/file/sendMessage");
        }
    }

    @Nested
    @DisplayName("KRX 인증키가 쿼리에 실렸을 때")
    class KrxKeyQuery {

        @Test
        void 쿼리_맨_앞의_AUTH_KEY_값을_가리고_다른_쿼리는_그대로_둔다() {
            // given
            URI uri = URI.create("https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?AUTH_KEY=" + KRX_KEY
                    + "&basDd=20250102");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo(
                    "https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?AUTH_KEY=" + MASKED + "&basDd=20250102");
        }

        @Test
        void 쿼리_끝의_AUTH_KEY_값을_가린다() {
            // given
            URI uri = URI.create("https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?basDd=20250102&AUTH_KEY="
                    + KRX_KEY);

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo(
                    "https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?basDd=20250102&AUTH_KEY=" + MASKED);
        }

        @Test
        void 대소문자가_달라도_AUTH_KEY_값을_가린다() {
            // given
            URI uri = URI.create("https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?basDd=20250102&auth_Key="
                    + KRX_KEY + "&x=1");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo(
                    "https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?basDd=20250102&auth_Key=" + MASKED + "&x=1");
        }

        @Test
        void 이름이_AUTH_KEY로_시작할_뿐인_다른_쿼리는_그대로_둔다() {
            // given
            URI uri = URI.create("https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?AUTH_KEYS=abc&basDd=20250102");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo("https://data-dbg.krx.co.kr/svc/apis/sto/stk_bydd_trd?AUTH_KEYS=abc&basDd=20250102");
        }

        @Test
        void DART_인증키와_함께_있어도_둘_다_가린다() {
            // given
            URI uri = URI.create("https://gateway.example/api?crtfc_key=" + DART_KEY + "&AUTH_KEY=" + KRX_KEY);

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo("https://gateway.example/api?crtfc_key=" + MASKED + "&AUTH_KEY=" + MASKED);
        }
    }

    @Nested
    @DisplayName("공공데이터포털 인증키를 가릴 때")
    class PublicDataKey {

        @Test
        void 쿼리_맨_앞의_serviceKey_값을_인코딩된_문자까지_가리고_다른_쿼리는_그대로_둔다() {
            // given
            URI uri = URI.create(PUBLIC_DATA_URL + "?serviceKey=" + PUBLIC_DATA_KEY + "&basDt=20250102");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo(PUBLIC_DATA_URL + "?serviceKey=" + MASKED + "&basDt=20250102");
        }

        @Test
        void 쿼리_중간의_serviceKey_값을_가린다() {
            // given
            URI uri = URI.create(
                    PUBLIC_DATA_URL + "?basDt=20250102&serviceKey=" + PUBLIC_DATA_KEY + "&resultType=json");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo(PUBLIC_DATA_URL + "?basDt=20250102&serviceKey=" + MASKED + "&resultType=json");
        }

        @Test
        void 쿼리_끝의_serviceKey_값을_가린다() {
            // given
            URI uri = URI.create(PUBLIC_DATA_URL + "?basDt=20250102&serviceKey=" + PUBLIC_DATA_KEY);

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo(PUBLIC_DATA_URL + "?basDt=20250102&serviceKey=" + MASKED);
        }

        @Test
        void 인코딩되지_않은_값도_끝까지_가린다() {
            // given
            URI uri = URI.create(PUBLIC_DATA_URL + "?serviceKey=TESTPUBLICDATA+NOT/REAL==&basDt=20250102");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo(PUBLIC_DATA_URL + "?serviceKey=" + MASKED + "&basDt=20250102");
        }

        @ParameterizedTest
        @ValueSource(strings = {"ServiceKey", "servicekey", "SERVICEKEY"})
        void 대소문자가_달라도_serviceKey_값을_가린다(String name) {
            // given
            URI uri = URI.create(PUBLIC_DATA_URL + "?" + name + "=" + PUBLIC_DATA_KEY + "&basDt=20250102");

            // when & then
            assertThat(SecretMasking.maskUri(uri))
                    .isEqualTo(PUBLIC_DATA_URL + "?" + name + "=" + MASKED + "&basDt=20250102");
        }

        @Test
        void 이름이_serviceKey로_시작할_뿐인_다른_쿼리는_그대로_둔다() {
            // given
            URI uri = URI.create(PUBLIC_DATA_URL + "?serviceKeys=abc&basDt=20250102");

            // when & then
            assertThat(SecretMasking.maskUri(uri)).isEqualTo(PUBLIC_DATA_URL + "?serviceKeys=abc&basDt=20250102");
        }
    }

    @Nested
    @DisplayName("요청 헤더의 인증 값을 가릴 때")
    class Headers {

        @ParameterizedTest
        @ValueSource(strings = {"AUTH_KEY", "auth_key", "Auth_Key", "Authorization", "authorization"})
        void 인증_헤더는_대소문자와_관계없이_가린다(String name) {
            // given
            HttpHeaders headers = new HttpHeaders();
            headers.add(name, "secret-value-not-real");

            // when
            HttpHeaders masked = SecretMasking.maskHeaders(headers);

            // then
            assertThat(masked.getFirst(name)).isEqualTo(MASKED);
        }

        @Test
        void 인증_헤더가_아닌_값은_그대로_두고_원본은_바꾸지_않는다() {
            // given
            HttpHeaders headers = new HttpHeaders();
            headers.add("Content-Type", "application/json");
            headers.add("Accept", "application/json");
            headers.add("AUTH_KEY", KRX_KEY);

            // when
            HttpHeaders masked = SecretMasking.maskHeaders(headers);

            // then
            assertSoftly(s -> {
                s.assertThat(masked.getFirst("Content-Type")).isEqualTo("application/json");
                s.assertThat(masked.getFirst("Accept")).isEqualTo("application/json");
                s.assertThat(masked.getFirst("AUTH_KEY")).isEqualTo(MASKED);
                s.assertThat(headers.getFirst("AUTH_KEY")).isEqualTo(KRX_KEY);
            });
        }
    }
}
