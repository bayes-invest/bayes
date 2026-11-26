package bayes.module.classifier;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.DisclosureTypeRule;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.port.DisclosureClassificationRepository;
import bayes.domain.disclosure.port.DisclosureTypeRepository;
import bayes.domain.event.DisclosureClassifiedEvent;
import bayes.fixture.DisclosureFixtureSaver;
import bayes.module.classifier.service.ClassifyCommandService;
import bayes.persistence.JdbcDisclosureTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import({StoppedPollingConfig.class, DisclosureFixtureSaver.class,
        DisclosureClassifyServiceIntegrationTest.Probes.class})
class DisclosureClassifyServiceIntegrationTest {

    private static final String RCEPT_NO = "20261116900001";

    private final ClassifyCommandService service;
    private final DisclosureClassificationRepository disclosures;
    private final DisclosureFixtureSaver saver;
    private final JdbcTemplate jdbc;
    private final Probes probes;

    DisclosureClassifyServiceIntegrationTest(
            ClassifyCommandService service,
            DisclosureClassificationRepository disclosures,
            DisclosureFixtureSaver saver,
            JdbcTemplate jdbc,
            Probes probes) {
        this.service = service;
        this.disclosures = disclosures;
        this.saver = saver;
        this.jdbc = jdbc;
        this.probes = probes;
    }

    @BeforeEach
    void 공시_원장과_탐침을_비운다() {
        jdbc.update("DELETE FROM disclosure");
        probes.events.clear();
        probes.bumpVersionOf.set(null);
    }

    private Disclosure 다시_읽는다(String rceptNo) {
        return disclosures.findByRceptNo(rceptNo).orElseThrow();
    }

    @Nested
    @DisplayName("수집된 공시를 분류하면")
    @Tag("REQ-CLS-01")
    class Classify {

        @Test
        void 유형이_붙고_CLASSIFIED가_되며_분류_이벤트가_한_번_나간다() {
            // given
            saver.수집(RCEPT_NO, "주요사항보고서(유상증자결정)");

            // when
            service.classify(RCEPT_NO);

            // then
            Disclosure saved = 다시_읽는다(RCEPT_NO);
            assertSoftly(s -> {
                s.assertThat(saved.getProcessingStage()).isEqualTo(ProcessingStage.CLASSIFIED);
                s.assertThat(saved.getTypeCode()).isEqualTo(DisclosureTypeCode.RIGHTS_ISSUE);
                s.assertThat(probes.events).containsExactly(new DisclosureClassifiedEvent(RCEPT_NO, true));
            });
        }

        @Test
        void 맞는_유형이_없으면_OTHER로_분류한다() {
            // given
            saver.수집(RCEPT_NO, "유상증자결정(종속회사의주요경영사항)");

            // when
            service.classify(RCEPT_NO);

            // then
            assertThat(다시_읽는다(RCEPT_NO).getTypeCode()).isEqualTo(DisclosureTypeCode.OTHER);
        }
    }

    @Nested
    @DisplayName("같은 공시를 다시 받으면")
    @Tag("REQ-BASE-42")
    class Idempotent {

        @Test
        void 두_번째는_아무것도_하지_않는다() {
            // given
            saver.수집(RCEPT_NO, "주요사항보고서(유상증자결정)");
            service.classify(RCEPT_NO);
            Disclosure afterFirst = 다시_읽는다(RCEPT_NO);

            // when
            service.classify(RCEPT_NO);

            // then
            Disclosure afterSecond = 다시_읽는다(RCEPT_NO);
            assertSoftly(s -> {
                s.assertThat(probes.events).hasSize(1);
                s.assertThat(afterSecond.getVersion()).isEqualTo(afterFirst.getVersion());
                s.assertThat(afterSecond.getStageUpdatedAt()).isEqualTo(afterFirst.getStageUpdatedAt());
            });
        }

        @Test
        void 없는_접수번호는_아무것도_하지_않는다() {
            // when
            service.classify(RCEPT_NO);

            // then
            assertThat(probes.events).isEmpty();
        }
    }

    @Nested
    @DisplayName("백필 공시를 받으면")
    @Tag("REQ-BASE-49")
    class Backfilled {

