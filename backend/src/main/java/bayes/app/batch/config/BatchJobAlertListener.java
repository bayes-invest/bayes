package bayes.app.batch.config;

import bayes.common.error.BayesException;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.step.StepExecution;

import java.util.List;

/**
 * 가격, 종목 마스터, 파티션 잡의 관리자 알림 (REQ-STAT-28). 실패하면 잡 이름, 스텝, 예외 요약을 알린다. 태스크릿이 스텝 실행 문맥에 남긴 값으로 호출 한도 초과 중단과 건너뛴 행 수도 알린다.
 */
@Slf4j
@RequiredArgsConstructor
public class BatchJobAlertListener implements JobExecutionListener {

    public static final String STOP_REASON_KEY = "job.stopReason";
    public static final String STOPPED_DATE_KEY = "job.stoppedDate";
    public static final String SKIPPED_KEY = "job.skipped";
    public static final String WARNING_KEY = "job.warning";
    public static final String STOP_RATE_LIMITED = "RATE_LIMITED";

    private static final String NO_STEP = "-";
    private static final String NO_CAUSE = "-";

    private final AdminAlert adminAlert;

    @Override
    public void afterJob(JobExecution jobExecution) {
        String job = jobExecution.getJobInstance().getJobName();
        StepExecution step = lastStep(jobExecution);
        String stepName = step == null ? NO_STEP : step.getStepName();
        if (step != null) {
            alertFromContext(job, stepName, step);
        }

        if (jobExecution.getStatus() == BatchStatus.FAILED) {
            adminAlert.send(AlertLevel.ERROR, "[배치] " + job + " 실패",
                    "job=" + job + ", step=" + stepName + ", cause=" + causeOf(jobExecution.getAllFailureExceptions()));
        }
    }

    private void alertFromContext(String job, String stepName, StepExecution step) {
        int skipped = step.getExecutionContext().getInt(SKIPPED_KEY, 0);
        if (skipped > 0) {
            adminAlert.send(AlertLevel.WARN, "[배치] " + job + "에서 건너뛴 행",
                    "job=" + job + ", step=" + stepName + ", skipped=" + skipped);
        }
        String warning = step.getExecutionContext().getString(WARNING_KEY, null);
        if (warning != null) {
            adminAlert.send(AlertLevel.WARN, "[배치] " + job + " 경고",
                    "job=" + job + ", step=" + stepName + ", " + warning);
        }
        String reason = step.getExecutionContext().getString(STOP_REASON_KEY, null);
        if (STOP_RATE_LIMITED.equals(reason)) {
            String date = step.getExecutionContext().getString(STOPPED_DATE_KEY, NO_CAUSE);
            adminAlert.send(AlertLevel.WARN, "[배치] 가격 출처 호출 한도 초과로 " + job + " 중단",
                    "job=" + job + ", step=" + stepName + ", date=" + date);
        }
    }

    private static StepExecution lastStep(JobExecution jobExecution) {
        List<StepExecution> steps = List.copyOf(jobExecution.getStepExecutions());
        return steps.isEmpty() ? null : steps.getLast();
    }

    // 예외 메시지는 외부 응답을 담을 수 있어 클래스 이름과 오류 코드만 남긴다
    private static String causeOf(List<Throwable> failures) {
        if (failures.isEmpty()) {
            return NO_CAUSE;
        }
        Throwable first = failures.getFirst();
        String code = first instanceof BayesException be ? "(" + be.getErrorCode().getCode() + ")" : "";
        return first.getClass().getSimpleName() + code;
    }
}
