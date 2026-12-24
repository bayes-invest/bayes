package bayes.app.batch.holiday;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.app.batch.price.JobParameterDates;
import bayes.domain.calendar.port.HolidayRepository;
import bayes.domain.calendar.port.HolidaySource;
import bayes.domain.notify.port.AdminAlert;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// 실행: --spring.batch.job.enabled=true --spring.batch.job.name=holidayJob date={오늘}
//       매일 06:00 (REQ-DATA-16, PLAN-81 D2). 같은 date로 다시 돌리려면 run={아무 값}을 더 준다
@Configuration(proxyBeanMethods = false)
public class HolidayJobConfig {

    public static final String JOB_NAME = "holidayJob";
    public static final String STEP_NAME = "holidayStep";

    @Bean
    public Step holidayStep(JobRepository jobRepository, HolidaySource source, HolidayRepository repository) {
        return new StepBuilder(STEP_NAME, jobRepository).tasklet(new HolidayTasklet(source, repository)).build();
    }

    @Bean
    public Job holidayJob(JobRepository jobRepository, Step holidayStep, AdminAlert adminAlert) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .validator(parameters -> JobParameterDates.required(parameters, HolidayTasklet.PARAM_DATE))
                .start(holidayStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }
}
