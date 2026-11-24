package bayes.client.telegram;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;
import java.util.Set;
import java.util.regex.Pattern;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

// 관리자 전용 봇. 서비스 봇과 설정 이름, 환경변수, 토큰을 나눈다 (REQ-OPS-10)
@Validated
@ConfigurationProperties("client.telegram.admin")
public record TelegramAdminProperties(
        @NotBlank String baseUrl,
        @NotBlank String botToken,
        @NotBlank String chatId,
        @NotNull @DurationMin(millis = 1) Duration connectTimeout,
        @NotNull @DurationMin(millis = 1) Duration readTimeout,
        @NotNull @Valid Retry retry,
        @NotNull @DurationMin(seconds = 1) Duration dedupWindow,
        @NotNull @DurationMin(seconds = 1) Duration failureCooldown) {

    private static final String MASKED = "****";
    private static final String HTTPS = "https";
    private static final String HTTP = "http";
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");
    private static final Pattern BOT_TOKEN_FORMAT = Pattern.compile("[0-9]{1,20}:[A-Za-z0-9_-]{30,}");
    private static final Pattern CHAT_ID_FORMAT = Pattern.compile("-?[0-9]{1,20}");
    private static final int CHAT_ID_VISIBLE_DIGITS = 4;

    // 필드에 @Pattern을 붙이면 기동 실패 리포트에 잘못된 값이 그대로 찍힌다. 이 메서드들은 false만 남긴다
    @AssertTrue(message = "봇 토큰은 '숫자:영숫자_-' 형식이다")
    public boolean isBotTokenWellFormed() {
        return botToken == null || botToken.isBlank() || BOT_TOKEN_FORMAT.matcher(botToken).matches();
    }

    @AssertTrue(message = "chat_id는 숫자다 (그룹은 음수)")
    public boolean isChatIdWellFormed() {
        return chatId == null || chatId.isBlank() || CHAT_ID_FORMAT.matcher(chatId).matches();
    }

    @AssertTrue(message = "봇 토큰이 URL 경로에 실리므로 https만 허용한다 (로컬호스트는 http 허용)")
    public boolean isBaseUrlSecure() {
        if (baseUrl == null || baseUrl.isBlank()) {
            return true;
        }
        try {
            URI uri = URI.create(baseUrl);
            if (HTTPS.equalsIgnoreCase(uri.getScheme())) {
                return true;
            }
            return HTTP.equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && LOOPBACK_HOSTS.contains(uri.getHost().toLowerCase());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @Override
    public String toString() {
        return "TelegramAdminProperties[baseUrl=" + baseUrl + ", botToken=" + MASKED + ", chatId=" + maskedChatId()
                + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout + ", retry=" + retry
                + ", dedupWindow=" + dedupWindow + ", failureCooldown=" + failureCooldown + "]";
    }

    // REQ-OPS-15. chat_id는 뒤 4자리만 남긴다
    private String maskedChatId() {
        if (chatId == null || chatId.length() <= CHAT_ID_VISIBLE_DIGITS) {
            return MASKED;
        }
        return MASKED + chatId.substring(chatId.length() - CHAT_ID_VISIBLE_DIGITS);
    }

    public record Retry(
            @Min(1) @Max(3) int maxAttempts,
            @NotNull @DurationMin(millis = 1) Duration interval) {
    }
}
