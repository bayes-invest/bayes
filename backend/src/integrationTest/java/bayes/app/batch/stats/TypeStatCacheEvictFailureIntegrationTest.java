package bayes.app.batch.stats;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.domain.stats.port.TypeStatCache;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// 캐시 무효화 실패를 주입하려고 TypeStatCache를 목으로 바꾼다. 다른 배치 테스트와 컨텍스트를 나눈다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Tag("REQ-STAT-25")
class TypeStatCacheEvictFailureIntegrationTest {

    @MockitoBean
    private TypeStatCache cache;

    private final JobOperator jobOperator;
    private final Job job;
    private final JdbcTemplate jdbc;

    TypeStatCacheEvictFailureIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(StatsJobConfig.TYPE_STAT_JOB_NAME) Job job,
            JdbcTemplate jdbc) {
        this.jobOperator = jobOperator;
        this.job = job;
        this.jdbc = jdbc;
    }

    @BeforeEach
    @AfterEach
    void 비운다() {
        StatsRows.비운다(jdbc);
    }

    @Test
    void 무효화가_실패하면_스텝과_잡이_실패하고_같은_파라미터로_다시_돌리면_완료된다() throws Exception {
        // given: PLAN-54 D3
        doThrow(new RedisConnectionFailureException("redis down")).doNothing().when(cache).evictAll();
        JobParameters parameters = new JobParametersBuilder().addString(StatsJobParameters.PARAM_DATE, "2025-12-31")
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters();

        // when
        JobExecution failed = jobOperator.start(job, parameters);
        JobExecution restarted = jobOperator.start(job, parameters);

        // then
        assertSoftly(s -> {
            s.assertThat(failed.getStatus()).isEqualTo(BatchStatus.FAILED);
            s.assertThat(failed.getStepExecutions())
                    .extracting(StepExecution::getStepName, StepExecution::getStatus)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(StatsJobConfig.TYPE_STAT_STEP_NAME,
                                    BatchStatus.FAILED));
            s.assertThat(restarted.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        });
        verify(cache, times(2)).evictAll();
    }
}
