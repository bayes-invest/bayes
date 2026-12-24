package bayes.module.web.dto;

import bayes.domain.disclosure.DisclosureListItem;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-15")
@Tag("REQ-WEB-21")
class DisclosureListItemViewTest {

    private static final Instant SEEN_AT = Instant.parse("2026-12-23T00:12:59Z");

    private static DisclosureListItem 공시(String corpCls, Instant firstSeenAt) {
        return new DisclosureListItem("20261223000001", "가나전자", corpCls, "유상증자", true, firstSeenAt);
    }

    @Test
    void 접수번호_회사명_유형_정정_여부와_KST_시각을_담는다() {
        // when & then
        assertThat(DisclosureListItemView.from(공시("K", SEEN_AT)))
                .isEqualTo(new DisclosureListItemView("20261223000001", "가나전자", "유상증자", "코스닥", true, "09:12"));
    }

    @ParameterizedTest
    @CsvSource({"Y, 코스피", "K, 코스닥"})
    void 상장_구분을_시장_이름으로_바꾼다(String corpCls, String expected) {
        // when & then
        assertThat(DisclosureListItemView.from(공시(corpCls, SEEN_AT)).marketText()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"E", "N"})
    void 코스피와_코스닥이_아니면_시장을_비운다(String corpCls) {
        // when & then
        assertThat(DisclosureListItemView.from(공시(corpCls, SEEN_AT)).marketText()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"2026-12-23T14:59:59Z, 23:59", "2026-12-23T15:00:00Z, 00:00"})
    void 자정_앞뒤도_KST_시각으로_쓴다(Instant firstSeenAt, String expected) {
        // when & then
        assertThat(DisclosureListItemView.from(공시("Y", firstSeenAt)).seenAtText()).isEqualTo(expected);
    }

    @Test
    void 수집_시각이_없으면_시각을_비운다() {
        // when & then
        assertThat(DisclosureListItemView.from(공시("Y", null)).seenAtText()).isNull();
    }
}
