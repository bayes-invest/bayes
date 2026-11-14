package bayes.app.server.config;

import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class LoggingAdminAlert implements AdminAlert {

    @Override
    public void send(AlertLevel level, String title, String detail) {
        switch (level) {
            case ERROR -> log.error("admin alert title={} detail={}", title, detail);
            case WARN -> log.warn("admin alert title={} detail={}", title, detail);
            case INFO -> log.info("admin alert title={} detail={}", title, detail);
        }
    }
}
