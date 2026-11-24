package bayes.app.batch.backfill;

import bayes.common.error.BayesException;
import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureCategory;
import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureArchive;
import bayes.domain.disclosure.port.DisclosureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;

// 한 번 실행에 날짜 하나를 적재한다. DART 호출은 DB 트랜잭션 밖에서 하고 저장은 건별로 한다 (REQ-BASE-44).
// 다음 날짜 위치를 스텝 실행 문맥에 남겨, 멈추거나 실패한 뒤 같은 파라미터로 다시 실행하면 이어간다
@Slf4j
@RequiredArgsConstructor
public class BackfillTasklet implements Tasklet, StepExecutionListener {

    static final String PARAM_FROM = "from";
    static final String PARAM_TO = "to";
    static final String NEXT_INDEX_KEY = "backfill.nextIndex";
    static final String STOP_REASON_KEY = "backfill.stopReason";
    static final String STOPPED_DATE_KEY = "backfill.stoppedDate";
    static final String SKIPPED_KEY = "backfill.skipped";
    static final String STOP_CALL_BUDGET = "CALL_BUDGET";
    static final String STOP_RATE_LIMITED = "RATE_LIMITED";

    private static final Pattern RCEPT_NO_FORMAT = Pattern.compile("[0-9]{14}");
    private static final String INVALID_RCEPT_NO = "invalid";

    private static final List<DisclosureCategory> CATEGORIES = List.of(DisclosureCategory.MAJOR_REPORT,
            DisclosureCategory.STAKE, DisclosureCategory.EXCHANGE);

    private final DisclosureArchive archive;
    private final DisclosureRepository repository;

    private final Clock clock;
    private final BackfillProperties properties;

    private CallBudget budget;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        budget = new CallBudget(properties.callBudget());
        stepExecution.getExecutionContext().remove(STOP_REASON_KEY);
        stepExecution.getExecutionContext().remove(STOPPED_DATE_KEY);
        stepExecution.getExecutionContext().putInt(SKIPPED_KEY, 0);
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        StepExecution step = chunkContext.getStepContext().getStepExecution();
        List<LocalDate> dates = datesOf(step.getJobExecution().getJobParameters());
        ExecutionContext context = step.getExecutionContext();
        int next = context.getInt(NEXT_INDEX_KEY, 0);
        if (next >= dates.size()) {
            return RepeatStatus.FINISHED;
        }

        LocalDate date = dates.get(next);
        Optional<List<RawDisclosure>> rows;
        try {
            rows = fetchDay(date);
        } catch (ExternalSourceException e) {
            if (e.getErrorCode() != EXTERNAL_RATE_LIMITED) {
                throw e;
            }
            return stop(step, STOP_RATE_LIMITED, date);
        }
        if (rows.isEmpty()) {
            return stop(step, STOP_CALL_BUDGET, date);
        }

        int inserted = save(rows.get(), context);
        context.putInt(NEXT_INDEX_KEY, next + 1);
        log.info("backfill date={} rows={} inserted={}", date, rows.get().size(), inserted);
        return next + 1 < dates.size() ? RepeatStatus.CONTINUABLE : RepeatStatus.FINISHED;
    }

    private static List<LocalDate> datesOf(JobParameters parameters) {
        return BackfillDates.between(LocalDate.parse(parameters.getString(PARAM_FROM)),
                LocalDate.parse(parameters.getString(PARAM_TO)));
    }

    // 예산이 모자라면 빈 값을 돌려준다. 그날은 다음 실행에서 처음부터 다시 읽는다
    private Optional<List<RawDisclosure>> fetchDay(LocalDate date) {
        List<RawDisclosure> rows = new ArrayList<>();
        for (DisclosureCategory category : CATEGORIES) {
            int totalPage = 1;
            for (int pageNo = 1; pageNo <= totalPage; pageNo++) {
                if (!budget.tryUse()) {
                    return Optional.empty();
                }
                DisclosurePage page = archive.fetchPage(date, category, pageNo);
                page.rows().stream().filter(BackfillRowFilter::accepts).forEach(rows::add);
                totalPage = page.totalPage();
            }
        }
        return Optional.of(rows);
    }

    private RepeatStatus stop(StepExecution step, String reason, LocalDate date) {
        step.getExecutionContext().putString(STOP_REASON_KEY, reason);
        step.getExecutionContext().putString(STOPPED_DATE_KEY, date.toString());
        step.setTerminateOnly();
        log.info("backfill stopped reason={} date={}", reason, date);
        return RepeatStatus.FINISHED;
    }

    // 저장할 수 없는 행은 건너뛰고 수를 센다. 잡이 끝날 때 한 번 알린다 (PLAN-39 리뷰 L2)
    private int save(List<RawDisclosure> rows, ExecutionContext context) {
        int inserted = 0;
        for (RawDisclosure row : rows) {
            try {
                if (repository.insertIfAbsent(Disclosure.backfill(row, clock))) {
                    inserted++;
                }
            } catch (BayesException | DataIntegrityViolationException e) {
                context.putInt(SKIPPED_KEY, context.getInt(SKIPPED_KEY, 0) + 1);
                log.warn("backfill row skipped rceptNo={} cause={}", safeRceptNo(row.rceptNo()),
                        e.getClass().getSimpleName());
            }
        }
        return inserted;
    }

    // 접수번호는 외부 응답 값이라 형식이 맞을 때만 로그에 남긴다
    private static String safeRceptNo(String rceptNo) {
        return rceptNo != null && RCEPT_NO_FORMAT.matcher(rceptNo).matches() ? rceptNo : INVALID_RCEPT_NO;
    }
}
