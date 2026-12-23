package bayes.app.batch.master;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.domain.market.FetchResult;
import bayes.domain.market.ListedStock;
import bayes.domain.market.Market;
import bayes.domain.market.port.MarketDataSource;
import bayes.domain.market.port.StockMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 기준일의 유가, 코스닥 시세 응답으로 종목 마스터를 맞춘다 (REQ-COL-27, REQ-COL-28). 목록에서 빠진 종목은 listed=false다 (PLAN-46 D2). 한 시장이라도 응답이
 * 비면(비거래일, 아직 제공 전) 전 종목이 폐지로 바뀌지 않게 마스터를 그대로 두고 경고한다.
 */
@Slf4j
@RequiredArgsConstructor
public class StockMasterTasklet implements Tasklet {

    static final String PARAM_DATE = "date";

    private static final Pattern STOCK_CODE_FORMAT = Pattern.compile("[0-9A-Z]{6}");

    private static final List<Market> MARKETS = List.of(Market.KOSPI, Market.KOSDAQ);

    private final MarketDataSource source;
    private final StockMasterRepository repository;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        LocalDate date = LocalDate.parse(chunkContext.getStepContext()
                .getStepExecution()
                .getJobExecution()
                .getJobParameters()
                .getString(PARAM_DATE));
        ExecutionContext context = chunkContext.getStepContext().getStepExecution().getExecutionContext();

        List<ListedStock> stocks = new ArrayList<>();
        int skipped = 0;
        for (Market market : MARKETS) {
            FetchResult<ListedStock> result = source.fetchListedStocks(date, market);
            if (result.rows().isEmpty()) {
                context.putString(BatchJobAlertListener.WARNING_KEY,
                        "empty listed stocks market=" + market + ", date=" + date + ", master unchanged");
                log.warn("stock master unchanged empty market={} date={}", market, date);
                return RepeatStatus.FINISHED;
            }
            skipped += result.skippedCodes().size();
            for (ListedStock stock : result.rows()) {
                if (isStorable(stock)) {
                    stocks.add(stock);
                } else {
                    skipped++;
                }
            }
        }

        // 건너뛴 행은 응답에 있던 종목이라 목록에 없다고 폐지로 볼 수 없다. 그때는 폐지 표시 없이 갱신만 한다 (PLAN-46 리뷰 L2)
        if (skipped > 0) {
            repository.upsertListed(stocks);
            context.putString(BatchJobAlertListener.WARNING_KEY,
                    "skipped rows date=" + date + ", delisting not marked");
        } else {
            repository.replaceListed(stocks);
        }
        context.putInt(BatchJobAlertListener.SKIPPED_KEY, skipped);
        log.info("stock master date={} listed={} skipped={}", date, stocks.size(), skipped);
        return RepeatStatus.FINISHED;
    }

    private static boolean isStorable(ListedStock stock) {
        return STOCK_CODE_FORMAT.matcher(stock.stockCode()).matches() && stock.name() != null
                && !stock.name().isBlank();
    }
}
