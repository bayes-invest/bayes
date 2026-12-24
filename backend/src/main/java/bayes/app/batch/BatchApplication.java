package bayes.app.batch;

import bayes.client.dart.DartClientConfiguration;
import bayes.client.publicdata.PublicDataClientConfiguration;
import bayes.client.telegram.LoggingAdminAlert;
import bayes.client.telegram.TelegramClientConfiguration;
import bayes.persistence.PersistenceConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = "bayes.app.batch")
@Import({PersistenceConfiguration.class, DartClientConfiguration.class, PublicDataClientConfiguration.class,
        TelegramClientConfiguration.class,
        LoggingAdminAlert.class})
public class BatchApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(BatchApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.run(args);
    }
}
