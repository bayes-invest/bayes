package bayes.client.dart;

import bayes.common.error.ExternalSourceException;
import bayes.common.http.MaskingLoggingInterceptor;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

@Configuration
@EnableConfigurationProperties({DartProperties.class, DartDocumentProperties.class})
public class DartClientConfiguration {

    private static final String RETRY_NAME = "dart";
    private static final String DOCUMENT_LIMITER_NAME = "dart-document";

    @Bean
    public DartDisclosureSource dartDisclosureSource(DartProperties properties) {
        return new DartDisclosureSource(restClient(properties), retry(properties.retry()), properties);
    }

    @Bean
    public DartDocumentSource dartDocumentSource(DartProperties properties, DartDocumentProperties documentProperties) {
        return new DartDocumentSource(restClient(properties), retry(properties.retry()),
                rateLimiter(documentProperties), properties, documentProperties);
    }

    static RestClient restClient(DartProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .requestInterceptor(new MaskingLoggingInterceptor())
                .build();
    }

    static Retry retry(DartProperties.Retry retry) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(retry.maxAttempts())
                .intervalFunction(
                        IntervalFunction.ofExponentialBackoff(retry.initialInterval(), retry.multiplier()))
                .retryOnException(DartClientConfiguration::isTransportFailure)
                .build();
        return Retry.of(RETRY_NAME, config);
    }

    static RateLimiter rateLimiter(DartDocumentProperties properties) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(properties.limitForPeriod())
                .limitRefreshPeriod(properties.refreshPeriod())
                .timeoutDuration(properties.timeout())
                .build();
        return RateLimiter.of(DOCUMENT_LIMITER_NAME, config);
    }

    private static boolean isTransportFailure(Throwable e) {
        return e instanceof ExternalSourceException ese && ese.isRetryable() && ese.getExternalStatus().isEmpty();
    }
}
