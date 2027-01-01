package bayes.domain.disclosure;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class RightsIssueMethodTest {

    @Nested
    @DisplayName("방식이 하나면")
    class SingleMethod {

        @Test
        @Tag("REQ-CLS-12")
        void 제3자배정만_있으면_THIRD_PARTY다() {
            // when & then
            assertThat(RightsIssueMethod.subTypeOf("제3자배정증자")).isEqualTo(DisclosureSubType.THIRD_PARTY);
        }

        @Test
        @Tag("REQ-CLS-13")
        void 일반공모만_있으면_PUBLIC이다() {
            // when & then
            assertThat(RightsIssueMethod.subTypeOf("일반공모증자")).isEqualTo(DisclosureSubType.PUBLIC);
        }

        @ParameterizedTest
        @ValueSource(strings = {"주주배정증자", "주주배정후 실권주 일반공모", "주주배정후실권주일반공모"})
        @Tag("REQ-CLS-14")
        void 주주배정은_실권주_일반공모를_포함해도_SHAREHOLDER다(String method) {
            // when & then
            assertThat(RightsIssueMethod.subTypeOf(method)).isEqualTo(DisclosureSubType.SHAREHOLDER);
        }
    }

    @Nested
    @DisplayName("방식을 하나로 정할 수 없으면")
    @Tag("REQ-CLS-15")
    class Mixed {

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", " ", "-", "주주우선공모증자", "제3자배정증자, 일반공모증자", "주주배정증자, 제3자배정증자"})
        void MIXED다(String method) {
            // when & then
            assertThat(RightsIssueMethod.subTypeOf(method)).isEqualTo(DisclosureSubType.MIXED);
        }
    }
}
