package bayes.client.dart;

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

class DartPropertiesTest {

    private static final String API_KEY = "TESTKEYNOTREAL00000000000000000000000000";
    private static final String BASE_URL = "https://opendart.fss.or.kr";

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private final DartProperties properties = new DartProperties(
            BASE_URL,
            API_KEY,
            Duration.ofSeconds(1),
            Duration.ofSeconds(3),
            new DartProperties.Retry(4, Duration.ofSeconds(2), 2.0));

    private static DartProperties 설정(String baseUrl, String apiKey, int maxAttempts) {
        return new DartProperties(baseUrl, apiKey, Duration.ofSeconds(1), Duration.ofSeconds(3),
                new DartProperties.Retry(maxAttempts, Duration.ofSeconds(2), 2.0));
    }

    private static boolean 유효한가(DartProperties properties) {
        return VALIDATOR.validate(properties).isEmpty();
    }

    @Test
    void 문자열로_바꿔도_인증키가_드러나지_않는다() {
        // when & then
        assertThat(properties.toString()).doesNotContain(API_KEY);
    }

    @Test
    void 문자열에는_인증키를_뺀_설정은_남는다() {
        // when & then
        assertThat(properties.toString()).contains("https://opendart.fss.or.kr").contains("PT3S");
    }

    @Nested
    @DisplayName("설정 값을 검증할 때")
    @Tag("REQ-BASE-36")
    class Validate {

        @Test
        void 기본_설정은_통과한다() {
            // when & then
            assertThat(유효한가(properties)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " "})
        void 인증키가_비어_있으면_실패한다(String apiKey) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, apiKey, 4))).isFalse();
        }

        @Test
        void 인증키가_없으면_실패한다() {
            // when & then
            assertThat(유효한가(설정(BASE_URL, null, 4))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"TESTKEYNOTREAL000000000000000000000000", "TESTKEYNOTREAL00000000000000000000000000X",
                "TESTKEY{NOTREAL}000000000000000000000000", "TESTKEY-NOTREAL-00000000000000000000000"})
        void 인증키가_영숫자_40자리가_아니면_실패한다(String apiKey) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, apiKey, 4))).isFalse();
        }

        @Test
        void 원격_http_주소면_실패한다() {
            // when & then
            assertThat(유효한가(설정("http://opendart.fss.or.kr", API_KEY, 4))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"http://localhost:8089", "http://127.0.0.1:8089"})
        void 로컬호스트_http_주소는_통과한다(String baseUrl) {
            // when & then
            assertThat(유효한가(설정(baseUrl, API_KEY, 4))).isTrue();
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 6})
        void 호출_횟수가_1회_미만이거나_5회를_넘으면_실패한다(int maxAttempts) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, API_KEY, maxAttempts))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 5})
        void 호출_횟수가_1회에서_5회_사이면_통과한다(int maxAttempts) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, API_KEY, maxAttempts))).isTrue();
        }
    }
}
