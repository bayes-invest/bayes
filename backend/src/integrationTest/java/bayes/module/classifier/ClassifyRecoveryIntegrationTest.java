package bayes.module.classifier;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.StubDocumentConfig;
import bayes.app.server.ServerApplication;
import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.port.DisclosureClassificationRepository;
import bayes.domain.notify.port.AdminAlert;
import bayes.fixture.DisclosureFixtureSaver;
import bayes.module.classifier.service.RecoveryCommandService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import({StoppedPollingConfig.class, StubDocumentConfig.class, DisclosureFixtureSaver.class,
        ClassifyRecoveryIntegrationTest.Probes.class})
class ClassifyRecoveryIntegrationTest {

    // RawDisclosureFixture의 접수일(2026-11-05) 정오
    private static final Instant NOW = Instant.parse("2026-11-05T03:00:00Z");
    private static final String RCEPT_NO = "20261105800001";
    private static final String REPORT_NM = "주요사항보고서(유상증자결정)";

    private final RecoveryCommandService service;
    private final DisclosureClassificationRepository disclosures;
    private final DisclosureFixtureSaver saver;
    private final JdbcTemplate jdbc;
    private final StubDocumentConfig.StubDocuments documents;
    private final Probes probes;

    ClassifyRecoveryIntegrationTest(
            RecoveryCommandService service,
            DisclosureClassificationRepository disclosures,
            DisclosureFixtureSaver saver,
            JdbcTemplate jdbc,
            StubDocumentConfig.StubDocuments documents,
            Probes probes) {
        this.service = service;
        this.disclosures = disclosures;
        this.saver = saver;
        this.jdbc = jdbc;
        this.documents = documents;
        this.probes = probes;
    }

    @BeforeEach
    void 공시_원장과_대역을_비운다() {
        jdbc.update("DELETE FROM disclosure");
        documents.초기화();
        probes.alerts.clear();
    }

    private void 정체시킨다(int minutes, int retryCount) {
        jdbc.update("UPDATE disclosure SET stage_updated_at = ?, retry_count = ? WHERE rcept_no = ?",
                NOW.minus(Duration.ofMinutes(minutes)).atOffset(ZoneOffset.UTC), retryCount, RCEPT_NO);
    }

    private Disclosure 다시_읽는다() {
        return disclosures.findByRceptNo(RCEPT_NO).orElseThrow();
    }

    private static boolean 기다린다(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(50);
        }
        return condition.getAsBoolean();
    }

    @Nested
    @DisplayName("당일 접수된 정체 공시는")
    @Tag("REQ-BASE-47")
    class Today {

        @Test
        void 이벤트로_다시_보내_분류를_마친다() throws Exception {
            // given
            saver.수집(RCEPT_NO, REPORT_NM);
            정체시킨다(5, 0);

            // when
            service.recoverCollected();

            // then
            assertThat(기다린다(() -> 다시_읽는다().getProcessingStage() == ProcessingStage.CLASSIFIED)).isTrue();
            assertSoftly(s -> {
                s.assertThat(다시_읽는다().getRetryCount()).isEqualTo(1);
                s.assertThat(probes.alerts).isEmpty();
            });
        }

        @Test
        void 아직_정체가_아니면_건드리지_않는다() {
            // given
            saver.수집(RCEPT_NO, REPORT_NM);
            정체시킨다(3, 0);

            // when
            service.recoverCollected();

            // then
            assertSoftly(s -> {
                s.assertThat(다시_읽는다().getRetryCount()).isZero();
                s.assertThat(documents.호출된_접수번호()).isEmpty();
            });
        }

        @Test
        @Tag("REQ-BASE-48")
        void 두_번_다시_시도한_공시는_세_번째까지_시도한다() throws Exception {
            // given
            documents.응답(rceptNo -> {
                throw new ExternalSourceException(ErrorCode.EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                        "013");
            });
            saver.수집(RCEPT_NO, REPORT_NM);
            정체시킨다(5, 2);

            // when
            service.recoverCollected();

            // then
            assertThat(기다린다(() -> !documents.호출된_접수번호().isEmpty())).isTrue();
            assertSoftly(s -> {
                s.assertThat(다시_읽는다().getProcessingStage()).isEqualTo(ProcessingStage.COLLECTED);
                s.assertThat(다시_읽는다().getRetryCount()).isEqualTo(3);
                s.assertThat(probes.alerts).isEmpty();
            });
        }

        @Test
        @Tag("REQ-BASE-48")
        void 세_번_다시_시도한_공시는_FAILED가_되고_관리자에게_한_번_알린다() {
            // given
            saver.수집(RCEPT_NO, REPORT_NM);
            정체시킨다(5, 3);

            // when
            service.recoverCollected();
            service.recoverCollected();

            // then
            assertSoftly(s -> {
                s.assertThat(다시_읽는다().getProcessingStage()).isEqualTo(ProcessingStage.FAILED);
                s.assertThat(documents.호출된_접수번호()).isEmpty();
                s.assertThat(probes.alerts).hasSize(1);
                s.assertThat(probes.alerts.getFirst()).contains(RCEPT_NO);
            });
        }
    }

    @Nested
    @DisplayName("복구 대상이 아니면")
    class NotTarget {

        @Test
        @Tag("REQ-BASE-47")
        void 접수일이_지난_공시는_다시_시도하지_않고_FAILED가_된다() {
            // given
            saver.수집(RCEPT_NO, REPORT_NM);
            정체시킨다(5, 0);
            jdbc.update("UPDATE disclosure SET rcept_dt = DATE '2026-11-04'");

            // when
            service.recoverCollected();

            // then
            assertSoftly(s -> {
                s.assertThat(다시_읽는다().getProcessingStage()).isEqualTo(ProcessingStage.FAILED);
                s.assertThat(documents.호출된_접수번호()).isEmpty();
                s.assertThat(probes.alerts).hasSize(1);
            });
        }

        @Test
        @Tag("REQ-BASE-49")
        void 백필_공시는_건드리지_않는다() {
            // given
            saver.백필(RCEPT_NO, REPORT_NM);
            정체시킨다(60, 0);

            // when
            service.recoverCollected();

            // then
            assertSoftly(s -> {
                s.assertThat(다시_읽는다().getProcessingStage()).isEqualTo(ProcessingStage.BACKFILLED);
                s.assertThat(다시_읽는다().getVersion()).isZero();
                s.assertThat(probes.alerts).isEmpty();
            });
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {

        private final List<String> alerts = new CopyOnWriteArrayList<>();

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));
        }

        @Bean
        @Primary
        AdminAlert recordingAlert() {
            return (level, title, detail) -> alerts.add(title + " " + detail);
        }
    }
}
