package bayes.client.publicdata;

import bayes.common.error.ExternalSourceException;
import bayes.common.http.MaskingLoggingInterceptor;
import bayes.domain.market.port.CallQuota;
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
import java.time.Clock;

@Configuration
@EnableConfigurationProperties(PublicDataProperties.class)
public class PublicDataClientConfiguration {

    private static final String RESILIENCE_NAME = "public-data";

    @Bean
    PublicDataCaller publicDataCaller(PublicDataProperties properties, CallQuota callQuota, Clock clock) {
        return new PublicDataCaller(restClient(properties), retry(properties.retry()),
                rateLimiter(properties.rateLimit()), callQuota, clock, properties);
    }

    @Bean
    public PublicDataMarketDataSource publicDataMarketDataSource(PublicDataCaller caller) {
        return new PublicDataMarketDataSource(caller);
    }

    @Bean
    public PublicDataHolidaySource publicDataHolidaySource(PublicDataCaller caller) {
        return new PublicDataHolidaySource(caller);
    }

    static RestClient restClient(PublicDataProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .requestInterceptor(new MaskingLoggingInterceptor())
                .build();
    }

    static Retry retry(PublicDataProperties.Retry retry) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(retry.maxAttempts())
                .intervalFunction(
                        IntervalFunction.ofExponentialBackoff(retry.initialInterval(), retry.multiplier()))
                .retryOnException(PublicDataClientConfiguration::isTransportFailure)
                .build();
        return Retry.of(RESILIENCE_NAME, config);
    }

    private static boolean isTransportFailure(Throwable e) {
        return e instanceof ExternalSourceException ese && ese.isRetryable() && ese.getExternalStatus().isEmpty();
    }

    static RateLimiter rateLimiter(PublicDataProperties.RateLimit rateLimit) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(rateLimit.limitForPeriod())
                .limitRefreshPeriod(rateLimit.refreshPeriod())
                .timeoutDuration(rateLimit.timeout())
                .build();
        return RateLimiter.of(RESILIENCE_NAME, config);
    }
}
