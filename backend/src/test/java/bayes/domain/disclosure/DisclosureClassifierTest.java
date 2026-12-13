package bayes.domain.disclosure;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static bayes.common.error.ErrorCode.INVALID_INPUT;
import static bayes.domain.disclosure.DisclosureTypeCode.BONUS_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.OTHER;
import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static bayes.domain.fixture.DisclosureTypeRuleFixture.기타;
import static bayes.domain.fixture.DisclosureTypeRuleFixture.사용;
import static bayes.domain.fixture.DisclosureTypeRuleFixture.사용_안함;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DisclosureClassifierTest {

    private static final String RIGHTS_ISSUE_EXACT = "^주요사항보고서\\(유상증자결정\\)$";

    @Nested
    @DisplayName("보고서명으로 유형을 정할 때")
    @Tag("REQ-CLS-01")
    class Classify {

        private final DisclosureClassifier classifier = DisclosureClassifier.of(List.of(
                사용(RIGHTS_ISSUE, RIGHTS_ISSUE_EXACT),
                사용(BONUS_ISSUE, "무상증자결정"),
                기타()));

        @Test
        void 규칙_하나만_맞으면_그_유형이다() {
            // when & then
            assertThat(classifier.classify("주요사항보고서(유상증자결정)")).isEqualTo(RIGHTS_ISSUE);
        }

        @Test
        void 앵커가_없는_정규식은_보고서명_가운데에_있어도_맞는다() {
            // when & then
            assertThat(classifier.classify("주요사항보고서(무상증자결정)")).isEqualTo(BONUS_ISSUE);
        }

        @Test
        void 앵커가_있는_정규식은_앞뒤에_글자가_더_있으면_맞지_않는다() {
            // when & then
            assertThat(classifier.classify("주요사항보고서(유상증자결정)(종속회사의주요경영사항)")).isEqualTo(OTHER);
        }

        @Test
        void 아무_규칙도_맞지_않으면_OTHER다() {
            // when & then
            assertThat(classifier.classify("주식소각결정")).isEqualTo(OTHER);
        }

        @ParameterizedTest
        @ValueSource(strings = {"주요사항보고서 (유상증자결정)", " 주요사항보고서(유상증자결정) ", "주요사항보고서\t(유상증자\n결정)"})
        void 보고서명의_공백을_지우고_맞춘다(String reportNm) {
            // when & then
            assertThat(classifier.classify(reportNm)).isEqualTo(RIGHTS_ISSUE);
        }

        @Test
        void 두_유형의_규칙이_함께_맞으면_OTHER다() {
            // given
            DisclosureClassifier overlapping = DisclosureClassifier.of(List.of(
                    사용(RIGHTS_ISSUE, "증자결정"),
                    사용(BONUS_ISSUE, "무상증자결정"),
                    기타()));

            // when & then
            assertThat(overlapping.classify("주요사항보고서(무상증자결정)")).isEqualTo(OTHER);
        }

        @Test
        void 사용하지_않는_규칙은_맞아도_무시한다() {
            // given
            DisclosureClassifier disabled = DisclosureClassifier.of(List.of(
                    사용(RIGHTS_ISSUE, RIGHTS_ISSUE_EXACT),
                    사용_안함(BONUS_ISSUE, "무상증자결정"),
                    기타()));

            // when & then
            assertThat(disabled.classify("주요사항보고서(무상증자결정)")).isEqualTo(OTHER);
        }

        @Test
        void 사용하지_않는_규칙이_겹쳐도_사용하는_규칙의_유형이다() {
            // given
            DisclosureClassifier disabled = DisclosureClassifier.of(List.of(
                    사용_안함(RIGHTS_ISSUE, "증자결정"),
                    사용(BONUS_ISSUE, "무상증자결정"),
                    기타()));

            // when & then
            assertThat(disabled.classify("주요사항보고서(무상증자결정)")).isEqualTo(BONUS_ISSUE);
        }
    }

    @Nested
    @DisplayName("규칙 목록을 검증할 때")
    @Tag("REQ-CLS-10")
    class Rules {

        @Test
        void OTHER_규칙이_없으면_거절한다() {
            // given
            List<DisclosureTypeRule> rules = List.of(사용(RIGHTS_ISSUE, RIGHTS_ISSUE_EXACT));

            // when & then
            assertInvalid(rules);
        }

        @Test
        void OTHER_규칙이_둘이면_거절한다() {
            // given
            List<DisclosureTypeRule> rules = List.of(사용(RIGHTS_ISSUE, RIGHTS_ISSUE_EXACT), 기타(), 기타());

            // when & then
            assertInvalid(rules);
        }

        @Test
        void OTHER_규칙에_정규식이_있으면_거절한다() {
            // given
            List<DisclosureTypeRule> rules = List.of(사용(RIGHTS_ISSUE, RIGHTS_ISSUE_EXACT), 사용(OTHER, ".*"));

            // when & then
            assertInvalid(rules);
        }

        @Test
        void OTHER가_아닌_규칙에_정규식이_없으면_거절한다() {
            // given
            List<DisclosureTypeRule> rules = List.of(사용(RIGHTS_ISSUE, null), 기타());

            // when & then
            assertInvalid(rules);
        }

        @Test
        void OTHER_규칙만_있으면_모든_보고서명이_OTHER다() {
            // when & then
            assertThat(DisclosureClassifier.of(List.of(기타())).classify("주요사항보고서(유상증자결정)")).isEqualTo(OTHER);
        }

        private void assertInvalid(List<DisclosureTypeRule> rules) {
            assertThatThrownBy(() -> DisclosureClassifier.of(rules))
                    .isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(INVALID_INPUT);
        }
    }
}
