package bayes.app.server;

import bayes.client.dart.DartClientConfiguration;
import bayes.persistence.PersistenceConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = {"bayes.app.server", "bayes.module.collector"})
@Import({PersistenceConfiguration.class, DartClientConfiguration.class})
public class ServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServerApplication.class, args);
    }
}
