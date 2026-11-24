package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.ProcessingStage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static bayes.domain.fixture.RawDisclosureFixture.보고서명;
import static bayes.domain.fixture.RawDisclosureFixture.시장구분;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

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
        void V1_V2_V2_1이_성공으로_적용된다() {
            // when
            List<Map<String, Object>> history = jdbc.queryForList(
                    "SELECT version, success FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank");

            // then
            assertThat(history).extracting(row -> row.get("version"), row -> row.get("success"))
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("1", true),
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
}
