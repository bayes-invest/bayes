package bayes.app.batch.backfill;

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

// REQ-STAT-28: 잡이 실패하면 잡 이름, 스텝, 예외 요약을 관리자에게 알린다. 호출 한도 초과로 멈춘 것도 알린다 (PLAN-39 D5)
@Slf4j
@RequiredArgsConstructor
public class BackfillJobAlertListener implements JobExecutionListener {

    private static final String FAILED_TITLE = "[배치] 백필 잡 실패";
    private static final String RATE_LIMITED_TITLE = "[배치] DART 호출 한도 초과로 백필 중단";
    private static final String NO_STEP = "-";
    private static final String NO_CAUSE = "-";

    private final AdminAlert adminAlert;

    @Override
    public void afterJob(JobExecution jobExecution) {
        String job = jobExecution.getJobInstance().getJobName();
        StepExecution step = lastStep(jobExecution);
        String stepName = step == null ? NO_STEP : step.getStepName();

        if (jobExecution.getStatus() == BatchStatus.FAILED) {
            adminAlert.send(AlertLevel.ERROR, FAILED_TITLE,
                    "job=" + job + ", step=" + stepName + ", cause=" + causeOf(jobExecution.getAllFailureExceptions()));
            return;
        }
        if (jobExecution.getStatus() == BatchStatus.STOPPED && step != null) {
            String reason = step.getExecutionContext().getString(BackfillTasklet.STOP_REASON_KEY, NO_CAUSE);
            String date = step.getExecutionContext().getString(BackfillTasklet.STOPPED_DATE_KEY, NO_CAUSE);
            if (BackfillTasklet.STOP_RATE_LIMITED.equals(reason)) {
                adminAlert.send(AlertLevel.WARN, RATE_LIMITED_TITLE,
                        "job=" + job + ", step=" + stepName + ", date=" + date);
                return;
            }
            log.info("backfill job stopped job={} reason={} date={}", job, reason, date);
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
