package bayes.app.batch.partition;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.domain.market.port.DailyPriceRepository;
import bayes.domain.notify.port.AdminAlert;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// 실행: --spring.batch.job.enabled=true --spring.batch.job.name=dailyPricePartitionJob year={다음 해}
//       12월에 돈다 (REQ-DB-11). 그 해 행이 DEFAULT 파티션에 먼저 들어가면 파티션을 만들 수 없어 실패하고 알린다
@Configuration(proxyBeanMethods = false)
public class PartitionJobConfig {

    public static final String JOB_NAME = "dailyPricePartitionJob";
    public static final String STEP_NAME = "dailyPricePartitionStep";

    @Bean
    public Step dailyPricePartitionStep(JobRepository jobRepository, DailyPriceRepository prices) {
        return new StepBuilder(STEP_NAME, jobRepository).tasklet((contribution, chunkContext) -> {
            prices.createPartition(PartitionJobParametersValidator
                    .yearOf(chunkContext.getStepContext().getStepExecution().getJobExecution().getJobParameters()));
            return RepeatStatus.FINISHED;
        }).build();
    }

    @Bean
    public Job dailyPricePartitionJob(
            JobRepository jobRepository,
            Step dailyPricePartitionStep,
            AdminAlert adminAlert,
            Clock clock) {
        return new JobBuilder(JOB_NAME, jobRepository).validator(new PartitionJobParametersValidator(clock))
                .start(dailyPricePartitionStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }
}