        @Test
        void 건드리지_않는다() {
            // given
            saver.백필(RCEPT_NO, "주요사항보고서(유상증자결정)");

            // when
            service.classify(RCEPT_NO);

            // then
            Disclosure saved = 다시_읽는다(RCEPT_NO);
            assertSoftly(s -> {
                s.assertThat(saved.getProcessingStage()).isEqualTo(ProcessingStage.BACKFILLED);
                s.assertThat(saved.getTypeCode()).isNull();
                s.assertThat(saved.getVersion()).isZero();
                s.assertThat(probes.events).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("정정 공시를 분류하면")
    @Tag("REQ-COL-25")
    @Tag("REQ-CLS-35")
    class Correction {

        @Test
        void 같은_회사_같은_유형의_원_공시와_잇고_알리지_않는다() {
            // given
            saver.수집("20261110000001", "주요사항보고서(유상증자결정)");
            service.classify("20261110000001");
            probes.events.clear();
            saver.수집(RCEPT_NO, "[기재정정]주요사항보고서(유상증자결정)");

            // when
            service.classify(RCEPT_NO);

            // then
            Disclosure saved = 다시_읽는다(RCEPT_NO);
            assertSoftly(s -> {
                s.assertThat(saved.getOriginalRceptNo()).isEqualTo("20261110000001");
                s.assertThat(saved.getTypeCode()).isEqualTo(DisclosureTypeCode.RIGHTS_ISSUE);
                s.assertThat(probes.events).containsExactly(new DisclosureClassifiedEvent(RCEPT_NO, false));
            });
        }

        @Test
        void 원_공시가_없으면_잇지_않고_분류만_한다() {
            // given
            saver.수집("20261110000001", DisclosureFixtureSaver.OTHER_CORP_CODE, "주요사항보고서(유상증자결정)");
            service.classify("20261110000001");
            saver.수집(RCEPT_NO, "[기재정정]주요사항보고서(유상증자결정)");

            // when
            service.classify(RCEPT_NO);

            // then
            Disclosure saved = 다시_읽는다(RCEPT_NO);
            assertSoftly(s -> {
                s.assertThat(saved.getProcessingStage()).isEqualTo(ProcessingStage.CLASSIFIED);
                s.assertThat(saved.getOriginalRceptNo()).isNull();
            });
        }

        @Test
        void OTHER로_분류된_정정_공시는_원_공시를_찾지_않는다() {
            // given
            saver.수집("20261110000001", "유상증자결정(종속회사의주요경영사항)");
            service.classify("20261110000001");
            saver.수집(RCEPT_NO, "[기재정정]유상증자결정(종속회사의주요경영사항)");

            // when
            service.classify(RCEPT_NO);

            // then
            assertThat(다시_읽는다(RCEPT_NO).getOriginalRceptNo()).isNull();
        }
    }

    @Nested
    @DisplayName("읽은 뒤 다른 처리가 먼저 저장하면")
    @Tag("REQ-BASE-43")
    class VersionConflict {

        @Test
        void 저장하지_않고_이벤트도_없다() {
            // given
            saver.수집(RCEPT_NO, "주요사항보고서(유상증자결정)");
            probes.bumpVersionOf.set(RCEPT_NO);

            // when
            service.classify(RCEPT_NO);

            // then
            Disclosure saved = 다시_읽는다(RCEPT_NO);
            assertSoftly(s -> {
                s.assertThat(saved.getProcessingStage()).isEqualTo(ProcessingStage.COLLECTED);
                s.assertThat(saved.getTypeCode()).isNull();
                s.assertThat(saved.getVersion()).isEqualTo(1L);
                s.assertThat(probes.events).isEmpty();
            });
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {

        private final Queue<DisclosureClassifiedEvent> events = new ConcurrentLinkedQueue<>();
        private final AtomicReference<String> bumpVersionOf = new AtomicReference<>();

        @EventListener
        void on(DisclosureClassifiedEvent event) {
            events.add(event);
        }

        // 서비스가 공시를 읽은 뒤 규칙을 읽는 시점에 다른 처리가 먼저 저장한 것처럼 버전을 올린다
        @Bean
        @Primary
        DisclosureTypeRepository versionBumpingTypes(JdbcDisclosureTypeRepository types, JdbcTemplate jdbc) {
            return () -> {
                String rceptNo = bumpVersionOf.get();
                if (rceptNo != null) {
                    jdbc.update("UPDATE disclosure SET version = version + 1 WHERE rcept_no = ?", rceptNo);
                }
                List<DisclosureTypeRule> rules = types.findAll();
                return rules;
            };
        }
    }
}
