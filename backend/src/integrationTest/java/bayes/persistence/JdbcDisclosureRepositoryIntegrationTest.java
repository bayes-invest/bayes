package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.BonusIssueFacts;
import bayes.domain.disclosure.BuybackFacts;
import bayes.domain.disclosure.CbIssueFacts;
import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureDetail;
import bayes.domain.disclosure.DisclosureFacts;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTitle;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.MajorStakeFacts;
import bayes.domain.disclosure.MarketCapRatio;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.RightsIssueFacts;
import bayes.domain.disclosure.StockCancelFacts;
import bayes.domain.disclosure.SupplyContractFacts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static bayes.domain.fixture.RawDisclosureFixture.보고서명;
import static bayes.domain.fixture.RawDisclosureFixture.시장구분;
import static bayes.domain.fixture.RawDisclosureFixture.회사_공시;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
class JdbcDisclosureRepositoryIntegrationTest {

    private static final Instant SEEN_AT = Instant.parse("2026-11-16T01:23:45Z");

    private final JdbcDisclosureRepository repository;
    private final JdbcTemplate jdbc;
    private final Clock clock = Clock.fixed(SEEN_AT, ZoneId.of("Asia/Seoul"));

    JdbcDisclosureRepositoryIntegrationTest(JdbcDisclosureRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 공시_원장을_비운다() {
        jdbc.update("DELETE FROM disclosure");
    }

    @Nested
    @DisplayName("마이그레이션을 적용하면")
    @Tag("REQ-DB-01")
    @Tag("REQ-DB-04")
    class Migration {

        @Test
        void V1_V2_V2_1이_차례로_성공으로_적용된다() {
            // when
            List<Map<String, Object>> history = jdbc.queryForList(
                    "SELECT version, success FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank");

            // then
            assertThat(history).extracting(row -> row.get("version"), row -> row.get("success"))
                    .startsWith(org.assertj.core.groups.Tuple.tuple("1", true),
                            org.assertj.core.groups.Tuple.tuple("2", true),
                            org.assertj.core.groups.Tuple.tuple("2.1", true));
        }

        @Test
        void 골격_테이블이_있다() {
            // when
            List<String> tables = jdbc.queryForList(
                    "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);

            // then
            assertThat(tables).contains("shedlock", "batch_job_instance", "batch_job_execution",
                    "batch_job_execution_params", "batch_step_execution", "batch_step_execution_context",
                    "batch_job_execution_context", "disclosure");
        }
    }

    @Nested
    @DisplayName("disclosure 스키마는")
    @Tag("REQ-DB-02")
    @Tag("REQ-DB-07")
    @Tag("REQ-DB-08")
    class Schema {

        @Test
        void 명세의_컬럼을_모두_가진다() {
            // when
            List<String> columns = jdbc.queryForList(
                    "SELECT column_name FROM information_schema.columns WHERE table_name = 'disclosure'", String.class);

            // then
            assertThat(columns).contains("rcept_no", "corp_code", "stock_code", "corp_name", "report_nm", "rcept_dt",
                    "first_seen_at", "is_correction", "original_rcept_no", "type_code", "sub_type", "confidence",
                    "facts", "d0", "processing_stage", "stage_updated_at", "retry_count", "version", "corp_cls");
        }

        @Test
        void 시각_컬럼은_timestamptz다() {
            // when
            List<String> types = jdbc.queryForList(
                    """
                            SELECT data_type FROM information_schema.columns
                            WHERE table_name = 'disclosure' AND column_name IN ('first_seen_at', 'stage_updated_at', 'created_at')
                            """,
                    String.class);

            // then
            assertThat(types).hasSize(3).containsOnly("timestamp with time zone");
        }
    }

    @Nested
    @DisplayName("처리 단계 컬럼은")
    @Tag("REQ-DB-21")
    @Tag("REQ-BASE-45")
    class StageCheck {

        @ParameterizedTest
        @EnumSource(ProcessingStage.class)
        void enum_값은_모두_저장된다(ProcessingStage stage) {
            // given
            repository.insertIfAbsent(Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), clock));

            // when
            int updated = jdbc.update("UPDATE disclosure SET processing_stage = ?", stage.name());

            // then
            assertThat(updated).isEqualTo(1);
        }

        @Test
        void enum에_없는_값은_CHECK_제약에_막힌다() {
            // given
            repository.insertIfAbsent(Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), clock));

