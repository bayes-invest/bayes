package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.DisclosureTypeRule;
import bayes.fixture.DisclosureFixtureSaver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.util.List;

import static bayes.domain.disclosure.DisclosureTypeCode.MAJOR_STAKE;
import static bayes.domain.disclosure.DisclosureTypeCode.OTHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import({StoppedPollingConfig.class, DisclosureFixtureSaver.class})
@Tag("REQ-DB-06")
class JdbcDisclosureTypeRepositoryIntegrationTest {

    private final JdbcDisclosureTypeRepository repository;
    private final DisclosureFixtureSaver saver;
    private final JdbcTemplate jdbc;

    JdbcDisclosureTypeRepositoryIntegrationTest(
            JdbcDisclosureTypeRepository repository,
            DisclosureFixtureSaver saver,
            JdbcTemplate jdbc) {
        this.repository = repository;
        this.saver = saver;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 공시_원장을_비운다() {
        jdbc.update("DELETE FROM disclosure");
    }

    @Nested
    @DisplayName("마이그레이션 시드를 읽으면")
    @Tag("REQ-CLS-10")
    class Seed {

        @Test
        void MVP_7종과_OTHER_8행이_모두_사용_상태다() {
            // when
            List<DisclosureTypeRule> rules = repository.findAll();

            // then
            assertThat(rules).extracting(DisclosureTypeRule::code)
                    .containsExactlyInAnyOrder(DisclosureTypeCode.values());
            assertThat(rules).allMatch(DisclosureTypeRule::enabled);
        }

        @Test
        void OTHER만_정규식이_없다() {
            // when
            List<DisclosureTypeRule> rules = repository.findAll();

            // then
            assertThat(rules).filteredOn(rule -> rule.nameRegex() == null)
                    .extracting(DisclosureTypeRule::code)
                    .containsExactly(OTHER);
        }

        @Test
        void 대량보유와_OTHER만_중요_공시가_아니다() {
            // when
            List<DisclosureTypeRule> rules = repository.findAll();

            // then
            assertThat(rules).filteredOn(rule -> !rule.important())
                    .extracting(DisclosureTypeRule::code)
                    .containsExactlyInAnyOrder(MAJOR_STAKE, OTHER);
        }
    }

    @Nested
    @DisplayName("제약을 어기면")
    class Constraint {

        @Test
        void CHECK에_없는_유형은_넣을_수_없다() {
            // when & then
            assertThatThrownBy(() -> jdbc.update(
                    "INSERT INTO disclosure_type (type_code, label_ko, name_regex, is_important) VALUES ('EARNINGS', '잠정실적', '실적', true)"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void OTHER가_아닌_유형에_정규식이_없으면_넣을_수_없다() {
            // when & then
            assertThatThrownBy(
                    () -> jdbc.update("UPDATE disclosure_type SET name_regex = NULL WHERE type_code = 'BUYBACK'"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void 공시에_유형_테이블에_없는_유형을_넣을_수_없다() {
            // given
            saver.수집("20261113000001", "주요사항보고서(유상증자결정)");

            // when & then
            assertThatThrownBy(() -> jdbc.update("UPDATE disclosure SET type_code = 'EARNINGS'"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
    }
}
