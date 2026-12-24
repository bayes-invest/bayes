package bayes.app.batch.stats;

import bayes.domain.stats.port.TypeStatCache;
import bayes.domain.stats.port.TypeStatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.time.LocalDate;

/**
 * event_return을 유형별로 집계해 type_stat에 쓰고 통계 캐시를 지운다 (REQ-STAT-15 ~ 22, 25). 집계는 SQL 한 쿼리다. 스텝에 트랜잭션 관리자를 두지 않아 집계는 저장소
 * 트랜잭션에서 커밋된 뒤 캐시를 지운다.
 */
@Slf4j
@RequiredArgsConstructor
public class TypeStatTasklet implements Tasklet {

    private final TypeStatRepository stats;
    private final TypeStatCache cache;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        LocalDate baseDate = StatsJobParameters
                .baseDate(chunkContext.getStepContext().getStepExecution().getJobExecution().getJobParameters());
        int written = stats.aggregate(baseDate);

        cache.evictAll();
        log.info("type stat done baseDate={} rows={}", baseDate, written);
        return RepeatStatus.FINISHED;
    }
}
