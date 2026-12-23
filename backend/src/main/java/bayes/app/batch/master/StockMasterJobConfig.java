package bayes.app.batch.master;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.app.batch.price.DailyPriceJobParametersValidator;
import bayes.domain.market.port.MarketDataSource;
import bayes.domain.market.port.StockMasterRepository;
import bayes.domain.notify.port.AdminAlert;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// 실행: --spring.batch.job.enabled=true --spring.batch.job.name=stockMasterJob date={전 평일}
//       평일 18:00, dailyStatJob 다음에 돈다 (REQ-COL-28, PLAN-70 D1). 포털은 기준일 다음 영업일 13시 이후에
//       올려 전 평일을 기준일로 준다
//       전 평일 전용이다. 오래된 date로 돌리면 마스터의 상장 여부가 그날 기준으로 되돌아간다(그 뒤 상장 종목은 listed=false,
//       그 뒤 폐지 종목은 listed=true). 같은 date로 다시 돌리려면 run={아무 값}을 더 준다
@Configuration(proxyBeanMethods = false)
public class StockMasterJobConfig {

    public static final String JOB_NAME = "stockMasterJob";
    public static final String STEP_NAME = "stockMasterStep";

    @Bean
    public Step stockMasterStep(
            JobRepository jobRepository,
            MarketDataSource source,
            StockMasterRepository repository) {
        return new StepBuilder(STEP_NAME, jobRepository).tasklet(new StockMasterTasklet(source, repository)).build();
    }

    @Bean
    public Job stockMasterJob(JobRepository jobRepository, Step stockMasterStep, AdminAlert adminAlert, Clock clock) {
        return new JobBuilder(JOB_NAME, jobRepository).validator(new DailyPriceJobParametersValidator(clock))
                .start(stockMasterStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }
}
