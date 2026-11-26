package bayes.app.batch.classify;

import bayes.domain.disclosure.DisclosureClassifier;
import bayes.domain.disclosure.DisclosureTitle;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.port.DisclosureTypeAssignmentRepository;
import bayes.domain.disclosure.port.DisclosureTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 한 번 실행에 공시 한 청크의 유형을 다시 계산해 바뀐 행만 쓴다 (REQ-CLS-01, REQ-STAT-31). 처리 단계와 버전은 바꾸지 않는다. 마지막 접수번호를 스텝 실행 문맥에 남겨 멈춘 곳부터
 * 이어간다.
 */
@Slf4j
@RequiredArgsConstructor
public class DisclosureClassifyTasklet implements Tasklet, StepExecutionListener {

    static final String LAST_RCEPT_NO_KEY = "classify.lastRceptNo";
    static final String UPDATED_KEY = "classify.updated";

    private final DisclosureTypeRepository types;
    private final DisclosureTypeAssignmentRepository disclosures;

    private final ClassifyBatchProperties properties;

    private final Map<DisclosureTypeCode, Long> typeToCount = new EnumMap<>(DisclosureTypeCode.class);
    private DisclosureClassifier classifier;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        classifier = DisclosureClassifier.of(types.findAll());
        typeToCount.clear();
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        ExecutionContext context = chunkContext.getStepContext().getStepExecution().getExecutionContext();
        String last = context.getString(LAST_RCEPT_NO_KEY, null);
        List<DisclosureTitle> titles = disclosures.findTitlesAfter(last, properties.chunkSize());
        if (titles.isEmpty()) {
            log.info("classify batch done updated={} types={}", context.getLong(UPDATED_KEY, 0L), typeToCount);
            return RepeatStatus.FINISHED;
        }

        Map<String, DisclosureTypeCode> rceptNoToType = new LinkedHashMap<>();
        for (DisclosureTitle title : titles) {
            DisclosureTypeCode type = classifier.classify(title.reportNm());
            rceptNoToType.put(title.rceptNo(), type);
            typeToCount.merge(type, 1L, Long::sum);
        }
        int updated = disclosures.assignTypes(rceptNoToType);

        context.putString(LAST_RCEPT_NO_KEY, titles.getLast().rceptNo());
        context.putLong(UPDATED_KEY, context.getLong(UPDATED_KEY, 0L) + updated);
        return RepeatStatus.CONTINUABLE;
    }
}
