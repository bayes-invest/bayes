package bayes.app.batch.partition;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Tag("REQ-DB-11")
class PartitionJobIntegrationTest {

    // V3가 2020~2027을 만든다. 이 테스트가 만든 파티션은 끝나면 지운다
    private static final String YEAR = "2099";
    private static final String PARTITION = "daily_price_2099";

    private final JobOperator jobOperator;
    private final Job partitionJob;
    private final JdbcTemplate jdbc;

    PartitionJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(PartitionJobConfig.JOB_NAME) Job partitionJob,
            JdbcTemplate jdbc) {
        this.jobOperator = jobOperator;
        this.partitionJob = partitionJob;
        this.jdbc = jdbc;
    }

    @BeforeEach
    @AfterEach
    void 테스트_파티션을_지운다() {
        jdbc.execute("DROP TABLE IF EXISTS " + PARTITION);
    }

    private JobExecution 실행한다(String year) throws Exception {
        return jobOperator.start(partitionJob, new JobParametersBuilder().addString("year", year)
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters());
    }

    private String 파티션_범위() {
        return jdbc.queryForObject("""
                SELECT pg_get_expr(c.relpartbound, c.oid)
                FROM pg_class c
                JOIN pg_inherits i ON i.inhrelid = c.oid
                WHERE i.inhparent = 'daily_price'::regclass AND c.relname = ?
                """, String.class, PARTITION);
    }

    @Test
    void 그_해의_1월_1일부터_다음_해_1월_1일_전까지_파티션을_만들고_그_해_행은_그_파티션에_들어간다() throws Exception {
        // when
        JobExecution execution = 실행한다(YEAR);
        jdbc.update("""
                INSERT INTO daily_price (stock_code, trade_date, market, close, change, volume)
                VALUES ('005930', DATE '2099-12-31', 'KOSPI', 1, 0, 0)
                """);

        // then
        assertSoftly(s -> {
            s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            s.assertThat(파티션_범위()).isEqualTo("FOR VALUES FROM ('2099-01-01') TO ('2100-01-01')");
            s.assertThat(jdbc.queryForObject(
                    "SELECT tableoid::regclass::text FROM daily_price WHERE trade_date = DATE '2099-12-31'",
                    String.class)).isEqualTo(PARTITION);
        });
    }

    @Test
    void 이미_있는_연도로_다시_실행해도_성공한다() throws Exception {
        // given
        실행한다(YEAR);

        // when
        JobExecution again = 실행한다(YEAR);

        // then
        assertThat(again.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void 지난_연도는_실행하지_않고_거절한다() {
        // when & then
        assertThatThrownBy(() -> 실행한다("2020")).isInstanceOf(InvalidJobParametersException.class);
    }
}
