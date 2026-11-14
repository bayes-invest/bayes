package bayes.client.dart;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

// 잘못된 인증키로 기동이 실패할 때, 실패 리포트와 예외 메시지에 키 값이 남지 않는지 실제 기동으로 확인한다
@ExtendWith(OutputCaptureExtension.class)
@Tag("REQ-BASE-36")
@Tag("REQ-BASE-53")
class DartPropertiesStartupTest {

    // 진짜 키에서 한 글자가 틀린 경우를 흉내 낸 41자리 값
    private static final String MALFORMED_KEY = "MALFORMEDKEY0123456789abcdef0123456789-X";

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(DartProperties.class)
    static class DartOnly {
    }

    @Test
    void 형식이_틀린_인증키로는_기동하지_않고_키_값을_어디에도_남기지_않는다(CapturedOutput output) {
        // given
        SpringApplication app = new SpringApplication(DartOnly.class);
        app.setWebApplicationType(WebApplicationType.NONE);

        // when
        Throwable failure = catchThrowable(() -> app.run(
                "--spring.config.location=optional:classpath:/none/",
                "--client.dart.api-key=" + MALFORMED_KEY,
                "--client.dart.base-url=https://opendart.fss.or.kr",
                "--client.dart.connect-timeout=1s",
                "--client.dart.read-timeout=1s",
                "--client.dart.retry.max-attempts=4",
                "--client.dart.retry.initial-interval=1s",
                "--client.dart.retry.multiplier=2"));

        // then
        assertThat(failure).isNotNull();
        assertThat(messageChain(failure)).doesNotContain(MALFORMED_KEY);
        assertThat(output.getAll()).contains("apiKeyWellFormed").doesNotContain(MALFORMED_KEY);
    }

    private static String messageChain(Throwable failure) {
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            messages.append(cause.getMessage()).append('\n');
        }
        return messages.toString();
    }
}
