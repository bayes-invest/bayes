package bayes.module.web;

import bayes.common.error.BayesException;
import bayes.common.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import static bayes.common.error.ErrorCode.INTERNAL_ERROR;
import static bayes.common.error.ErrorCode.INVALID_INPUT;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String CODE = "code";

    @ExceptionHandler(BayesException.class)
    ResponseEntity<ProblemDetail> handleBayes(BayesException e) {
        HttpStatus status = ApiErrorStatus.of(e.getErrorCode());
        if (status.is5xxServerError()) {
            log.error("api failed code={}", e.getErrorCode().getCode(), e);
        }
        return problem(status, e.getErrorCode());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception e) {
        log.error("api failed code={}", INTERNAL_ERROR.getCode(), e);
        return problem(ApiErrorStatus.of(INTERNAL_ERROR), INTERNAL_ERROR);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatusCode status, ErrorCode errorCode) {
        ProblemDetail body = ProblemDetail.forStatus(status);
        body.setProperty(CODE, errorCode.getCode());
        return ResponseEntity.status(status).body(body);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e,
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("api failed status={}", status.value(), e);
        }
        ErrorCode errorCode = status.is4xxClientError() ? INVALID_INPUT : INTERNAL_ERROR;
        return super.handleExceptionInternal(e, problem(status, errorCode).getBody(), headers, status, request);
    }
}
