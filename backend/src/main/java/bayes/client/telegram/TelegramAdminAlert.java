package bayes.client.telegram;

import bayes.common.error.BayesException;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import bayes.domain.notify.port.AlertThrottle;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;

// 관리자 봇 알림. 같은 제목은 창 안에서 한 번만 보내고(REQ-BASE-38), 실패는 WARN으로만 남긴다(REQ-BASE-37).
// 발송에 실패하면 자리를 실패 대기 시간으로 줄여, 장애 중에는 그 간격으로만 다시 시도한다 (PLAN-34 리뷰 L1)
@Slf4j
@RequiredArgsConstructor
public class TelegramAdminAlert implements AdminAlert {

    private static final int TEXT_LIMIT = 4096;

    private static final String NO_ERROR_CODE = "-";

    private final TelegramAdminSender sender;
    private final AlertThrottle throttle;
    private final Duration dedupWindow;
    private final Duration failureCooldown;

    // 이 포트는 호출한 쪽을 막지 않는 경계다. 어떤 실패도 밖으로 올리지 않는다
    @Override
    public void send(AlertLevel level, String title, String detail) {
        if (!acquire(title)) {
            log.debug("admin alert suppressed title={}", title);
            return;
        }

        try {
            sender.send(textOf(level, title, detail));
        } catch (RuntimeException e) {
            log.warn("admin alert failed title={} cause={} code={}", title, e.getClass().getSimpleName(),
                    errorCodeOf(e));
            holdAfterFailure(title);
        }
    }

    // 중복 제거를 확인할 수 없으면 그냥 보낸다 (PLAN-34 D3)
    private boolean acquire(String title) {
        try {
            return throttle.tryAcquire(title, dedupWindow);
        } catch (RuntimeException e) {
            log.warn("admin alert dedup unavailable, sending anyway title={} cause={}", title,
                    e.getClass().getSimpleName());
            return true;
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

    private void holdAfterFailure(String title) {
        try {
            throttle.holdFor(title, failureCooldown);
        } catch (RuntimeException e) {
            log.warn("admin alert hold failed title={} cause={}", title, e.getClass().getSimpleName());
        }
    }
}
