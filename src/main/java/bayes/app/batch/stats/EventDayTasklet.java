package bayes.app.batch.stats;

import bayes.domain.market.port.TradingCalendar;
import bayes.domain.stats.EventDay;
import bayes.domain.stats.EventDayRow;
import bayes.domain.stats.TradingDays;
import bayes.domain.stats.port.EventReturnRepository;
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

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 기준일까지의 거래일 달력으로 공시의 D0를 정한다 (REQ-STAT-02 ~ 04). 한 번 실행에 한 청크, 마지막 접수번호를 스텝 실행 문맥에 남겨 멈춘 곳부터 이어간다. D0가 없거나 최근 공시만 다시
 * 계산하고, recompute면 전부 계산한다.
 */
@Slf4j
@RequiredArgsConstructor
public class EventDayTasklet implements Tasklet, StepExecutionListener {

    static final String LAST_RCEPT_NO_KEY = "eventDay.lastRceptNo";
    static final String UPDATED_KEY = "eventDay.updated";

    private final TradingCalendar calendar;
    private final EventReturnRepository events;

    private final StatsBatchProperties properties;

    private TradingDays days;
    private LocalDate recentFrom;
    private boolean recompute;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        JobParameters parameters = stepExecution.getJobExecution().getJobParameters();
        LocalDate baseDate = StatsJobParameters.baseDate(parameters);
        days = TradingDays.of(calendar.tradingDaysBetween(StatsCalendar.START, baseDate));
        recentFrom = baseDate.minusDays(properties.d0RecheckDays());
        recompute = StatsJobParameters.recompute(parameters);
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        ExecutionContext context = chunkContext.getStepContext().getStepExecution().getExecutionContext();
        String last = context.getString(LAST_RCEPT_NO_KEY, null);
        List<EventDayRow> rows = events.findEventDaysAfter(last, recentFrom, recompute, properties.chunkSize());
        if (rows.isEmpty()) {
            log.info("event day done updated={}", context.getLong(UPDATED_KEY, 0L));
            return RepeatStatus.FINISHED;
        }

        Map<String, LocalDate> rceptNoToD0 = new LinkedHashMap<>();
        for (EventDayRow row : rows) {
            EventDay.resolve(row.firstSeenAt(), row.rceptDt(), days)
                    .filter(d0 -> !d0.equals(row.d0()))
                    .ifPresent(d0 -> rceptNoToD0.put(row.rceptNo(), d0));
        }
        int updated = events.assignEventDays(rceptNoToD0);

        context.putString(LAST_RCEPT_NO_KEY, rows.getLast().rceptNo());
        context.putLong(UPDATED_KEY, context.getLong(UPDATED_KEY, 0L) + updated);
        return RepeatStatus.CONTINUABLE;
    }
}
