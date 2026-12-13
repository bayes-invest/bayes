package bayes.app.batch.classify;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.domain.disclosure.port.DisclosureTypeAssignmentRepository;
import bayes.domain.disclosure.port.DisclosureTypeRepository;
import bayes.domain.notify.port.AdminAlert;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.DefaultJobParametersValidator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// 실행: --spring.batch.job.enabled=true --spring.batch.job.name=disclosureClassifyJob run={아무 값}
//       공시 전체의 1차 유형을 disclosure_type 규칙으로 다시 계산한다. 같은 run 값으로 다시 돌리면 멈춘 접수번호부터 이어간다
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ClassifyBatchProperties.class)
public class DisclosureClassifyJobConfig {

    public static final String JOB_NAME = "disclosureClassifyJob";
    public static final String STEP_NAME = "disclosureClassifyStep";
    public static final String PARAM_RUN = "run";

    @Bean
    public Step disclosureClassifyStep(
            JobRepository jobRepository,
            DisclosureTypeRepository types,
            DisclosureTypeAssignmentRepository disclosures,
            ClassifyBatchProperties properties) {
        DisclosureClassifyTasklet tasklet = new DisclosureClassifyTasklet(types, disclosures, properties);
        return new StepBuilder(STEP_NAME, jobRepository).tasklet(tasklet).listener(tasklet).build();
    }

    @Bean
    public Job disclosureClassifyJob(JobRepository jobRepository, Step disclosureClassifyStep, AdminAlert adminAlert) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .validator(new DefaultJobParametersValidator(new String[]{PARAM_RUN}, new String[]{}))
                .start(disclosureClassifyStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }
}
