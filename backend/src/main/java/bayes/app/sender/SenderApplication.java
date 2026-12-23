package bayes.app.sender;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "bayes.app.sender")
public class SenderApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(SenderApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.run(args);
    }
}
