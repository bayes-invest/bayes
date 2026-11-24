package bayes.client.telegram;

import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// 로컬과 통합 테스트용. 운영은 TelegramAdminAlert (PLAN-34 D4). app-server와 app-batch가 @Import로 함께 쓴다
@Slf4j
@Component
@ConditionalOnProperty(name = "bayes.admin-alert.provider", havingValue = "logging")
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
