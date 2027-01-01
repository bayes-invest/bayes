package bayes.app.batch.detail;

import bayes.BayesIntegrationTest;
import bayes.StubDocumentConfig;
import bayes.StubDocumentConfig.StubDocuments;
import bayes.app.batch.BatchApplication;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.event.DisclosureClassifiedEvent;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import bayes.fixture.DisclosureFixtureSaver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_NOT_FOUND;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static bayes.module.classifier.fixture.DisclosureDocumentFixture.원문;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 묶음 크기 2에 대상 3건이라 두 번에 나눠 읽는다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Import({DisclosureFixtureSaver.class, StubDocumentConfig.class,
        DisclosureDetailBackfillJobIntegrationTest.Probes.class})
@TestPropertySource(properties = "detail-backfill.chunk-size=2")
@RecordApplicationEvents
@Tag("REQ-STAT-29")
class DisclosureDetailBackfillJobIntegrationTest {

    private static final String RIGHTS = "20211201000001";
    private static final String BUYBACK = "20211201000002";
    private static final String CB = "20211202000001";
    private static final String CORRECTION = "20211202000002";
    private static final String CANCEL = "20211203000001";
    private static final String COLLECTED = "20261116000001";
    private static final String TYPES = "RIGHTS_ISSUE+CB_ISSUE+BUYBACK";

    private final JobOperator jobOperator;
    private final Job job;
    private final DisclosureFixtureSaver saver;
    private final StubDocuments documents;
    private final JdbcTemplate jdbc;
    private final Probes probes;

    DisclosureDetailBackfillJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(DetailBackfillJobConfig.JOB_NAME) Job job,
            DisclosureFixtureSaver saver,
            StubDocuments documents,
            JdbcTemplate jdbc,
            Probes probes) {
        this.jobOperator = jobOperator;
        this.job = job;
        this.saver = saver;
        this.documents = documents;
        this.jdbc = jdbc;
        this.probes = probes;
    }

    @BeforeEach
    void 대상_세_건과_대상이_아닌_세_건을_준비한다() {
        비운다();
        probes.alerts.clear();
        documents.초기화();
        documents.응답(DisclosureDetailBackfillJobIntegrationTest::녹화한_원문);

        saver.백필(RIGHTS, "주요사항보고서(유상증자결정)");
        saver.백필(BUYBACK, "주요사항보고서(자기주식취득결정)");
        saver.백필(CB, "주요사항보고서(전환사채권발행결정)");
        saver.백필(CORRECTION, "[기재정정]주요사항보고서(유상증자결정)");
        saver.백필(CANCEL, "주식소각결정");
        saver.수집(COLLECTED, "주요사항보고서(유상증자결정)");
        유형을_정한다("RIGHTS_ISSUE", RIGHTS, CORRECTION, COLLECTED);
        유형을_정한다("BUYBACK", BUYBACK);
        유형을_정한다("CB_ISSUE", CB);
        유형을_정한다("STOCK_CANCEL", CANCEL);
    }

    @AfterEach
    void 비운다() {
        jdbc.update("DELETE FROM disclosure");
    }

    private void 유형을_정한다(String type, String... rceptNos) {
        for (String rceptNo : rceptNos) {
            jdbc.update("UPDATE disclosure SET type_code = ? WHERE rcept_no = ?", type, rceptNo);
        }
    }

    private static String 녹화한_원문(String rceptNo) {
        return switch (rceptNo) {
            case BUYBACK -> 원문("buyback-direct.xml");
            case CB -> 원문("cb-issue.xml");
            default -> 원문("rights-issue.xml");
        };
    }

    private void 한_건만_실패한다(String failing, ErrorCode errorCode) {
        documents.응답(rceptNo -> {
            if (rceptNo.equals(failing)) {
                throw 실패(errorCode);
            }
            return 녹화한_원문(rceptNo);
        });
    }

    private static ExternalSourceException 실패(ErrorCode errorCode) {
        return new ExternalSourceException(errorCode, ExternalSource.DART, false, null, null);
    }

    private static JobParameters 파라미터(String types) {
        return new JobParametersBuilder().addString(DetailBackfillJobParameters.PARAM_TYPES, types)
                .addString(DetailBackfillJobParameters.PARAM_RUN, UUID.randomUUID().toString())
                .toJobParameters();
    }

    private JobExecution 실행한다() throws Exception {
        return jobOperator.start(job, 파라미터(TYPES));
    }

    private Map<String, Object> 공시(String rceptNo) {
        return jdbc.queryForMap(
                "SELECT sub_type, confidence, facts::text AS facts, processing_stage FROM disclosure WHERE rcept_no = ?",
                rceptNo);
    }

    private List<String> 채운_공시() {
        return jdbc.queryForList("SELECT rcept_no FROM disclosure WHERE confidence IS NOT NULL ORDER BY rcept_no",
                String.class);
    }

    @Nested
    @DisplayName("세 유형을 채우면")
    class Fill {

        @Test
        @Tag("REQ-CLS-12")
        void 백필한_원본_공시에만_세부_유형과_숫자를_채우고_처리_단계는_그대로다() throws Exception {
            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(채운_공시()).containsExactly(RIGHTS, BUYBACK, CB);
                s.assertThat(공시(RIGHTS))
                        .containsEntry("sub_type", "THIRD_PARTY")
                        .containsEntry("confidence", "CERTAIN")
                        .containsEntry("processing_stage", "BACKFILLED");
                s.assertThat((String) 공시(RIGHTS).get("facts")).contains("999999675");
                s.assertThat(공시(BUYBACK)).containsEntry("sub_type", "DIRECT");
                s.assertThat(공시(CB)).containsEntry("sub_type", "PRIVATE");
                s.assertThat(probes.alerts).isEmpty();
            });
        }

        @Test
        @Tag("REQ-BASE-44")
        void 원문을_받는_동안_DB_연결을_잡지_않는다() throws Exception {
            // given
            Queue<Boolean> connectionHeld = new ConcurrentLinkedQueue<>();
            documents.응답(rceptNo -> {
                connectionHeld.add(TransactionSynchronizationManager.hasResource(jdbc.getDataSource()));
                return 녹화한_원문(rceptNo);
            });

            // when
            실행한다();

            // then
            assertThat(connectionHeld).hasSize(3).containsOnly(false);
        }

        @Test
        @Tag("REQ-BASE-49")
        void 분류_이벤트를_내지_않는다(ApplicationEvents events) throws Exception {
            // when
            실행한다();

            // then
            assertThat(events.stream(DisclosureClassifiedEvent.class)).isEmpty();
        }

        @Test
        void 다시_돌리면_채운_공시는_부르지_않고_값이_그대로다() throws Exception {
            // given
            실행한다();
            List<Map<String, Object>> first = jdbc.queryForList("SELECT * FROM disclosure ORDER BY rcept_no");

            // when
            JobExecution again = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(again.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(documents.호출된_접수번호()).containsExactly(RIGHTS, BUYBACK, CB);
                s.assertThat(jdbc.queryForList("SELECT * FROM disclosure ORDER BY rcept_no").toString())
                        .isEqualTo(first.toString());
            });
        }
    }

    @Nested
    @DisplayName("원문을 읽지 못하면")
    class Failures {

        @Test
        @Tag("REQ-CLS-30")
        void 원문이_없는_공시는_UNCERTAIN으로_남기고_수를_알리며_다시_부르지_않는다() throws Exception {
            // given
            한_건만_실패한다(RIGHTS, EXTERNAL_NOT_FOUND);

            // when
            JobExecution execution = 실행한다();
            실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(공시(RIGHTS))
                        .containsEntry("sub_type", null)
                        .containsEntry("confidence", "UNCERTAIN")
                        .containsEntry("facts", null);
                s.assertThat(documents.호출된_접수번호()).containsExactly(RIGHTS, BUYBACK, CB);
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ").contains("noDocument=1"));
            });
        }

        @Test
        void 깨진_응답은_건너뛰고_수를_알리며_다음_실행에서_다시_부른다() throws Exception {
            // given
            한_건만_실패한다(RIGHTS, EXTERNAL_BAD_RESPONSE);

            // when
            JobExecution execution = 실행한다();
            List<String> afterFirst = 채운_공시();
            documents.응답(DisclosureDetailBackfillJobIntegrationTest::녹화한_원문);
            실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(afterFirst).containsExactly(BUYBACK, CB);
                s.assertThat(채운_공시()).containsExactly(RIGHTS, BUYBACK, CB);
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ").contains("skipped=1"));
            });
        }

        @Test
        void 깨진_응답이_열_번_이어지면_잡이_실패한다() throws Exception {
            // given
            for (int i = 1; i <= 10; i++) {
                String rceptNo = String.format("202112100000%02d", i);
                saver.백필(rceptNo, "주요사항보고서(유상증자결정)");
                유형을_정한다("RIGHTS_ISSUE", rceptNo);
            }
            documents.응답(rceptNo -> {
                throw 실패(EXTERNAL_BAD_RESPONSE);
            });

            // when
            JobExecution execution = 실행한다();

            // then
            assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
            assertThat(documents.호출된_접수번호()).hasSize(10);
        }

        @Test
        @Tag("REQ-STAT-28")
        void 일시_장애면_앞서_채운_값은_남기고_잡이_실패한다() throws Exception {
            // given
            한_건만_실패한다(BUYBACK, EXTERNAL_UNAVAILABLE);

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
                s.assertThat(채운_공시()).containsExactly(RIGHTS);
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("ERROR ").contains("EXT-003"));
            });
        }

        @Test
        @Tag("REQ-PRE-01")
        void 호출_한도_초과면_멈추고_남은_수를_알린다() throws Exception {
            // given
            한_건만_실패한다(BUYBACK, EXTERNAL_RATE_LIMITED);

            // when
            JobExecution execution = 실행한다();

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.STOPPED);
                s.assertThat(채운_공시()).containsExactly(RIGHTS);
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).startsWith("WARN ")
                                .contains("RATE_LIMITED")
                                .contains("remaining=2"));
            });
        }
    }

    @Nested
    @DisplayName("호출 상한이 2건이면")
    @TestPropertySource(properties = "detail-backfill.call-budget=2")
    @Tag("REQ-PRE-01")
    class Budget {

        @Test
        void 두_건만_채우고_멈춘_뒤_같은_파라미터로_다시_돌리면_나머지를_채운다() throws Exception {
            // given
            JobParameters parameters = 파라미터(TYPES);

            // when
            JobExecution stopped = jobOperator.start(job, parameters);
            List<String> afterStop = 채운_공시();
            JobExecution resumed = jobOperator.start(job, parameters);

            // then
            assertSoftly(s -> {
                s.assertThat(stopped.getStatus()).isEqualTo(BatchStatus.STOPPED);
                s.assertThat(afterStop).containsExactly(RIGHTS, BUYBACK);
                s.assertThat(resumed.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(documents.호출된_접수번호()).containsExactly(RIGHTS, BUYBACK, CB);
                s.assertThat(probes.alerts)
                        .singleElement()
                        .satisfies(alert -> assertThat(alert).contains("CALL_BUDGET").contains("remaining=1"));
            });
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "+", "OTHER", "RIGHTS_ISSUE+NO_SUCH_TYPE"})
    void 유형이_없거나_틀리면_실행하지_않고_거절한다(String types) {
        // when & then
        assertThatThrownBy(() -> jobOperator.start(job, 파라미터(types)))
                .isInstanceOf(InvalidJobParametersException.class);
        assertThat(documents.호출된_접수번호()).isEmpty();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {

        private final Queue<String> alerts = new ConcurrentLinkedQueue<>();

        @Bean
        @Primary
        AdminAlert recordingAdminAlert() {
            return (AlertLevel level, String title, String detail) -> alerts.add(level + " " + title + " " + detail);
        }
    }
}
