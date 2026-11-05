package bayes.domain.disclosure;

import bayes.domain.fixture.RawDisclosureFixture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-COL-07")
class RawDisclosureTest {

    @ParameterizedTest(name = "corp_cls {0}")
    @ValueSource(strings = {"Y", "K"})
    void 코스피와_코스닥은_상장으로_본다(String corpCls) {
        // when & then
        assertThat(RawDisclosureFixture.시장구분("20261105000001", corpCls).isListed()).isTrue();
    }

    @ParameterizedTest(name = "corp_cls {0}")
    @ValueSource(strings = {"N", "E", "y", "k"})
    void 코넥스와_기타법인과_소문자는_상장으로_보지_않는다(String corpCls) {
        // when & then
        assertThat(RawDisclosureFixture.시장구분("20261105000001", corpCls).isListed()).isFalse();
    }

    @ParameterizedTest(name = "corp_cls [{0}]")
    @NullAndEmptySource
    void 시장_구분이_없으면_상장으로_보지_않는다(String corpCls) {
        // when & then
        assertThat(RawDisclosureFixture.시장구분("20261105000001", corpCls).isListed()).isFalse();
    }
}
