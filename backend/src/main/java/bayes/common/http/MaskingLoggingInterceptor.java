package bayes.common.http;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

// 외부 호출을 DEBUG로 남기는 유일한 인터셉터. 인증 값은 SecretMasking으로 가리고 본문은 남기지 않는다 (REQ-BASE-53)
@Slf4j
public class MaskingLoggingInterceptor implements ClientHttpRequestInterceptor {

    private static final long NANOS_PER_MILLI = 1_000_000L;

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (!log.isDebugEnabled()) {
            return execution.execute(request, body);
        }
        String uri = SecretMasking.maskUri(request.getURI());
        long startedAt = System.nanoTime();
        try {
            ClientHttpResponse response = execution.execute(request, body);
            log.debug("http {} {} status={} tookMs={}", request.getMethod(), uri, response.getStatusCode().value(),
                    elapsedMillis(startedAt));
            return response;
        } catch (IOException e) {
            log.debug("http {} {} failed cause={} tookMs={}", request.getMethod(), uri, e.getClass().getSimpleName(),
                    elapsedMillis(startedAt));
            throw e;
        }
    }

    private static long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / NANOS_PER_MILLI;
    }
}
