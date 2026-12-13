package bayes.client.telegram;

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

class TelegramAdminPropertiesTest {

    private static final String BOT_TOKEN = "123456789:TESTTOKENNOTREAL_abc-DEF0123456789xyz";
    private static final String CHAT_ID = "-1001234567890";
    private static final String BASE_URL = "https://api.telegram.org";

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static TelegramAdminProperties 설정(String baseUrl, String botToken, String chatId) {
        return new TelegramAdminProperties(baseUrl, botToken, chatId, Duration.ofSeconds(2), Duration.ofSeconds(3),
                new TelegramAdminProperties.Retry(2, Duration.ofSeconds(2)), Duration.ofMinutes(10),
                Duration.ofMinutes(1));
    }

    private static boolean 유효한가(TelegramAdminProperties properties) {
        return VALIDATOR.validate(properties).isEmpty();
    }

    @Nested
    @DisplayName("문자열로 바꿀 때")
    @Tag("REQ-BASE-53")
    class Masking {

        @Test
        void 봇_토큰이_드러나지_않는다() {
            // when & then
            assertThat(설정(BASE_URL, BOT_TOKEN, CHAT_ID).toString()).doesNotContain(BOT_TOKEN)
                    .doesNotContain("TESTTOKENNOTREAL");
        }

        @Test
        @Tag("REQ-OPS-15")
        void chat_id는_뒤_4자리만_남긴다() {
            // when & then
            assertThat(설정(BASE_URL, BOT_TOKEN, CHAT_ID).toString()).contains("chatId=****7890")
                    .doesNotContain(CHAT_ID);
        }
    }

    @Nested
    @DisplayName("설정 값을 검증할 때")
    @Tag("REQ-BASE-36")
    class Validate {

        @Test
        void 기본_설정은_통과한다() {
            // when & then
            assertThat(유효한가(설정(BASE_URL, BOT_TOKEN, CHAT_ID))).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " "})
        void 봇_토큰이_비어_있으면_실패한다(String botToken) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, botToken, CHAT_ID))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"TESTTOKENNOTREAL_abc-DEF0123456789xyz", "123456789:short",
                "123456789:TESTTOKEN{NOTREAL}abcDEF0123456789xyz", "abc:TESTTOKENNOTREAL_abc-DEF0123456789xyz"})
        void 봇_토큰_형식이_틀리면_실패한다(String botToken) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, botToken, CHAT_ID))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "@bayes_admin", "12a34"})
        void chat_id가_숫자가_아니면_실패한다(String chatId) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, BOT_TOKEN, chatId))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"123456789", "-1001234567890"})
        void 개인과_그룹_chat_id는_통과한다(String chatId) {
            // when & then
            assertThat(유효한가(설정(BASE_URL, BOT_TOKEN, chatId))).isTrue();
        }

        @Test
        void 원격_http_주소면_실패한다() {
            // when & then
            assertThat(유효한가(설정("http://api.telegram.org", BOT_TOKEN, CHAT_ID))).isFalse();
        }

        @Test
        void 로컬호스트_http_주소는_통과한다() {
            // when & then
            assertThat(유효한가(설정("http://localhost:8089", BOT_TOKEN, CHAT_ID))).isTrue();
        }
    }
}
