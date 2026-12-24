package bayes.app.batch.stats;

import bayes.domain.market.IndexQuote;
import bayes.domain.market.port.TradingCalendar;
import bayes.domain.stats.EventCandidate;
import bayes.domain.stats.EventInput;
import bayes.domain.stats.EventReturn;
import bayes.domain.stats.EventReturnCalculator;
import bayes.domain.stats.EventScreening;
import bayes.domain.stats.EventTarget;
import bayes.domain.stats.ExcludedReason;
import bayes.domain.stats.PriceBar;
import bayes.domain.stats.TradingDays;
import bayes.domain.stats.port.EventReturnRepository;
import bayes.domain.stats.port.PriceHistory;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 한 번 실행에 공시 한 청크의 이벤트 수익률을 계산해 upsert한다 (REQ-STAT-09 ~ 14, REQ-STAT-31). 대상은 (종목코드, 접수번호) 순이고 종목마다 일봉을 한 번 읽는다. 지수와
 * 달력은 스텝 시작 때 한 번 읽는다(두 지수 약 3천 행). 마지막 커서를 스텝 실행 문맥에 남겨 멈춘 곳부터 이어간다.
 */
@Slf4j
@RequiredArgsConstructor
public class EventReturnTasklet implements Tasklet, StepExecutionListener {

    static final String LAST_STOCK_CODE_KEY = "eventReturn.lastStockCode";
    static final String LAST_RCEPT_NO_KEY = "eventReturn.lastRceptNo";
    static final String WRITTEN_KEY = "eventReturn.written";

    private static final int BAR_FROM_OFFSET = -251;
    private static final int BAR_TO_OFFSET = 20;
    private static final String INCLUDED = "INCLUDED";

    private final TradingCalendar calendar;
    private final PriceHistory history;
    private final EventReturnRepository events;

    private final StatsBatchProperties properties;

    private final Map<String, Long> reasonToCount = new TreeMap<>();
    private LocalDate baseDate;
    private boolean recompute;
    private TradingDays days;
    private List<IndexQuote> indexQuotes;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        JobParameters parameters = stepExecution.getJobExecution().getJobParameters();
        baseDate = StatsJobParameters.baseDate(parameters);
        recompute = StatsJobParameters.recompute(parameters);
        days = TradingDays.of(calendar.tradingDaysBetween(StatsCalendar.START, baseDate));
        indexQuotes = history.indexQuotes(StatsCalendar.START, baseDate);
        reasonToCount.clear();
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        ExecutionContext context = chunkContext.getStepContext().getStepExecution().getExecutionContext();
        List<EventTarget> targets = events.findTargetsAfter(context.getString(LAST_STOCK_CODE_KEY, null),
                context.getString(LAST_RCEPT_NO_KEY, null), baseDate, recompute, properties.chunkSize());
        if (targets.isEmpty()) {
            log.info("event return done written={} reasons={}", context.getLong(WRITTEN_KEY, 0L), reasonToCount);
            return RepeatStatus.FINISHED;
        }

        Map<String, List<EventTarget>> stockCodeToTargets = new LinkedHashMap<>();
        for (EventTarget target : targets) {
            stockCodeToTargets.computeIfAbsent(target.stockCode(), key -> new ArrayList<>()).add(target);
        }
        Map<String, List<EventCandidate>> stockCodeToCandidates = events.findCandidates(stockCodeToTargets.keySet(),
                baseDate);

        Map<String, EventReturn> rceptNoToResult = new LinkedHashMap<>();
        stockCodeToTargets.forEach((stockCode, sameStock) -> rceptNoToResult.putAll(
                calculate(stockCode, sameStock, stockCodeToCandidates.getOrDefault(stockCode, List.of()))));
        events.upsertAll(rceptNoToResult);

        EventTarget last = targets.getLast();
        context.putString(LAST_STOCK_CODE_KEY, last.stockCode());
        context.putString(LAST_RCEPT_NO_KEY, last.rceptNo());
        context.putLong(WRITTEN_KEY, context.getLong(WRITTEN_KEY, 0L) + rceptNoToResult.size());
        return RepeatStatus.CONTINUABLE;
    }

    private Map<String, EventReturn> calculate(
            String stockCode,
            List<EventTarget> targets,
            List<EventCandidate> candidates) {
        LocalDate firstD0 = targets.stream().map(EventTarget::d0).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate lastD0 = targets.stream().map(EventTarget::d0).max(Comparator.naturalOrder()).orElseThrow();
        LocalDate from = days.shift(firstD0, BAR_FROM_OFFSET).orElse(StatsCalendar.START);
        LocalDate to = days.shift(lastD0, BAR_TO_OFFSET).orElse(baseDate);
        List<PriceBar> bars = history.stockBars(stockCode, from, to);
        List<IndexQuote> quotes = indexQuotes.stream()
                .filter(quote -> !quote.tradeDate().isBefore(from) && !quote.tradeDate().isAfter(to))
                .toList();

        Map<String, EventReturn> rceptNoToResult = new LinkedHashMap<>();
        for (EventTarget target : targets) {
            EventCandidate self = new EventCandidate(target.rceptNo(), target.type(), target.d0(), false, false);
            boolean duplicate = EventScreening.duplicate(self, candidates);
            boolean contaminated = EventScreening.contaminated(self, candidates, days);
            EventReturn result = EventReturnCalculator
                    .calculate(new EventInput(target.d0(), bars, quotes, days, duplicate, contaminated));
            rceptNoToResult.put(target.rceptNo(), result);
            ExcludedReason reason = result.excludedReason();
            reasonToCount.merge(reason == null ? INCLUDED : reason.name(), 1L, Long::sum);
        }
        return rceptNoToResult;
    }
}
