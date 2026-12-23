package bayes.app.server;

import bayes.client.dart.DartClientConfiguration;
import bayes.client.telegram.LoggingAdminAlert;
import bayes.client.telegram.TelegramClientConfiguration;
import bayes.persistence.PersistenceConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = {"bayes.app.server", "bayes.module.collector", "bayes.module.classifier",
        "bayes.module.web"})
@Import({PersistenceConfiguration.class, DartClientConfiguration.class, TelegramClientConfiguration.class,
        LoggingAdminAlert.class})
public class ServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServerApplication.class, args);
    }
}
