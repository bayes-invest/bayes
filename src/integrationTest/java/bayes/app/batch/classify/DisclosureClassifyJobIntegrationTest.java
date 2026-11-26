package bayes.app.batch.classify;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.fixture.DisclosureFixtureSaver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 청크 크기 2에 공시 5건이라 청크 3번에 나눠 읽는다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Import(DisclosureFixtureSaver.class)
@TestPropertySource(properties = "classify-batch.chunk-size=2")
@Tag("REQ-CLS-01")
@Tag("REQ-STAT-31")
class DisclosureClassifyJobIntegrationTest {

    private static final String SELECT_ROWS = "SELECT rcept_no, type_code, processing_stage, version, stage_updated_at FROM disclosure ORDER BY rcept_no";

    private final JobOperator jobOperator;
    private final Job job;
    private final DisclosureFixtureSaver saver;
    private final JdbcTemplate jdbc;

    private String originalBonusRegex;

    DisclosureClassifyJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(DisclosureClassifyJobConfig.JOB_NAME) Job job,
            DisclosureFixtureSaver saver,
            JdbcTemplate jdbc) {
        this.jobOperator = jobOperator;
        this.job = job;
        this.saver = saver;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 공시_다섯_건을_준비한다() {
        jdbc.update("DELETE FROM disclosure");
        originalBonusRegex = jdbc.queryForObject(
                "SELECT name_regex FROM disclosure_type WHERE type_code = 'BONUS_ISSUE'", String.class);
        saver.백필("20211201000001", "주요사항보고서(유상증자결정)");
        saver.백필("20211201000002", "주요사항보고서(무상증자결정)");
        saver.백필("20211202000001", "주식등의대량보유상황보고서(일반)");
        saver.수집("20261116000001", "단일판매ㆍ공급계약체결");
        saver.수집("20261116000002", "주요사항보고서(유무상증자결정)");
    }

    @AfterEach
    void 바꾼_규칙을_되돌린다() {
        jdbc.update("UPDATE disclosure_type SET name_regex = ? WHERE type_code = 'BONUS_ISSUE'", originalBonusRegex);
    }

    private JobExecution 실행한다() throws Exception {
        return jobOperator.start(job,
                new JobParametersBuilder()
                        .addString(DisclosureClassifyJobConfig.PARAM_RUN, UUID.randomUUID().toString())
                        .toJobParameters());
    }

    private static long 바뀐_행_수(JobExecution execution) {
        return execution.getStepExecutions()
                .iterator()
                .next()
                .getExecutionContext()
                .getLong(DisclosureClassifyTasklet.UPDATED_KEY, 0L);
    }

    @Nested
    @DisplayName("실행하면")
    class Run {

        @Test
        void 청크보다_많은_공시에_유형이_붙고_처리_단계와_버전은_그대로다() throws Exception {
            // given
            List<Map<String, Object>> before = jdbc.queryForList(SELECT_ROWS);

            // when
            JobExecution execution = 실행한다();

            // then
            List<Map<String, Object>> after = jdbc.queryForList(SELECT_ROWS);
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(after)
                        .extracting(row -> row.get("type_code"))
                        .containsExactly("RIGHTS_ISSUE", "BONUS_ISSUE", "MAJOR_STAKE", "SUPPLY_CONTRACT", "OTHER");
                s.assertThat(after)
                        .extracting(row -> row.get("processing_stage"), row -> row.get("version"),
                                row -> row.get("stage_updated_at"))
                        .containsExactlyElementsOf(before.stream()
                                .map(row -> org.assertj.core.groups.Tuple.tuple(row.get("processing_stage"),
                                        row.get("version"), row.get("stage_updated_at")))
                                .toList());
                s.assertThat(바뀐_행_수(execution)).isEqualTo(5L);
            });
        }

        @Test
        void 다시_실행해도_행과_값이_같고_바뀐_행은_없다() throws Exception {
            // given
            실행한다();
            List<Map<String, Object>> first = jdbc.queryForList(SELECT_ROWS);

            // when
            JobExecution second = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(jdbc.queryForList(SELECT_ROWS)).isEqualTo(first);
                s.assertThat(바뀐_행_수(second)).isZero();
            });
        }

        @Test
        void 규칙의_정규식을_바꾸고_다시_실행하면_바뀐_행만_갱신한다() throws Exception {
            // given
            실행한다();
            jdbc.update(
                    "UPDATE disclosure_type SET name_regex = '^(\\[[^\\]]+\\])?주요사항보고서\\((유무상증자결정|무상증자결정)\\)$' WHERE type_code = 'BONUS_ISSUE'");

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(바뀐_행_수(execution)).isEqualTo(1L);
                s.assertThat(jdbc.queryForObject("SELECT type_code FROM disclosure WHERE rcept_no = '20261116000002'",
                        String.class)).isEqualTo("BONUS_ISSUE");
            });
        }
    }

    @Nested
    @DisplayName("run 파라미터 없이 실행하면")
    class WithoutRun {

        @Test
        void 실행_기록_없이_거절한다() {
            // when & then
            assertThatThrownBy(() -> jobOperator.start(job, new JobParameters()))
                    .isInstanceOf(InvalidJobParametersException.class);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM disclosure WHERE type_code IS NOT NULL",
                    Integer.class)).isZero();
        }
    }
}
