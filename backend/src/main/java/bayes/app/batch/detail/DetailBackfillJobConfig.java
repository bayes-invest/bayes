package bayes.app.batch.detail;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.domain.disclosure.port.DisclosureDetailBackfillRepository;
import bayes.domain.disclosure.port.DisclosureDocumentSource;
import bayes.domain.notify.port.AdminAlert;
import bayes.module.classifier.service.DisclosureDetailParser;
import bayes.module.classifier.service.DisclosureDetailParsers;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

// 실행: --spring.batch.job.enabled=true --spring.batch.job.name=disclosureDetailBackfillJob
//       types=RIGHTS_ISSUE+CB_ISSUE+BUYBACK run={아무 값}
//       백필한 원본 공시의 원문을 받아 세부 유형과 핵심 숫자를 채운다. 이미 채운 공시는 다시 부르지 않는다.
//       끝나면 typeStatJob으로 통계를 다시 집계한다
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DetailBackfillProperties.class)
@ComponentScan(basePackageClasses = DisclosureDetailParsers.class, useDefaultFilters = false, includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
        DisclosureDetailParser.class, DisclosureDetailParsers.class}))
public class DetailBackfillJobConfig {

    public static final String JOB_NAME = "disclosureDetailBackfillJob";
    public static final String STEP_NAME = "disclosureDetailBackfillStep";

    @Bean
    public Step disclosureDetailBackfillStep(
            JobRepository jobRepository,
            DisclosureDetailBackfillRepository disclosures,
            DisclosureDocumentSource documents,
            DisclosureDetailParsers parsers,
            DetailBackfillProperties properties) {
        DetailBackfillTasklet tasklet = new DetailBackfillTasklet(disclosures, documents, parsers, properties);
        return new StepBuilder(STEP_NAME, jobRepository).tasklet(tasklet).listener(tasklet).build();
    }

    @Bean
    public Job disclosureDetailBackfillJob(
            JobRepository jobRepository,
            Step disclosureDetailBackfillStep,
            AdminAlert adminAlert) {
        return new JobBuilder(JOB_NAME, jobRepository).validator(DetailBackfillJobParameters.validator())
                .start(disclosureDetailBackfillStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }
}
