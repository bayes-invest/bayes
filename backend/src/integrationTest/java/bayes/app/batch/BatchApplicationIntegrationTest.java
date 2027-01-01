package bayes.app.batch;

import bayes.BayesIntegrationTest;
import bayes.app.batch.backfill.BackfillJobConfig;
import bayes.app.batch.classify.DisclosureClassifyJobConfig;
import bayes.app.batch.detail.DetailBackfillJobConfig;
import bayes.app.batch.holiday.HolidayJobConfig;
import bayes.app.batch.master.StockMasterJobConfig;
import bayes.app.batch.partition.PartitionJobConfig;
import bayes.app.batch.price.PriceJobConfig;
import bayes.app.batch.stats.StatsJobConfig;
import bayes.client.publicdata.PublicDataMarketDataSource;
import bayes.domain.market.port.MarketDataSource;
import bayes.module.collector.scheduler.CollectorPollScheduler;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.Job;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.config.TaskManagementConfigUtils;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@BayesIntegrationTest
@Tag("REQ-BASE-09")
@Tag("REQ-ARCH-21")
class BatchApplicationIntegrationTest {

    private final ApplicationContext context;

    BatchApplicationIntegrationTest(ApplicationContext context) {
        this.context = context;
    }

    @Test
    void BatchApplication으로_기동하면_Clock_빈은_하나이고_Asia_Seoul이다() {
        // when
        Map<String, Clock> clocks = context.getBeansOfType(Clock.class);

        // then
        assertThat(clocks).hasSize(1);
        assertThat(clocks.values().iterator().next().getZone()).isEqualTo(ZoneId.of("Asia/Seoul"));
    }

    @Test
    void 기동한_애플리케이션은_BatchApplication이다() {
        // when & then
        assertThat(context.getBeansWithAnnotation(SpringBootApplication.class))
                .containsOnlyKeys("batchApplication");
    }

    @Test
    @Tag("REQ-BASE-07")
    void BatchApplication에는_스케줄링도_수집_스케줄러도_없다() {
        // when & then
        assertThat(context.containsBean(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME)).isFalse();
        assertThat(context.getBeansOfType(CollectorPollScheduler.class)).isEmpty();
    }

    @Test
    @Tag("REQ-COL-29")
    @Tag("REQ-DATA-14")
    @Tag("REQ-DB-03")
    @Tag("REQ-STAT-27")
    void BatchApplication에는_공시_백필과_가격_마스터_파티션_유형_상세_통계_휴일_잡이_등록된다() {
        // when & then
        assertThat(context.getBeansOfType(Job.class)).containsOnlyKeys(BackfillJobConfig.JOB_NAME,
                PriceJobConfig.DAILY_JOB_NAME, PriceJobConfig.BACKFILL_JOB_NAME, StockMasterJobConfig.JOB_NAME,
                PartitionJobConfig.JOB_NAME, DisclosureClassifyJobConfig.JOB_NAME, DetailBackfillJobConfig.JOB_NAME,
                StatsJobConfig.DAILY_JOB_NAME,
                StatsJobConfig.EVENT_RETURN_JOB_NAME, StatsJobConfig.TYPE_STAT_JOB_NAME, HolidayJobConfig.JOB_NAME);
    }

    @Test
    @Tag("REQ-DATA-14")
    void BatchApplication에는_공공데이터포털_가격_출처가_하나_연결된다() {
        // when & then
        assertThat(context.getBeansOfType(MarketDataSource.class).values())
                .singleElement()
                .isInstanceOf(PublicDataMarketDataSource.class);
    }

    @Test
    @Tag("REQ-COL-29")
    void 잡은_기동할_때_자동으로_돌지_않는다() {
        // when & then
        assertThat(context.getEnvironment().getProperty("spring.batch.job.enabled", Boolean.class)).isFalse();
    }
}