            // when & then
            assertThatThrownBy(() -> jdbc.update("UPDATE disclosure SET processing_stage = 'UNKNOWN'"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    @Nested
    @DisplayName("없으면 넣기를 할 때")
    @Tag("REQ-COL-13")
    @Tag("REQ-COL-16")
    class InsertIfAbsent {

        @Test
        void 처음이면_true_같은_접수번호를_다시_넣으면_false다() {
            // given
            Disclosure disclosure = Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), clock);

            // when
            boolean first = repository.insertIfAbsent(disclosure);
            boolean second = repository.insertIfAbsent(disclosure);

            // then
            assertSoftly(s -> {
                s.assertThat(first).isTrue();
                s.assertThat(second).isFalse();
                s.assertThat(jdbc.queryForObject("SELECT count(*) FROM disclosure", Integer.class)).isEqualTo(1);
            });
        }

        @Test
        void 수집_시각과_처리_단계와_정정_여부를_저장한다() {
            // given
            repository.insertIfAbsent(Disclosure.collect(보고서명("[기재정정]주요사항보고서(유상증자결정)   "), clock));

            // when
            Map<String, Object> row = jdbc.queryForMap(
                    "SELECT report_nm, first_seen_at, stage_updated_at, processing_stage, is_correction, retry_count FROM disclosure");

            // then
            assertSoftly(s -> {
                s.assertThat(row.get("report_nm")).isEqualTo("[기재정정]주요사항보고서(유상증자결정)");
                s.assertThat(((Timestamp) row.get("first_seen_at")).toInstant()).isEqualTo(SEEN_AT);
                s.assertThat(((Timestamp) row.get("stage_updated_at")).toInstant()).isEqualTo(SEEN_AT);
                s.assertThat(row.get("processing_stage")).isEqualTo("COLLECTED");
                s.assertThat(row.get("is_correction")).isEqualTo(true);
                s.assertThat(((Number) row.get("retry_count")).intValue()).isZero();
            });
        }
    }

    @Nested
    @DisplayName("상장 구분을 저장할 때")
    @Tag("REQ-DB-07")
    @Tag("REQ-COL-36")
    class CorpCls {

        @Test
        void 백필_공시의_상장_구분과_처리_단계를_저장한다() {
            // given
            repository.insertIfAbsent(Disclosure.backfill(시장구분("20210215000001", "E"), clock));

            // when
            Map<String, Object> row = jdbc
                    .queryForMap("SELECT corp_cls, processing_stage, first_seen_at FROM disclosure");

            // then
            assertSoftly(s -> {
                s.assertThat(row.get("corp_cls")).isEqualTo("E");
                s.assertThat(row.get("processing_stage")).isEqualTo("BACKFILLED");
                s.assertThat(row.get("first_seen_at")).isNull();
            });
        }

        @Test
        void 상장_구분이_없는_행은_NULL로_저장한다() {
            // given
            repository.insertIfAbsent(Disclosure.collect(시장구분("20261113000009", null), clock));

            // when & then
            assertThat(jdbc.queryForMap("SELECT corp_cls FROM disclosure").get("corp_cls")).isNull();
        }
    }

    private static final String CORP = "00126380";
    private static final String OTHER_CORP = "00164779";

    private void 수집해_저장한다(String rceptNo, String corpCode, String reportNm) {
        repository.insertIfAbsent(Disclosure.collect(회사_공시(rceptNo, corpCode, reportNm), clock));
    }

    private void 유형을_넣는다(String rceptNo, DisclosureTypeCode type) {
        jdbc.update("UPDATE disclosure SET type_code = ? WHERE rcept_no = ?", type.name(), rceptNo);
    }

