package bayes.domain.disclosure;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static bayes.common.error.ErrorCode.ILLEGAL_STATE_TRANSITION;
import static bayes.domain.disclosure.DisclosureTypeCode.BUYBACK;
import static bayes.domain.fixture.RawDisclosureFixture.보고서명;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-BASE-49")
class DisclosureDetailFillTest {

    private static final String REPORT_NM = "주요사항보고서(자기주식취득결정)";
    private static final Instant LOADED_AT = Instant.parse("2026-11-27T01:00:00Z");
    private static final Clock CLOCK = Clock.fixed(LOADED_AT, ZoneId.of("Asia/Seoul"));
    private static final DisclosureDetail DETAIL = new DisclosureDetail(DisclosureSubType.DIRECT, Confidence.CERTAIN,
            new BuybackFacts(new BigDecimal("4326200000"), null));

    @Test
    void 백필_공시는_상세만_채우고_처리_단계와_단계_시각은_그대로다() {
        // given
        Disclosure disclosure = Disclosure.backfill(보고서명(REPORT_NM), CLOCK);
        disclosure.assignType(BUYBACK);

        // when
        disclosure.fillDetail(DETAIL);

        // then
        assertSoftly(s -> {
            s.assertThat(disclosure.getSubType()).isEqualTo(DisclosureSubType.DIRECT);
            s.assertThat(disclosure.getConfidence()).isEqualTo(Confidence.CERTAIN);
            s.assertThat(disclosure.getFacts()).isEqualTo(DETAIL.facts());
            s.assertThat(disclosure.getTypeCode()).isEqualTo(BUYBACK);
            s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.BACKFILLED);
            s.assertThat(disclosure.getStageUpdatedAt()).isEqualTo(LOADED_AT);
        });
    }

    @Test
    void 실시간으로_수집한_공시는_거절하고_상세가_남지_않는다() {
        // given
        Disclosure disclosure = Disclosure.collect(보고서명(REPORT_NM), CLOCK);

        // when & then
        assertThatThrownBy(() -> disclosure.fillDetail(DETAIL)).isInstanceOf(BayesException.class)
                .extracting(e -> ((BayesException) e).getErrorCode())
                .isEqualTo(ILLEGAL_STATE_TRANSITION);
        assertThat(disclosure.getFacts()).isNull();
    }
}
