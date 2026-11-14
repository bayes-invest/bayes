package bayes.client.dart;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;
import java.util.Set;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Validated
@ConfigurationProperties("client.dart")
public record DartProperties(
        @NotBlank String baseUrl,
        @NotBlank @Pattern(regexp = "[0-9A-Za-z]{40}", message = "OpenDART 인증키는 영숫자 40자리다") String apiKey,
        @NotNull @DurationMin(millis = 1) Duration connectTimeout,
        @NotNull @DurationMin(millis = 1) Duration readTimeout,
        @NotNull @Valid Retry retry) {

    private static final String MASKED = "****";
    private static final String HTTPS = "https";
    private static final String HTTP = "http";
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");

    @AssertTrue(message = "인증키가 쿼리에 실리므로 https만 허용한다 (로컬호스트는 http 허용)")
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
        return "DartProperties[baseUrl=" + baseUrl + ", apiKey=" + MASKED + ", connectTimeout=" + connectTimeout
                + ", readTimeout=" + readTimeout + ", retry=" + retry + "]";
    }

    public record Retry(
            @Min(1) @Max(5) int maxAttempts,
            @NotNull @DurationMin(millis = 1) Duration initialInterval,
            @DecimalMin("1.0") double multiplier) {
    }
}
