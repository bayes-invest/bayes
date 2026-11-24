package bayes.domain.market.port;

import bayes.common.error.ExternalSource;

import java.time.LocalDate;

public interface CallQuota {

    /** 그날 호출 수를 하나 늘리고, 늘린 값이 dailyLimit 이하면 true다. */
    boolean tryAcquire(ExternalSource source, LocalDate day, int dailyLimit);
}
