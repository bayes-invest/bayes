package bayes.domain.disclosure;

import bayes.common.error.BayesException;
import bayes.domain.event.DisclosureClassifiedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static bayes.common.error.ErrorCode.ILLEGAL_STATE_TRANSITION;
import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static bayes.domain.fixture.RawDisclosureFixture.보고서명;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class DisclosureClassifyTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final Instant COLLECTED_AT = Instant.parse("2026-11-16T01:23:45Z");
    private static final Instant CLASSIFIED_AT = Instant.parse("2026-11-16T01:23:47Z");
    private static final String ORIGINAL_RCEPT_NO = "20261112000123";

    private final Clock collectClock = Clock.fixed(COLLECTED_AT, KST);
    private final Clock classifyClock = Clock.fixed(CLASSIFIED_AT, KST);

    @Nested
    @DisplayName("수집된 공시를 분류할 때")
    @Tag("REQ-BASE-46")
    class FromCollected {

        @Test
        void CLASSIFIED로_넘어가고_유형과_단계_변경_시각이_남는다() {
            // given
            Disclosure disclosure = Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), collectClock);

            // when
            disclosure.classify(RIGHTS_ISSUE, null, classifyClock);

            // then
            assertSoftly(s -> {
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.CLASSIFIED);
                s.assertThat(disclosure.getTypeCode()).isEqualTo(RIGHTS_ISSUE);
                s.assertThat(disclosure.getOriginalRceptNo()).isNull();
                s.assertThat(disclosure.getStageUpdatedAt()).isEqualTo(CLASSIFIED_AT);
                s.assertThat(disclosure.getFirstSeenAt()).isEqualTo(COLLECTED_AT);
            });
        }

        @Test
        @Tag("REQ-COL-25")
        void 정정_공시는_원_공시_접수번호가_남는다() {
            // given
            Disclosure disclosure = Disclosure.collect(보고서명("[기재정정]주요사항보고서(유상증자결정)"), collectClock);

            // when
            disclosure.classify(RIGHTS_ISSUE, ORIGINAL_RCEPT_NO, classifyClock);

            // then
            assertThat(disclosure.getOriginalRceptNo()).isEqualTo(ORIGINAL_RCEPT_NO);
        }
    }

    @Nested
    @DisplayName("수집 단계가 아닌 공시를 분류할 때")
    @Tag("REQ-BASE-46")
    class FromOtherStage {

        @Test
        void 백필_공시는_상태_전이_오류이고_그대로_남는다() {
            // given
            Disclosure disclosure = Disclosure.backfill(보고서명("주요사항보고서(유상증자결정)"), collectClock);

            // when & then
            assertThatThrownBy(() -> disclosure.classify(RIGHTS_ISSUE, null, classifyClock))
                    .isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(ILLEGAL_STATE_TRANSITION);
            assertSoftly(s -> {
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.BACKFILLED);
                s.assertThat(disclosure.getTypeCode()).isNull();
                s.assertThat(disclosure.getStageUpdatedAt()).isEqualTo(COLLECTED_AT);
            });
        }

        @Test
        void 이미_분류된_공시는_상태_전이_오류다() {
            // given
            Disclosure disclosure = Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), collectClock);
            disclosure.classify(RIGHTS_ISSUE, null, classifyClock);

            // when & then
            assertThatThrownBy(() -> disclosure.classify(RIGHTS_ISSUE, null, classifyClock))
                    .isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(ILLEGAL_STATE_TRANSITION);
        }
    }

    @Nested
    @DisplayName("분류 이벤트를 만들 때")
    @Tag("REQ-CLS-35")
    class ClassifiedEvent {

        @Test
        void 정정이_아니면_알린다() {
            // given
            Disclosure disclosure = Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), collectClock);
            disclosure.classify(RIGHTS_ISSUE, null, classifyClock);

            // when
            DisclosureClassifiedEvent event = DisclosureClassifiedEvent.from(disclosure);

            // then
            assertSoftly(s -> {
                s.assertThat(event.rceptNo()).isEqualTo(disclosure.getRceptNo());
                s.assertThat(event.notifiable()).isTrue();
            });
        }

        @Test
        void 정정이면_알리지_않는다() {
            // given
            Disclosure disclosure = Disclosure.collect(보고서명("[기재정정]주요사항보고서(유상증자결정)"), collectClock);
            disclosure.classify(RIGHTS_ISSUE, ORIGINAL_RCEPT_NO, classifyClock);

            // when & then
            assertThat(DisclosureClassifiedEvent.from(disclosure).notifiable()).isFalse();
        }
    }
}
