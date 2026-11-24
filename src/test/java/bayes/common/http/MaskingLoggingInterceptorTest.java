package bayes.common.http;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

@ExtendWith(OutputCaptureExtension.class)
@Tag("REQ-BASE-53")
class MaskingLoggingInterceptorTest {

    private static final String BOT_TOKEN = "123456789:TESTTOKENNOTREAL_abc-DEF0123456789xyz";
    private static final String DART_KEY = "TESTKEYNOTREAL00000000000000000000000000";
    private static final String BODY_SECRET = "chat-id-and-text-not-for-logs";

    private final Logger logger = (Logger) LoggerFactory.getLogger(MaskingLoggingInterceptor.class);
    private final MaskingLoggingInterceptor interceptor = new MaskingLoggingInterceptor();

    private Level previousLevel;

    @BeforeEach
    void DEBUG로_올린다() {
        previousLevel = logger.getLevel();
        logger.setLevel(Level.DEBUG);
    }

    @AfterEach
    void 수준을_되돌린다() {
        logger.setLevel(previousLevel);
    }

    @Test
    void 텔레그램_요청_로그에_토큰과_본문이_없다(CapturedOutput output) throws IOException {
        // given
        MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.POST,
                URI.create("https://api.telegram.org/bot" + BOT_TOKEN + "/sendMessage"));
        ClientHttpRequestExecution execution = (req, body) -> new MockClientHttpResponse(new byte[0], HttpStatus.OK);

        // when
        interceptor.intercept(request, BODY_SECRET.getBytes(StandardCharsets.UTF_8), execution);

        // then
        assertThat(output.getAll()).contains("/bot****/sendMessage")
                .contains("200")
                .doesNotContain(BOT_TOKEN)
                .doesNotContain(BODY_SECRET);
    }

    @Test
    void DART_요청_로그에_인증키가_없다(CapturedOutput output) throws IOException {
        // given
        MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET,
                URI.create("https://opendart.fss.or.kr/api/list.json?crtfc_key=" + DART_KEY + "&page_no=1"));
        ClientHttpRequestExecution execution = (req, body) -> new MockClientHttpResponse(new byte[0], HttpStatus.OK);

        // when
        interceptor.intercept(request, new byte[0], execution);

        // then
        assertThat(output.getAll()).contains("crtfc_key=****").doesNotContain(DART_KEY);
    }

    @Test
    void 연결_실패도_가린_주소로_남기고_예외는_그대로_올린다(CapturedOutput output) {
        // given
        MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.POST,
                URI.create("https://api.telegram.org/bot" + BOT_TOKEN + "/sendMessage"));
        ClientHttpRequestExecution execution = (req, body) -> {
            throw new IOException("connection refused");
        };

        // when
        Throwable thrown = catchThrowable(() -> interceptor.intercept(request, new byte[0], execution));

        // then
        assertThat(thrown).isInstanceOf(IOException.class);
        assertThat(output.getAll()).contains("/bot****/sendMessage").doesNotContain(BOT_TOKEN);
    }
}
