package bayes.app.batch.price;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.domain.market.port.DailyPriceRepository;
import bayes.domain.market.port.MarketDataSource;
import bayes.domain.market.port.MarketIndexRepository;
import bayes.domain.notify.port.AdminAlert;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.LocalDate;

// 실행(시크릿은 인자로 넘기지 않고 환경변수로만 준다. 인자는 배치 메타 테이블에 그대로 남는다):
//   매일: --spring.batch.job.enabled=true --spring.batch.job.name=dailyPriceJob date={전 평일}
//         평일 18:00에 돈다. 포털은 기준일 다음 영업일 13시 이후에 올린다 (REQ-STAT-26, PLAN-70 D1)
//         기준일을 끝으로 최근 평일 price-load.daily-window개를 다시 적재해 빠진 날을 메운다 (PLAN-46 D5).
//         같은 date로 다시 돌리려면 run={아무 값}을 더 준다. incrementer는 두지 않는다: Spring Batch 6은 incrementer가 있는
//         잡의 실행 인자를 버리고 run.id만으로 띄운다 (PLAN-46 Deviation)
//   백필: --spring.batch.job.enabled=true --spring.batch.job.name=priceBackfillJob from=2020-10-01 to={이미 올라온 날}
//         to의 자료가 아직 없으면 비거래일로 보고 건너뛴 채 끝난다. 기준일 다음 영업일 13시 뒤에 돌린다
//         같은 파라미터로 다시 실행하면 하루 호출 상한으로 멈춘 날짜부터 이어간다 (REQ-STAT-34, PLAN-46 D4)
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PriceLoadProperties.class)
public class PriceJobConfig {

    public static final String DAILY_JOB_NAME = "dailyPriceJob";
    public static final String DAILY_STEP_NAME = "dailyPriceStep";
    public static final String BACKFILL_JOB_NAME = "priceBackfillJob";
    public static final String BACKFILL_STEP_NAME = "priceBackfillStep";

    @Bean
    public Step dailyPriceStep(
            JobRepository jobRepository,
            MarketDataSource source,
            DailyPriceRepository prices,
            MarketIndexRepository indexes,
            PriceLoadProperties properties) {
        PriceLoadTasklet tasklet = new PriceLoadTasklet(parameters -> PriceLoadDates.window(
                LocalDate.parse(parameters.getString(DailyPriceJobParametersValidator.PARAM_DATE)),
                properties.dailyWindow()), source, prices, indexes, properties);
        return new StepBuilder(DAILY_STEP_NAME, jobRepository).tasklet(tasklet).listener(tasklet).build();
    }

    @Bean
    public Job dailyPriceJob(JobRepository jobRepository, Step dailyPriceStep, AdminAlert adminAlert, Clock clock) {
        return new JobBuilder(DAILY_JOB_NAME, jobRepository).validator(new DailyPriceJobParametersValidator(clock))
                .start(dailyPriceStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }

    @Bean
    public Step priceBackfillStep(
            JobRepository jobRepository,
            MarketDataSource source,
            DailyPriceRepository prices,
            MarketIndexRepository indexes,
            PriceLoadProperties properties) {
        PriceLoadTasklet tasklet = new PriceLoadTasklet(parameters -> PriceLoadDates.weekdaysBetween(
                LocalDate.parse(parameters.getString(PriceBackfillJobParametersValidator.PARAM_FROM)),
                LocalDate.parse(parameters.getString(PriceBackfillJobParametersValidator.PARAM_TO))),
                source, prices, indexes, properties);
        return new StepBuilder(BACKFILL_STEP_NAME, jobRepository).tasklet(tasklet).listener(tasklet).build();
    }

    @Bean
    public Job priceBackfillJob(
            JobRepository jobRepository,
            Step priceBackfillStep,
            AdminAlert adminAlert,
            Clock clock) {
        return new JobBuilder(BACKFILL_JOB_NAME, jobRepository)
                .validator(new PriceBackfillJobParametersValidator(clock))
                .start(priceBackfillStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }
}
