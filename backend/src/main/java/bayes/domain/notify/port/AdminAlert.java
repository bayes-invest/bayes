package bayes.domain.notify.port;

import bayes.domain.notify.AlertLevel;

public interface AdminAlert {

    /** 알림 실패는 예외로 올리지 않고 기록만 한다. */
    void send(AlertLevel level, String title, String detail);
}
