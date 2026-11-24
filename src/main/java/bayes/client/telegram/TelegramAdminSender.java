package bayes.client.telegram;

import bayes.client.telegram.dto.SendMessageRequest;
import bayes.client.telegram.dto.TelegramResponse;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import io.github.resilience4j.retry.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;
import org.springframework.web.client.RestClientException;

import java.io.IOException;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

// Spring 예외 메시지에는 토큰이 든 요청 URL이 담긴다. 원인 예외를 잇지 않고 클래스 이름만 남긴다.
// 토큰을 URI 변수로 넘기면 ':'가 %3A로 인코딩된다. 문서 형식(/bot<token>/METHOD) 그대로 경로에 넣는다
@RequiredArgsConstructor
public class TelegramAdminSender {

    private static final String BOT_PATH_PREFIX = "/bot";

    private static final String SEND_MESSAGE_PATH = "/sendMessage";

    private final RestClient restClient;
    private final Retry retry;
    private final TelegramAdminProperties properties;

    public void send(String text) {
        retry.executeRunnable(() -> post(text));
    }

    private void post(String text) {
        try {
            restClient.post()
                    .uri(BOT_PATH_PREFIX + properties.botToken() + SEND_MESSAGE_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new SendMessageRequest(properties.chatId(), text))
                    .exchange((request, response) -> {
                        requireOk(response);
                        return null;
                    });
        } catch (ResourceAccessException e) {
            throw transportFailure(EXTERNAL_UNAVAILABLE, true, e.getClass().getSimpleName());
        } catch (RestClientException e) {
            throw transportFailure(EXTERNAL_BAD_RESPONSE, false, e.getClass().getSimpleName());
        }
    }

    private static void requireOk(ConvertibleClientHttpResponse response) throws IOException {
        int status = response.getStatusCode().value();
        TelegramResponse body = readBody(response);
        if (response.getStatusCode().is2xxSuccessful() && body != null && Boolean.TRUE.equals(body.ok())) {
            return;
        }
        throw TelegramErrorTranslator.translate(status, body);
    }

    // 오류 응답의 본문이 JSON이 아니면 HTTP 상태만으로 판단한다
    private static TelegramResponse readBody(ConvertibleClientHttpResponse response) {
        try {
            return response.bodyTo(TelegramResponse.class);
        } catch (RestClientException e) {
            return null;
        }
    }

    private static ExternalSourceException transportFailure(ErrorCode errorCode, boolean retryable, String detail) {
        return new ExternalSourceException(errorCode, ExternalSource.TELEGRAM, retryable, null, null, detail);
    }
}
