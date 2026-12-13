package bayes.client.telegram;

import bayes.common.error.ExternalSourceException;
import bayes.common.http.MaskingLoggingInterceptor;
import bayes.domain.notify.port.AdminAlert;
import bayes.domain.notify.port.AlertThrottle;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;

// provider=logging이면 이 설정 전체가 빠져 토큰 없이 기동한다 (PLAN-34 D4)
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bayes.admin-alert.provider", havingValue = "telegram", matchIfMissing = true)
@EnableConfigurationProperties(TelegramAdminProperties.class)
public class TelegramClientConfiguration {

    private static final String RETRY_NAME = "telegram-admin";

    @Bean
    public AdminAlert telegramAdminAlert(AlertThrottle throttle, TelegramAdminProperties properties) {
        TelegramAdminSender sender = new TelegramAdminSender(restClient(properties), retry(properties.retry()),
                properties);
        return new TelegramAdminAlert(sender, throttle, properties.dedupWindow(), properties.failureCooldown());
    }

    static RestClient restClient(TelegramAdminProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .requestInterceptor(new MaskingLoggingInterceptor())
                .build();
    }

    static Retry retry(TelegramAdminProperties.Retry retry) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(retry.maxAttempts())
                .intervalFunction(IntervalFunction.of(retry.interval()))
                .retryOnException(TelegramClientConfiguration::isRetryableNow)
                .build();
        return Retry.of(RETRY_NAME, config);
    }

    // REQ-BASE-21: 타임아웃, 5xx, 연결 실패는 다시 시도한다. 429는 retry_after를 기다리지 않고 끝낸다 (PLAN-34 D2)
    private static boolean isRetryableNow(Throwable e) {
        return e instanceof ExternalSourceException ese && ese.isRetryable()
                && ese.getErrorCode() != EXTERNAL_RATE_LIMITED;
    }
}
