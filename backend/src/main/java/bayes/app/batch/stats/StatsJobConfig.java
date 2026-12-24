package bayes.app.batch.stats;

import bayes.app.batch.config.BatchJobAlertListener;
import bayes.domain.market.port.TradingCalendar;
import bayes.domain.notify.port.AdminAlert;
import bayes.domain.stats.port.EventReturnRepository;
import bayes.domain.stats.port.PriceHistory;
import bayes.domain.stats.port.TypeStatCache;
import bayes.domain.stats.port.TypeStatRepository;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// 실행(시크릿은 인자로 넘기지 않고 환경변수로만 준다):
//   매일: --spring.batch.job.enabled=true --spring.batch.job.name=dailyStatJob date={전 평일}
//         평일 18:00에 돈다 (REQ-STAT-26, PLAN-70 D1)
//         가격 적재 → D0 확정 → 이벤트 수익률 → 유형 통계. 스텝이 실패하면 뒤 스텝은 돌지 않고,
//         같은 파라미터로 다시 돌리면 실패한 스텝부터 이어간다 (REQ-STAT-27, PLAN-50 D6)
//   백필, 재계산: --spring.batch.job.name=eventReturnJob date={기준일} [recompute=true] [run={아무 값}]
//                 --spring.batch.job.name=typeStatJob date={기준일} [run={아무 값}]
//         recompute=true는 계산 로직을 바꾼 뒤 끝난 사건까지 다시 계산한다
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(StatsBatchProperties.class)
public class StatsJobConfig {

    public static final String DAILY_JOB_NAME = "dailyStatJob";
    public static final String EVENT_RETURN_JOB_NAME = "eventReturnJob";
    public static final String TYPE_STAT_JOB_NAME = "typeStatJob";
    public static final String EVENT_DAY_STEP_NAME = "eventDayStep";
    public static final String EVENT_RETURN_STEP_NAME = "eventReturnStep";
    public static final String TYPE_STAT_STEP_NAME = "typeStatStep";

    @Bean
    public Step eventDayStep(
            JobRepository jobRepository,
            TradingCalendar calendar,
            EventReturnRepository events,
            StatsBatchProperties properties) {
        EventDayTasklet tasklet = new EventDayTasklet(calendar, events, properties);
        return new StepBuilder(EVENT_DAY_STEP_NAME, jobRepository).tasklet(tasklet).listener(tasklet).build();
    }

    @Bean
    public Step eventReturnStep(
            JobRepository jobRepository,
            TradingCalendar calendar,
            PriceHistory history,
            EventReturnRepository events,
            StatsBatchProperties properties) {
        EventReturnTasklet tasklet = new EventReturnTasklet(calendar, history, events, properties);
        return new StepBuilder(EVENT_RETURN_STEP_NAME, jobRepository).tasklet(tasklet).listener(tasklet).build();
    }

    @Bean
    public Step typeStatStep(JobRepository jobRepository, TypeStatRepository stats, TypeStatCache cache) {
        return new StepBuilder(TYPE_STAT_STEP_NAME, jobRepository).tasklet(new TypeStatTasklet(stats, cache)).build();
    }

    @Bean
    public Job dailyStatJob(
            JobRepository jobRepository,
            Step dailyPriceStep,
            Step eventDayStep,
            Step eventReturnStep,
            Step typeStatStep,
            AdminAlert adminAlert,
            Clock clock) {
        return new JobBuilder(DAILY_JOB_NAME, jobRepository).validator(StatsJobParameters.validator(clock))
                .start(dailyPriceStep)
                .next(eventDayStep)
                .next(eventReturnStep)
                .next(typeStatStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }

    @Bean
    public Job eventReturnJob(
            JobRepository jobRepository,
            Step eventDayStep,
            Step eventReturnStep,
            AdminAlert adminAlert,
            Clock clock) {
        return new JobBuilder(EVENT_RETURN_JOB_NAME, jobRepository).validator(StatsJobParameters.validator(clock))
                .start(eventDayStep)
                .next(eventReturnStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }

    @Bean
    public Job typeStatJob(JobRepository jobRepository, Step typeStatStep, AdminAlert adminAlert, Clock clock) {
        return new JobBuilder(TYPE_STAT_JOB_NAME, jobRepository).validator(StatsJobParameters.validator(clock))
                .start(typeStatStep)
                .listener(new BatchJobAlertListener(adminAlert))
                .build();
    }
}
