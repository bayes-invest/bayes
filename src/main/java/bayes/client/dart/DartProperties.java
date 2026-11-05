package bayes.client.dart;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("client.dart")
public record DartProperties(
        String baseUrl,
        String apiKey,
        Duration connectTimeout,
        Duration readTimeout,
        Retry retry) {

    public record Retry(int maxAttempts, Duration initialInterval, double multiplier) {
    }
}
