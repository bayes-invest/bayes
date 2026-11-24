package bayes.client.krx;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import static org.assertj.core.api.Assertions.assertThat;

class KrxPropertiesTest {

    private static final String API_KEY = "TESTKRXKEYNOTREAL00000000000000000000000";
    private static final String BASE_URL = "https://data-dbg.krx.co.kr";

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static KrxProperties 설정(String baseUrl, String apiKey, int dailyLimit) {
        return new KrxProperties(baseUrl, apiKey, Duration.ofSeconds(3), Duration.ofSeconds(30),
                new KrxProperties.Retry(4, Duration.ofSeconds(2), 2.0),
                new KrxProperties.RateLimit(2, Duration.ofSeconds(1), Duration.ofSeconds(10)),
                dailyLimit);
    }

    private static boolean 유효한가(KrxProperties properties) {
        return VALIDATOR.validate(properties).isEmpty();
    }

    @Test
    @Tag("REQ-BASE-53")
    void 문자열로_바꿔도_인증키가_드러나지_않는다() {
        // when & then
        assertThat(설정(BASE_URL, API_KEY, 9000).toString()).doesNotContain(API_KEY).contains(BASE_URL);
    }

    @Nested
    @DisplayName("설정 값을 검증할 때")
    @Tag("REQ-BASE-53")
    class Validate {

        @Test
        void 기본_설정은_통과한다() {
            // when & then
            assertThat(유효한가(설정(BASE_URL, API_KEY, 9000))).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " "})
        void 인증키가_비어_있으면_실패한다(String apiKey) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, apiKey, 9000))).isFalse();
        }

        @Test
        void 원격_http_주소는_실패한다() {
            // when & then
            assertThat(유효한가(설정("http://data-dbg.krx.co.kr", API_KEY, 9000))).isFalse();
        }

        @Test
        void 로컬호스트_http_주소는_통과한다() {
            // when & then
            assertThat(유효한가(설정("http://localhost:8089", API_KEY, 9000))).isTrue();
        }
    }

    @Nested
    @DisplayName("하루 호출 상한을 검증할 때")
    @Tag("REQ-STAT-38")
    class DailyLimit {

        @Test
        void 상한이_0이면_실패한다() {
            // when & then
            assertThat(유효한가(설정(BASE_URL, API_KEY, 0))).isFalse();
        }

        @Test
        void 상한이_1이면_통과한다() {
            // when & then
            assertThat(유효한가(설정(BASE_URL, API_KEY, 1))).isTrue();
        }
    }
}
