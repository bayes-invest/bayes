package bayes.domain.notify.port;

import java.time.Duration;

/** 같은 제목의 관리자 알림이 창 안에서 한 번만 나가게 한다 (REQ-BASE-38). */
public interface AlertThrottle {

    /** 창 안에 같은 제목이 없으면 자리를 잡고 true를 돌려준다. */
    boolean tryAcquire(String title, Duration window);

    /** 발송에 실패했을 때 자리의 남은 시간을 duration으로 바꿔, 장애 중에는 그 간격으로만 다시 시도하게 한다. */
    void holdFor(String title, Duration duration);
}