    @Nested
    @DisplayName("분류 결과를 저장할 때")
    @Tag("REQ-BASE-43")
    class UpdateClassified {

        @Test
        void 읽은_버전이면_저장하고_버전을_올린다() {
            // given
            수집해_저장한다("20261113000001", CORP, "주요사항보고서(유상증자결정)");
            Disclosure disclosure = repository.findByRceptNo("20261113000001").orElseThrow();
            disclosure.classify(DisclosureTypeCode.RIGHTS_ISSUE, null, clock);

            // when
            boolean updated = repository.updateClassified(disclosure);

            // then
            Disclosure saved = repository.findByRceptNo("20261113000001").orElseThrow();
            assertSoftly(s -> {
                s.assertThat(updated).isTrue();
                s.assertThat(saved.getProcessingStage()).isEqualTo(ProcessingStage.CLASSIFIED);
                s.assertThat(saved.getTypeCode()).isEqualTo(DisclosureTypeCode.RIGHTS_ISSUE);
                s.assertThat(saved.getStageUpdatedAt()).isEqualTo(SEEN_AT);
                s.assertThat(saved.getVersion()).isEqualTo(disclosure.getVersion() + 1);
            });
        }

        @Test
        void 읽은_뒤_버전이_바뀌었으면_저장하지_않고_false다() {
            // given
            수집해_저장한다("20261113000001", CORP, "주요사항보고서(유상증자결정)");
            Disclosure disclosure = repository.findByRceptNo("20261113000001").orElseThrow();
            jdbc.update("UPDATE disclosure SET version = version + 1 WHERE rcept_no = '20261113000001'");
            disclosure.classify(DisclosureTypeCode.RIGHTS_ISSUE, null, clock);

            // when
            boolean updated = repository.updateClassified(disclosure);

            // then
            assertSoftly(s -> {
                s.assertThat(updated).isFalse();
                s.assertThat(repository.findByRceptNo("20261113000001").orElseThrow().getProcessingStage())
                        .isEqualTo(ProcessingStage.COLLECTED);
            });
        }

        @Test
        void 저장된_필드를_그대로_다시_읽는다() {
            // given
            수집해_저장한다("20261113000001", CORP, "[기재정정]주요사항보고서(유상증자결정)");

            // when
            Disclosure found = repository.findByRceptNo("20261113000001").orElseThrow();

            // then
            assertSoftly(s -> {
                s.assertThat(found.getCorpCode()).isEqualTo(CORP);
                s.assertThat(found.getReportNm()).isEqualTo("[기재정정]주요사항보고서(유상증자결정)");
                s.assertThat(found.isCorrection()).isTrue();
                s.assertThat(found.getFirstSeenAt()).isEqualTo(SEEN_AT);
                s.assertThat(found.getProcessingStage()).isEqualTo(ProcessingStage.COLLECTED);
                s.assertThat(found.getTypeCode()).isNull();
                s.assertThat(found.getVersion()).isZero();
            });
        }

        @Test
        void 없는_접수번호는_빈_값이다() {
            // when & then
            assertThat(repository.findByRceptNo("20261113999999")).isEmpty();
        }
    }

    @Nested
    @DisplayName("상세를 저장하고 읽을 때")
    @Tag("REQ-DB-19")
    class DetailRoundTrip {

