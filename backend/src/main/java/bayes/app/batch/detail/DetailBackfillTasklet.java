package bayes.app.batch.detail;

import bayes.app.batch.backfill.CallBudget;
import bayes.app.batch.config.BatchJobAlertListener;
import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.port.DisclosureDetailBackfillRepository;
import bayes.domain.disclosure.port.DisclosureDocumentSource;
import bayes.module.classifier.service.DisclosureDetailParsers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.Set;

// 한 번 호출에 대상 한 묶음을 읽거나 공시 하나를 채운다. 둘을 나눠 원문을 받는 동안 DB 연결을 잡지 않는다 (REQ-BASE-44).
// 채운 공시는 대상에서 빠지므로 위치를 따로 저장하지 않아도 다음 실행이 이어간다
@Slf4j
@RequiredArgsConstructor
public class DetailBackfillTasklet implements Tasklet, StepExecutionListener {

    static final String FILLED_KEY = "detail.filled";
    static final String NO_DOCUMENT_KEY = "detail.noDocument";
    static final String STOP_CALL_BUDGET = "CALL_BUDGET";

    private static final String REASON_NO_DOCUMENT = "원문 없음";
    // 응답 모양이 통째로 바뀌었을 때 호출 한도를 다 쓰지 않고 실패한다
    private static final int MAX_CONSECUTIVE_SKIPS = 10;

    private final DisclosureDetailBackfillRepository disclosures;
    private final DisclosureDocumentSource documents;

    private final DisclosureDetailParsers parsers;

    private final DetailBackfillProperties properties;

    private final Queue<Disclosure> loaded = new ArrayDeque<>();
    private CallBudget budget;
    private String lastRceptNo;
    private int consecutiveSkips;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        loaded.clear();
        budget = new CallBudget(properties.callBudget());
        lastRceptNo = null;
        consecutiveSkips = 0;

        ExecutionContext context = stepExecution.getExecutionContext();
        context.remove(BatchJobAlertListener.WARNING_KEY);
        context.putInt(BatchJobAlertListener.SKIPPED_KEY, 0);
        context.putInt(FILLED_KEY, 0);
        context.putInt(NO_DOCUMENT_KEY, 0);
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        StepExecution step = chunkContext.getStepContext().getStepExecution();
        Set<DisclosureTypeCode> types = DetailBackfillJobParameters
                .types(step.getJobExecution().getJobParameters());
        if (loaded.isEmpty()) {
            return loadNext(types, step);
        }
        if (!budget.tryUse()) {
            return stop(step, types, STOP_CALL_BUDGET);
        }

        Disclosure disclosure = loaded.remove();
        lastRceptNo = disclosure.getRceptNo();
        return fill(disclosure, types, step);
    }

    private RepeatStatus loadNext(Set<DisclosureTypeCode> types, StepExecution step) {
        List<Disclosure> next = disclosures.findWithoutDetail(types, lastRceptNo, properties.chunkSize());
        loaded.addAll(next);
        ExecutionContext context = step.getExecutionContext();
        log.info("detail backfill loaded={} filled={} noDocument={} skipped={}", next.size(),
                context.getInt(FILLED_KEY), context.getInt(NO_DOCUMENT_KEY),
                context.getInt(BatchJobAlertListener.SKIPPED_KEY));
        if (!next.isEmpty()) {
            return RepeatStatus.CONTINUABLE;
        }
        // 원문 없음은 되돌리려면 직접 비워야 한다. 한꺼번에 늘면 DART 쪽 문제일 수 있어 알린다
        if (context.getInt(NO_DOCUMENT_KEY) > 0) {
            context.putString(BatchJobAlertListener.WARNING_KEY, noDocumentDetail(context));
        }
        return RepeatStatus.FINISHED;
    }

    private static String noDocumentDetail(ExecutionContext context) {
        return "noDocument=" + context.getInt(NO_DOCUMENT_KEY);
    }

    private RepeatStatus stop(StepExecution step, Set<DisclosureTypeCode> types, String reason) {
        String detail = "stopped=" + reason + ", remaining=" + disclosures.countWithoutDetail(types) + ", "
                + noDocumentDetail(step.getExecutionContext());
        step.getExecutionContext().putString(BatchJobAlertListener.WARNING_KEY, detail);
        step.setTerminateOnly();
        log.info("detail backfill {}", detail);
        return RepeatStatus.FINISHED;
    }

    private RepeatStatus fill(Disclosure disclosure, Set<DisclosureTypeCode> types, StepExecution step) {
        ExecutionContext context = step.getExecutionContext();
        ParseResult result;
        try {
            result = parsers.parse(disclosure.getTypeCode(), documents.fetch(disclosure.getRceptNo()));
        } catch (ExternalSourceException e) {
            switch (e.getErrorCode()) {
                case EXTERNAL_RATE_LIMITED -> {
                    return stop(step, types, BatchJobAlertListener.STOP_RATE_LIMITED);
                }
                case EXTERNAL_NOT_FOUND -> {
                    result = ParseResult.uncertain(null, null, REASON_NO_DOCUMENT);
                    increase(context, NO_DOCUMENT_KEY);
                }
                case EXTERNAL_BAD_RESPONSE -> {
                    return skip(disclosure, context, e);
                }
                default -> throw e;
            }
        }
        consecutiveSkips = 0;
        save(disclosure, result, context);
        return RepeatStatus.CONTINUABLE;
    }

    private RepeatStatus skip(Disclosure disclosure, ExecutionContext context, ExternalSourceException e) {
        consecutiveSkips++;
        if (consecutiveSkips >= MAX_CONSECUTIVE_SKIPS) {
            throw e;
        }
        increase(context, BatchJobAlertListener.SKIPPED_KEY);
        log.warn("detail backfill skipped rceptNo={} code={}", disclosure.getRceptNo(), e.getErrorCode().getCode());
        return RepeatStatus.CONTINUABLE;
    }

    private static void increase(ExecutionContext context, String key) {
        context.putInt(key, context.getInt(key, 0) + 1);
    }

    private void save(Disclosure disclosure, ParseResult result, ExecutionContext context) {
        if (result.reason() != null) {
            log.info("detail uncertain rceptNo={} type={} reason={}", disclosure.getRceptNo(),
                    disclosure.getTypeCode(), result.reason());
        }
        disclosure.fillDetail(result.detail());
        if (disclosures.updateDetail(disclosure)) {
            increase(context, FILLED_KEY);
            return;
        }
        increase(context, BatchJobAlertListener.SKIPPED_KEY);
        log.warn("detail backfill skipped changed rceptNo={}", disclosure.getRceptNo());
    }
}
