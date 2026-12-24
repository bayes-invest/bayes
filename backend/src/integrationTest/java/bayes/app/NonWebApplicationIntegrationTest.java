package bayes.app;

import bayes.TestcontainersConfig;
import bayes.app.batch.BatchApplication;
import bayes.app.sender.SenderApplication;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-ARCH-21")
class NonWebApplicationIntegrationTest {

    private static ConfigurableApplicationContext start(SpringApplication.Augmented app) {
        return app.with(TestcontainersConfig.class).run("--spring.profiles.active=test").getApplicationContext();
    }

    @Test
    void 배치_앱은_웹_서버를_띄우지_않는다() {
        // when & then
        try (ConfigurableApplicationContext context = start(SpringApplication.from(BatchApplication::main))) {
            assertThat(context).isNotInstanceOf(WebApplicationContext.class);
        }
    }

    @Test
    void 발송_앱은_웹_서버를_띄우지_않는다() {
        // when & then
        try (ConfigurableApplicationContext context = start(SpringApplication.from(SenderApplication::main))) {
            assertThat(context).isNotInstanceOf(WebApplicationContext.class);
        }
    }
}
