package bayes.app.batch.price;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.common.error.ExternalSourceException;
import bayes.domain.market.DailyQuote;
import bayes.domain.market.FetchResult;
import bayes.domain.market.IndexQuote;
import bayes.domain.market.Market;
import bayes.domain.market.port.DailyPriceRepository;
import bayes.domain.market.port.MarketDataSource;
import bayes.domain.market.port.MarketIndexRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;

/**
 * 한 번 실행에 날짜 하나의 지수와 전 종목 시세를 적재한다 (REQ-STAT-26). 날짜 목록은 잡 파라미터에서 만든다. KRX 호출은 DB 트랜잭션 밖에서 하고(REQ-BASE-44), 다음 날짜 위치를
 * 스텝 실행 문맥에 남겨 멈춘 곳부터 이어간다(REQ-STAT-34). 쓰기는 upsert라 같은 날짜를 다시 적재해도 결과가 같다(REQ-STAT-29).
 */
@Slf4j
@RequiredArgsConstructor
public class PriceLoadTasklet implements Tasklet, StepExecutionListener {

    static final String NEXT_INDEX_KEY = "price.nextIndex";

    private static final Pattern STOCK_CODE_FORMAT = Pattern.compile("[0-9A-Z]{6}");

    private static final List<Market> MARKETS = List.of(Market.KOSPI, Market.KOSDAQ);

    private final Function<JobParameters, List<LocalDate>> datesOf;

    private final MarketDataSource source;
    private final DailyPriceRepository prices;
    private final MarketIndexRepository indexes;

    private final PriceLoadProperties properties;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        ExecutionContext context = stepExecution.getExecutionContext();
        context.remove(BatchJobAlertListener.STOP_REASON_KEY);
        context.remove(BatchJobAlertListener.STOPPED_DATE_KEY);
        context.putInt(BatchJobAlertListener.SKIPPED_KEY, 0);
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        StepExecution step = chunkContext.getStepContext().getStepExecution();
        List<LocalDate> dates = datesOf.apply(step.getJobExecution().getJobParameters());
        ExecutionContext context = step.getExecutionContext();
        int next = context.getInt(NEXT_INDEX_KEY, 0);
        if (next >= dates.size()) {
            return RepeatStatus.FINISHED;
        }

        LocalDate date = dates.get(next);
        try {
            load(date, context);
        } catch (ExternalSourceException e) {
            if (e.getErrorCode() != EXTERNAL_RATE_LIMITED) {
                throw e;
            }
            return stop(step, date);
        }
        context.putInt(NEXT_INDEX_KEY, next + 1);
        return next + 1 < dates.size() ? RepeatStatus.CONTINUABLE : RepeatStatus.FINISHED;
    }

    // 지수 → 전 종목 → 캘린더 순서다. 캘린더는 지수 행이라(PLAN-46 D3) 지수는 종목을 다 쓴 뒤에 쓴다.
    // 비거래일이면 코스피 지수가 비어 종목 호출을 하지 않는다. 코스닥 지수나 한 시장의 종목이 비면(제공 시각 차이 등)
    // 캘린더에 올리지 않고 경고한다. 거래일로 보이는 날에는 두 지수와 두 시장 시세가 모두 있다 (PLAN-46 리뷰 L1)
    private void load(LocalDate date, ExecutionContext context) {
        Optional<IndexQuote> kospi = source.fetchIndex(date, Market.KOSPI);
        if (kospi.isEmpty()) {
            log.info("price load skipped non-trading date={}", date);
            return;
        }
        Optional<IndexQuote> kosdaq = source.fetchIndex(date, Market.KOSDAQ);

        int written = 0;
        boolean complete = kosdaq.isPresent();
        for (Market market : MARKETS) {
            FetchResult<DailyQuote> result = source.fetchDailyQuotes(date, market);
            List<DailyQuote> valid = new ArrayList<>(result.rows().size());
            int skipped = result.skippedCodes().size();
            for (DailyQuote quote : result.rows()) {
                if (STOCK_CODE_FORMAT.matcher(quote.stockCode()).matches()) {
                    valid.add(quote);
                } else {
                    skipped++;
                }
            }
            write(valid);
            written += valid.size();
            addSkipped(context, skipped);
            complete &= !valid.isEmpty();
        }

        if (!complete) {
            context.putString(BatchJobAlertListener.WARNING_KEY,
                    "incomplete date=" + date + " (kosdaq index or market rows empty), calendar not written");
            log.warn("price load incomplete date={} rows={} kosdaqIndex={}", date, written, kosdaq.isPresent());
            return;
        }
        indexes.upsertAll(List.of(kospi.get(), kosdaq.get()));
        log.info("price load date={} rows={}", date, written);
    }

    private void write(List<DailyQuote> quotes) {
        int size = properties.writeChunkSize();
        for (int from = 0; from < quotes.size(); from += size) {
            prices.upsertAll(quotes.subList(from, Math.min(from + size, quotes.size())));
        }
    }

    // 형식 오류 행은 행마다가 아니라 잡이 끝날 때 수만 한 번 알린다. 응답 값이라 종목코드는 남기지 않는다
    private static void addSkipped(ExecutionContext context, int skipped) {
        if (skipped > 0) {
            context.putInt(BatchJobAlertListener.SKIPPED_KEY,
                    context.getInt(BatchJobAlertListener.SKIPPED_KEY, 0) + skipped);
        }
    }

    private static RepeatStatus stop(StepExecution step, LocalDate date) {
        step.getExecutionContext()
                .putString(BatchJobAlertListener.STOP_REASON_KEY, BatchJobAlertListener.STOP_RATE_LIMITED);
        step.getExecutionContext().putString(BatchJobAlertListener.STOPPED_DATE_KEY, date.toString());
        step.setTerminateOnly();
        log.info("price load stopped reason=rate-limited date={}", date);
        return RepeatStatus.FINISHED;
    }
}
