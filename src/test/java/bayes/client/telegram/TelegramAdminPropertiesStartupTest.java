package bayes.client.telegram;

import bayes.domain.notify.port.AdminAlert;
import bayes.domain.notify.port.AlertThrottle;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

// 실제 기동으로 구현 선택(PLAN-34 D4)과, 잘못된 토큰이 실패 리포트에 남지 않는지 확인한다
@ExtendWith(OutputCaptureExtension.class)
@Tag("REQ-BASE-36")
class TelegramAdminPropertiesStartupTest {

    // 진짜 토큰에서 한 글자가 틀린 경우를 흉내 낸 값 (콜론 대신 세미콜론)
    private static final String MALFORMED_TOKEN = "123456789;MALFORMEDTOKEN_abc-DEF0123456789xyz";

    private static final String[] VALID_SETTINGS = {
            "client.telegram.admin.base-url=https://api.telegram.org",
            "client.telegram.admin.bot-token=123456789:TESTTOKENNOTREAL_abc-DEF0123456789xyz",
            "client.telegram.admin.chat-id=-1001234567890",
            "client.telegram.admin.connect-timeout=2s",
            "client.telegram.admin.read-timeout=3s",
            "client.telegram.admin.retry.max-attempts=2",
            "client.telegram.admin.retry.interval=2s",
            "client.telegram.admin.dedup-window=10m",
            "client.telegram.admin.failure-cooldown=1m"};

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TelegramWithThrottle.class);

    @Configuration(proxyBeanMethods = false)
    @Import(TelegramClientConfiguration.class)
    static class TelegramWithThrottle {

        @Bean
        AlertThrottle alertThrottle() {
            return new AlertThrottle() {

                @Override
                public boolean tryAcquire(String title, Duration window) {
                    return true;
                }

                @Override
                public void holdFor(String title, Duration duration) {
                }
            };
        }
    }

    @Test
    void provider가_없으면_텔레그램_구현을_쓴다() {
        runner.withPropertyValues(VALID_SETTINGS).run(context -> {
            // then
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(AdminAlert.class)).isInstanceOf(TelegramAdminAlert.class);
        });
    }

    @Test
    void provider가_telegram이고_토큰이_없으면_기동이_실패한다() {
        runner.withPropertyValues("bayes.admin-alert.provider=telegram",
                "client.telegram.admin.base-url=https://api.telegram.org",
                "client.telegram.admin.chat-id=-1001234567890",
                "client.telegram.admin.connect-timeout=2s",
                "client.telegram.admin.read-timeout=3s",
                "client.telegram.admin.retry.max-attempts=2",
                "client.telegram.admin.retry.interval=2s",
                "client.telegram.admin.dedup-window=10m",
                "client.telegram.admin.failure-cooldown=1m")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void provider가_logging이면_토큰_없이_기동하고_텔레그램_구현을_만들지_않는다() {
        runner.withPropertyValues("bayes.admin-alert.provider=logging").run(context -> {
            // then
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(TelegramAdminAlert.class);
            assertThat(context).doesNotHaveBean(TelegramAdminProperties.class);
        });
    }

    @Test
    @Tag("REQ-BASE-53")
    void 형식이_틀린_토큰으로는_기동하지_않고_토큰_값을_어디에도_남기지_않는다(CapturedOutput output) {
        // given
        SpringApplication app = new SpringApplication(TelegramWithThrottle.class);
        app.setWebApplicationType(WebApplicationType.NONE);

        // when
        Throwable failure = catchThrowable(() -> app.run(
                "--spring.config.location=optional:classpath:/none/",
                "--client.telegram.admin.base-url=https://api.telegram.org",
                "--client.telegram.admin.bot-token=" + MALFORMED_TOKEN,
                "--client.telegram.admin.chat-id=-1001234567890",
                "--client.telegram.admin.connect-timeout=2s",
                "--client.telegram.admin.read-timeout=3s",
                "--client.telegram.admin.retry.max-attempts=2",
                "--client.telegram.admin.retry.interval=2s",
                "--client.telegram.admin.dedup-window=10m",
                "--client.telegram.admin.failure-cooldown=1m"));

        // then
        assertThat(failure).isNotNull();
        assertThat(messageChain(failure)).doesNotContain(MALFORMED_TOKEN);
        assertThat(output.getAll()).contains("botTokenWellFormed").doesNotContain(MALFORMED_TOKEN);
    }

    private static String messageChain(Throwable failure) {
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            messages.append(cause.getMessage()).append('\n');
        }
        return messages.toString();
    }
}
