package bayes.app.batch.stats;

import bayes.domain.stats.port.TypeStatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.time.LocalDate;

/** event_return을 유형별로 집계해 type_stat에 쓴다 (REQ-STAT-15 ~ 22). 집계는 SQL 한 쿼리다. */
@Slf4j
@RequiredArgsConstructor
public class TypeStatTasklet implements Tasklet {

    private final TypeStatRepository stats;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        LocalDate baseDate = StatsJobParameters
                .baseDate(chunkContext.getStepContext().getStepExecution().getJobExecution().getJobParameters());
        int written = stats.aggregate(baseDate);
        log.info("type stat done baseDate={} rows={}", baseDate, written);
        return RepeatStatus.FINISHED;
    }
}
