package bayes.domain.disclosure;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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

class DisclosureDetailClassifyTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final String REPORT_NM = "주요사항보고서(자기주식취득결정)";
    private static final Instant COLLECTED_AT = Instant.parse("2026-11-05T01:23:45Z");
    private static final Instant LATER = Instant.parse("2026-11-05T01:33:45Z");
    private static final Instant LAST_MINUTE_OF_DAY = Instant.parse("2026-11-05T14:59:00Z");
    private static final Instant NEXT_DAY = Instant.parse("2026-11-05T15:00:00Z");
    private static final DisclosureDetail DETAIL = new DisclosureDetail(DisclosureSubType.DIRECT, Confidence.CERTAIN,
            new BuybackFacts(new BigDecimal("4326200000"), null));

    private static Clock 시각(Instant instant) {
        return Clock.fixed(instant, KST);
    }

    private static Disclosure 수집된_공시() {
        return Disclosure.collect(보고서명(REPORT_NM), 시각(COLLECTED_AT));
    }

    @Nested
    @DisplayName("상세와 함께 분류할 때")
    @Tag("REQ-CLS-33")
    class WithDetail {

        @Test
        void CLASSIFIED로_넘어가고_세부_유형과_숫자와_확실성이_남는다() {
            // given
            Disclosure disclosure = 수집된_공시();

            // when
            disclosure.classify(BUYBACK, null, DETAIL, 시각(LATER));

            // then
            assertSoftly(s -> {
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.CLASSIFIED);
                s.assertThat(disclosure.getTypeCode()).isEqualTo(BUYBACK);
                s.assertThat(disclosure.getSubType()).isEqualTo(DisclosureSubType.DIRECT);
                s.assertThat(disclosure.getConfidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(disclosure.getFacts()).isEqualTo(DETAIL.facts());
                s.assertThat(disclosure.getStageUpdatedAt()).isEqualTo(LATER);
            });
        }

        @Test
        void 수집_단계가_아니면_상태_전이_오류이고_상세가_남지_않는다() {
            // given
            Disclosure disclosure = Disclosure.backfill(보고서명(REPORT_NM), 시각(COLLECTED_AT));

            // when & then
            assertThatThrownBy(() -> disclosure.classify(BUYBACK, null, DETAIL, 시각(LATER)))
                    .isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(ILLEGAL_STATE_TRANSITION);
            assertThat(disclosure.getFacts()).isNull();
        }
    }

    @Nested
    @DisplayName("원문을 받기 전에 유형을 정할 때")
    @Tag("REQ-CLS-33")
    class AssignTypeFirst {

        @Test
        void 유형만_남고_단계는_COLLECTED_그대로다() {
            // given
            Disclosure disclosure = 수집된_공시();

            // when
            disclosure.assignType(BUYBACK);

            // then
            assertSoftly(s -> {
                s.assertThat(disclosure.getTypeCode()).isEqualTo(BUYBACK);
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.COLLECTED);
                s.assertThat(disclosure.getStageUpdatedAt()).isEqualTo(COLLECTED_AT);
            });
        }
    }

    @Nested
    @DisplayName("정체된 공시를 복구할 때")
    @Tag("REQ-BASE-48")
    class Recover {

        @Test
        void 세_번까지는_다시_시도하고_네_번째에_FAILED가_된다() {
            // given
            Disclosure disclosure = 수집된_공시();

            // when
            boolean first = disclosure.retryOrFail(시각(LATER));
            boolean second = disclosure.retryOrFail(시각(LATER));
            boolean third = disclosure.retryOrFail(시각(LATER));
            ProcessingStage afterThird = disclosure.getProcessingStage();
            boolean fourth = disclosure.retryOrFail(시각(LATER));

            // then
            assertSoftly(s -> {
                s.assertThat(first).isTrue();
                s.assertThat(second).isTrue();
                s.assertThat(third).isTrue();
                s.assertThat(afterThird).isEqualTo(ProcessingStage.COLLECTED);
                s.assertThat(fourth).isFalse();
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.FAILED);
                s.assertThat(disclosure.getRetryCount()).isEqualTo(3);
            });
        }

        @Test
        @Tag("REQ-BASE-47")
        void 접수일_마지막_시각까지는_다시_시도한다() {
            // given
            Disclosure disclosure = 수집된_공시();

            // when & then
            assertThat(disclosure.retryOrFail(시각(LAST_MINUTE_OF_DAY))).isTrue();
        }

        @Test
        @Tag("REQ-BASE-47")
        void 접수일이_지나면_바로_FAILED가_된다() {
            // given
            Disclosure disclosure = 수집된_공시();

            // when
            boolean retried = disclosure.retryOrFail(시각(NEXT_DAY));

            // then
            assertSoftly(s -> {
                s.assertThat(retried).isFalse();
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.FAILED);
                s.assertThat(disclosure.getRetryCount()).isZero();
            });
        }

        @Test
        @Tag("REQ-BASE-49")
        void 백필_공시는_상태_전이_오류다() {
            // given
            Disclosure disclosure = Disclosure.backfill(보고서명(REPORT_NM), 시각(COLLECTED_AT));

            // when & then
            assertThatThrownBy(() -> disclosure.retryOrFail(시각(LATER))).isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(ILLEGAL_STATE_TRANSITION);
        }
    }
}
