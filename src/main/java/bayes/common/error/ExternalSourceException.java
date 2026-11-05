package bayes.common.error;

import java.time.Duration;
import java.util.Optional;

public class ExternalSourceException extends BayesException {

    public ExternalSourceException(
            ErrorCode errorCode,
            ExternalSource source,
            boolean retryable,
            Duration retryAfter,
            String externalStatus) {
        super(errorCode);
        throw new UnsupportedOperationException();
    }

    public ExternalSource getSource() {
        throw new UnsupportedOperationException();
    }

    public boolean isRetryable() {
        throw new UnsupportedOperationException();
    }

    /** 상대가 알려준 경우만 값이 있다. */
    public Optional<Duration> getRetryAfter() {
        throw new UnsupportedOperationException();
    }

    /** 외부 응답 본문의 상태 코드(DART status). 없으면 empty. */
    public Optional<String> getExternalStatus() {
        throw new UnsupportedOperationException();
    }
}
