package bayes.app.batch.backfill;

import bayes.domain.disclosure.port.DisclosureArchive;
import bayes.domain.disclosure.port.DisclosureRepository;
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

// 실행: java -Dloader.main=bayes.app.batch.BatchApplication -jar bayes.jar --spring.batch.job.enabled=true
//       --spring.batch.job.name=disclosureBackfillJob from=2021-11-24 to=2026-11-23 (양 끝 포함)
// 같은 파라미터로 다시 실행하면 멈춘 곳부터 이어간다. 기간이 없거나 틀리면 실행 기록 없이 거절한다.
// key=value 인자는 from, to만 쓴다. 이 인자는 배치 메타 테이블(BATCH_JOB_EXECUTION_PARAMS)에 그대로 남으므로
// 인증키, 토큰 같은 시크릿은 인자로 넘기지 않고 환경변수로만 주입한다
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(BackfillProperties.class)
public class BackfillJobConfig {

    public static final String JOB_NAME = "disclosureBackfillJob";
    public static final String STEP_NAME = "disclosureBackfillStep";

    @Bean
    public BackfillTasklet backfillTasklet(
            DisclosureArchive archive,
            DisclosureRepository repository,
            Clock clock,
            BackfillProperties properties) {
        return new BackfillTasklet(archive, repository, clock, properties);
    }

    @Bean
    public Step disclosureBackfillStep(JobRepository jobRepository, BackfillTasklet tasklet) {
        return new StepBuilder(STEP_NAME, jobRepository).tasklet(tasklet).listener(tasklet).build();
    }

    @Bean
    public Job disclosureBackfillJob(
            JobRepository jobRepository,
            Step disclosureBackfillStep,
            AdminAlert adminAlert,
            Clock clock) {
        return new JobBuilder(JOB_NAME, jobRepository).validator(new BackfillJobParametersValidator(clock))
                .start(disclosureBackfillStep)
                .listener(new BackfillJobAlertListener(adminAlert))
                .build();
    }
}
