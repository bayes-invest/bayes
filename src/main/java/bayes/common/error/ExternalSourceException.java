package bayes.common.error;

import java.time.Duration;
import java.util.Optional;

public class ExternalSourceException extends BayesException {

    private final ExternalSource source;
    private final boolean retryable;
    private final Duration retryAfter;
    private final String externalStatus;

    public ExternalSourceException(
            ErrorCode errorCode,
            ExternalSource source,
            boolean retryable,
            Duration retryAfter,
            String externalStatus) {
        this(errorCode, source, retryable, retryAfter, externalStatus, null);
    }

    public ExternalSourceException(
            ErrorCode errorCode,
            ExternalSource source,
            boolean retryable,
            Duration retryAfter,
            String externalStatus,
            String detail) {
        super(errorCode, describe(source, externalStatus, detail));
        this.source = source;
        this.retryable = retryable;
        this.retryAfter = retryAfter;
        this.externalStatus = externalStatus;
    }

    private static String describe(ExternalSource source, String externalStatus, String detail) {
        StringBuilder sb = new StringBuilder("source=").append(source);
        if (externalStatus != null) {
            sb.append(", status=").append(externalStatus);
        }
        if (detail != null) {
            sb.append(", detail=").append(detail);
        }
        return sb.toString();
    }

    public ExternalSource getSource() {
        return source;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public Optional<Duration> getRetryAfter() {
        return Optional.ofNullable(retryAfter);
    }

    public Optional<String> getExternalStatus() {
        return Optional.ofNullable(externalStatus);
    }
}