        static Stream<Arguments> details() {
            MarketCapRatio ratio = new MarketCapRatio(new BigDecimal("12.3456"), LocalDate.of(2026, 11, 3));
            return Stream.of(
                    arguments(DisclosureTypeCode.RIGHTS_ISSUE, DisclosureSubType.SHAREHOLDER,
                            new RightsIssueFacts(new BigDecimal("300"), new BigDecimal("100"), null,
                                    new BigDecimal("200"), null, null, null, ratio)),
                    arguments(DisclosureTypeCode.CB_ISSUE, DisclosureSubType.PRIVATE,
                            new CbIssueFacts(new BigDecimal("10000000000"), new BigDecimal("2672"), null)),
                    arguments(DisclosureTypeCode.BUYBACK, DisclosureSubType.TRUST,
                            new BuybackFacts(new BigDecimal("1700000000"), ratio)),
                    arguments(DisclosureTypeCode.SUPPLY_CONTRACT, null,
                            new SupplyContractFacts(new BigDecimal("53250200000"), new BigDecimal("16.67"))),
                    arguments(DisclosureTypeCode.STOCK_CANCEL, null,
                            new StockCancelFacts(new BigDecimal("22027527840"), new BigDecimal("999100"), null)),
                    arguments(DisclosureTypeCode.BONUS_ISSUE, null,
                            new BonusIssueFacts(new BigDecimal("0.20"), new BigDecimal("0.3"))),
                    arguments(DisclosureTypeCode.MAJOR_STAKE, DisclosureSubType.DECREASE,
                            MajorStakeFacts.of(new BigDecimal("14.19"), new BigDecimal("15.60"))),
                    arguments(DisclosureTypeCode.MAJOR_STAKE, DisclosureSubType.NEW,
                            MajorStakeFacts.of(new BigDecimal("6.98"), null)));
        }

        @ParameterizedTest
        @MethodSource("details")
        void 유형별_숫자가_그대로다(DisclosureTypeCode type, DisclosureSubType subType, DisclosureFacts facts) {
            // given
            수집해_저장한다("20261113000001", CORP, "주요사항보고서");
            Disclosure disclosure = repository.findByRceptNo("20261113000001").orElseThrow();
            disclosure.classify(type, null, new DisclosureDetail(subType, Confidence.CERTAIN, facts), clock);

            // when
            boolean updated = repository.updateClassified(disclosure);

            // then
            Disclosure found = repository.findByRceptNo("20261113000001").orElseThrow();
            assertSoftly(s -> {
                s.assertThat(updated).isTrue();
                s.assertThat(found.getSubType()).isEqualTo(subType);
                s.assertThat(found.getConfidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(found.getFacts()).isEqualTo(facts);
            });
        }
    }

    @Nested
    @DisplayName("정정 공시의 원 공시를 찾을 때")
    @Tag("REQ-COL-25")
    class OriginalRceptNo {

        @Test
        void 같은_회사_같은_유형_정정_아님_중_앞선_가장_늦은_접수번호다() {
            // given
            수집해_저장한다("20261101000001", CORP, "주요사항보고서(유상증자결정)");
            수집해_저장한다("20261105000001", CORP, "주요사항보고서(유상증자결정)");
            수집해_저장한다("20261106000001", CORP, "[기재정정]주요사항보고서(유상증자결정)");
            수집해_저장한다("20261107000001", OTHER_CORP, "주요사항보고서(유상증자결정)");
            수집해_저장한다("20261108000001", CORP, "주요사항보고서(전환사채권발행결정)");
            수집해_저장한다("20261120000001", CORP, "주요사항보고서(유상증자결정)");
            for (String rceptNo : List.of("20261101000001", "20261105000001", "20261106000001", "20261107000001",
                    "20261120000001")) {
                유형을_넣는다(rceptNo, DisclosureTypeCode.RIGHTS_ISSUE);
            }
            유형을_넣는다("20261108000001", DisclosureTypeCode.CB_ISSUE);

            // when
            Optional<String> original = repository.findOriginalRceptNo(CORP, DisclosureTypeCode.RIGHTS_ISSUE,
                    "20261110000001");

            // then
            assertThat(original).contains("20261105000001");
        }

