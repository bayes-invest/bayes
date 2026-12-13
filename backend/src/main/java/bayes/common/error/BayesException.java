package bayes.common.error;

import lombok.Getter;

@Getter
public class BayesException extends RuntimeException {

    private final ErrorCode errorCode;

    public BayesException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /** detail은 로그용이다. 인증 값이나 chat_id 전체를 넣지 않는다. */
    public BayesException(ErrorCode errorCode, String detail) {
        super(errorCode.getMessage() + ": " + detail);
        this.errorCode = errorCode;
    }

    public BayesException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
