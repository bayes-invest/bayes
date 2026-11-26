package bayes.app.batch;

import bayes.client.dart.DartClientConfiguration;
import bayes.client.krx.KrxClientConfiguration;
import bayes.client.telegram.LoggingAdminAlert;
import bayes.client.telegram.TelegramClientConfiguration;
import bayes.persistence.PersistenceConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = "bayes.app.batch")
@Import({PersistenceConfiguration.class, DartClientConfiguration.class, KrxClientConfiguration.class,
        TelegramClientConfiguration.class,
        LoggingAdminAlert.class})
public class BatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(BatchApplication.class, args);
    }
}