        @Test
        void 맞는_공시가_없으면_빈_값이다() {
            // given
            수집해_저장한다("20261101000001", OTHER_CORP, "주요사항보고서(유상증자결정)");
            유형을_넣는다("20261101000001", DisclosureTypeCode.RIGHTS_ISSUE);

            // when & then
            assertThat(repository.findOriginalRceptNo(CORP, DisclosureTypeCode.RIGHTS_ISSUE, "20261110000001"))
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("유형 배치로 읽고 쓸 때")
    @Tag("REQ-STAT-31")
    class TypeAssignment {

        @Test
        void 접수번호_순으로_청크를_이어_읽으면_빠지거나_겹치지_않는다() {
            // given
            List<String> rceptNos = List.of("20261101000001", "20261101000002", "20261102000001", "20261103000001",
                    "20261103000002");
            for (String rceptNo : rceptNos.reversed()) {
                수집해_저장한다(rceptNo, CORP, "주식소각결정");
            }

            // when
            List<DisclosureTitle> first = repository.findTitlesAfter(null, 2);
            List<DisclosureTitle> second = repository.findTitlesAfter(first.getLast().rceptNo(), 2);
            List<DisclosureTitle> third = repository.findTitlesAfter(second.getLast().rceptNo(), 2);
            List<DisclosureTitle> fourth = repository.findTitlesAfter(third.getLast().rceptNo(), 2);

            // then
            assertSoftly(s -> {
                s.assertThat(Stream.of(first, second, third).flatMap(List::stream).map(DisclosureTitle::rceptNo))
                        .containsExactlyElementsOf(rceptNos);
                s.assertThat(third).hasSize(1);
                s.assertThat(fourth).isEmpty();
            });
        }

        @Test
        @Tag("REQ-DB-19")
        void 유형이_바뀌면_이전_유형의_상세를_비우고_같으면_남긴다() {
            // given
            for (String rceptNo : List.of("20261101000001", "20261101000002")) {
                수집해_저장한다(rceptNo, CORP, "주요사항보고서");
                Disclosure disclosure = repository.findByRceptNo(rceptNo).orElseThrow();
                disclosure.classify(DisclosureTypeCode.BUYBACK, null, new DisclosureDetail(DisclosureSubType.DIRECT,
                        Confidence.CERTAIN, new BuybackFacts(new BigDecimal("100"), null)), clock);
                repository.updateClassified(disclosure);
            }

            // when
            repository.assignTypes(Map.of("20261101000001", DisclosureTypeCode.CB_ISSUE, "20261101000002",
                    DisclosureTypeCode.BUYBACK));

            // then
            Disclosure changed = repository.findByRceptNo("20261101000001").orElseThrow();
            Disclosure same = repository.findByRceptNo("20261101000002").orElseThrow();
            assertSoftly(s -> {
                s.assertThat(changed.getSubType()).isNull();
                s.assertThat(changed.getConfidence()).isNull();
                s.assertThat(changed.getFacts()).isNull();
                s.assertThat(same.getFacts()).isEqualTo(new BuybackFacts(new BigDecimal("100"), null));
            });
        }

        @Test
        @Tag("REQ-CLS-01")
        void 유형만_바꾸고_값이_같은_행은_쓰지_않는다() {
            // given
            수집해_저장한다("20261101000001", CORP, "주식소각결정");
            수집해_저장한다("20261101000002", CORP, "주요사항보고서(무상증자결정)");
            유형을_넣는다("20261101000001", DisclosureTypeCode.STOCK_CANCEL);
            Map<String, DisclosureTypeCode> types = new LinkedHashMap<>();
            types.put("20261101000001", DisclosureTypeCode.STOCK_CANCEL);
            types.put("20261101000002", DisclosureTypeCode.BONUS_ISSUE);

            // when
            int first = repository.assignTypes(types);
            int second = repository.assignTypes(types);

            // then
            List<Map<String, Object>> rows = jdbc
                    .queryForList("SELECT type_code, processing_stage, version FROM disclosure ORDER BY rcept_no");
            assertSoftly(s -> {
                s.assertThat(first).isEqualTo(1);
                s.assertThat(second).isZero();
                s.assertThat(rows)
                        .extracting(row -> row.get("type_code"), row -> row.get("processing_stage"),
                                row -> row.get("version"))
                        .containsExactly(org.assertj.core.groups.Tuple.tuple("STOCK_CANCEL", "COLLECTED", 0L),
                                org.assertj.core.groups.Tuple.tuple("BONUS_ISSUE", "COLLECTED", 0L));
            });
        }
    }
}
