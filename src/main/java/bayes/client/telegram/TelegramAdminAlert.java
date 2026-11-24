package bayes.client.telegram;

import bayes.common.error.BayesException;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import bayes.domain.notify.port.AlertThrottle;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;

// 관리자 봇 알림. 같은 제목은 창 안에서 한 번만 보내고(REQ-BASE-38), 실패는 WARN으로만 남긴다(REQ-BASE-37)
@Slf4j
@RequiredArgsConstructor
public class TelegramAdminAlert implements AdminAlert {

    private static final int TEXT_LIMIT = 4096;

    private static final String NO_ERROR_CODE = "-";

    private final TelegramAdminSender sender;
    private final AlertThrottle throttle;
    private final Duration dedupWindow;

    @Override
    public void send(AlertLevel level, String title, String detail) {
        // 이 포트는 호출한 쪽을 막지 않는 경계다. 어떤 실패도 밖으로 올리지 않는다
        try {
            if (!throttle.tryAcquire(title, dedupWindow)) {
                log.debug("admin alert suppressed title={}", title);
                return;
            }
            deliver(level, title, detail);
        } catch (RuntimeException e) {
            log.warn("admin alert dedup unavailable title={} cause={}", title, e.getClass().getSimpleName());
        }
    }

    private void deliver(AlertLevel level, String title, String detail) {
        try {
            sender.send(textOf(level, title, detail));
        } catch (RuntimeException e) {
            throttle.release(title);
            log.warn("admin alert failed title={} cause={} code={}", title, e.getClass().getSimpleName(),
                    errorCodeOf(e));
        }
    }

    private static String textOf(AlertLevel level, String title, String detail) {
        String text = "[" + level + "] " + title + (detail == null ? "" : "\n" + detail);
        if (text.length() <= TEXT_LIMIT) {
            return text;
        }
        int end = Character.isHighSurrogate(text.charAt(TEXT_LIMIT - 1)) ? TEXT_LIMIT - 1 : TEXT_LIMIT;
        return text.substring(0, end);
    }

    private static String errorCodeOf(RuntimeException e) {
        return e instanceof BayesException be ? be.getErrorCode().getCode() : NO_ERROR_CODE;
    }
}
