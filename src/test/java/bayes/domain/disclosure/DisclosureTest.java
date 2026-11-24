package bayes.domain.disclosure;

import bayes.common.error.BayesException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static bayes.common.error.ErrorCode.INVALID_INPUT;
import static bayes.domain.fixture.RawDisclosureFixture.보고서명;
import static bayes.domain.fixture.RawDisclosureFixture.시장구분;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class DisclosureTest {

    private static final Instant NOW = Instant.parse("2026-11-16T01:23:45Z");

    private final Clock clock = Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));

    @Nested
    @DisplayName("목록 행으로 공시를 만들 때")
    @Tag("REQ-COL-16")
    @Tag("REQ-BASE-45")
    class Collect {

        @Test
        void 수집_시각과_처리_단계를_Clock으로_채운다() {
            // when
            Disclosure disclosure = Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), clock);

            // then
            assertSoftly(s -> {
                s.assertThat(disclosure.getFirstSeenAt()).isEqualTo(NOW);
                s.assertThat(disclosure.getStageUpdatedAt()).isEqualTo(NOW);
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.COLLECTED);
                s.assertThat(disclosure.getRetryCount()).isZero();
            });
        }

        @Test
        void 목록_행의_필드를_옮긴다() {
            // when
            Disclosure disclosure = Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), clock);

            // then
            assertSoftly(s -> {
                s.assertThat(disclosure.getRceptNo()).isEqualTo("20261113000001");
                s.assertThat(disclosure.getCorpCode()).isEqualTo("00126380");
                s.assertThat(disclosure.getStockCode()).isEqualTo("005930");
                s.assertThat(disclosure.getCorpName()).isEqualTo("테스트회사");
                s.assertThat(disclosure.getReportNm()).isEqualTo("주요사항보고서(유상증자결정)");
                s.assertThat(disclosure.getRceptDt()).isEqualTo(LocalDate.of(2026, 11, 5));
            });
        }
    }

    @Nested
    @DisplayName("정정 공시를 판정할 때")
    @Tag("REQ-COL-24")
    class Correction {

        @ParameterizedTest
        @ValueSource(strings = {"[기재정정]", "[첨부정정]", "[첨부추가]", "[변경등록]", "[연장결정]", "[발행조건확정]", "[정정명령부과]",
                "[정정제출요구]"})
        void 정정_접두사로_시작하면_정정이다(String prefix) {
            // when
            Disclosure disclosure = Disclosure.collect(보고서명(prefix + "주요사항보고서(유상증자결정)"), clock);

            // then
            assertThat(disclosure.isCorrection()).isTrue();
        }

        @Test
        void 접두사가_없으면_정정이_아니다() {
            // when & then
            assertThat(Disclosure.collect(보고서명("주요사항보고서(유상증자결정)"), clock).isCorrection()).isFalse();
        }

        @Test
        void 접두사가_가운데에_있으면_정정이_아니다() {
            // when & then
            assertThat(Disclosure.collect(보고서명("주요사항보고서[기재정정](유상증자결정)"), clock).isCorrection()).isFalse();
        }

        @Test
        void 목록에_없는_대괄호_접두사는_정정이_아니다() {
            // when & then
            assertThat(Disclosure.collect(보고서명("[자율공시]기타경영사항"), clock).isCorrection()).isFalse();
        }
    }

    @Nested
    @DisplayName("과거 목록 행으로 백필 공시를 만들 때")
    @Tag("REQ-COL-29")
    class Backfill {

        @Test
        void 수집_시각은_비우고_처리_단계는_BACKFILLED다() {
            // when
            Disclosure disclosure = Disclosure.backfill(보고서명("주요사항보고서(유상증자결정)"), clock);

            // then
            assertSoftly(s -> {
                s.assertThat(disclosure.getFirstSeenAt()).isNull();
                s.assertThat(disclosure.getProcessingStage()).isEqualTo(ProcessingStage.BACKFILLED);
                s.assertThat(disclosure.getStageUpdatedAt()).isEqualTo(NOW);
                s.assertThat(disclosure.getRetryCount()).isZero();
            });
        }

        @Test
        void 목록_행의_필드를_옮긴다() {
            // when
            Disclosure disclosure = Disclosure.backfill(보고서명("주요사항보고서(유상증자결정)"), clock);

            // then
            assertSoftly(s -> {
                s.assertThat(disclosure.getRceptNo()).isEqualTo("20261113000001");
                s.assertThat(disclosure.getCorpCode()).isEqualTo("00126380");
                s.assertThat(disclosure.getStockCode()).isEqualTo("005930");
                s.assertThat(disclosure.getCorpName()).isEqualTo("테스트회사");
                s.assertThat(disclosure.getRceptDt()).isEqualTo(LocalDate.of(2026, 11, 5));
            });
        }

        @Test
        @Tag("REQ-COL-24")
        void 정정_접두사로_시작하면_정정이다() {
            // when & then
            assertThat(Disclosure.backfill(보고서명("[기재정정]주요사항보고서(유상증자결정)"), clock).isCorrection()).isTrue();
        }

        @Test
        @Tag("REQ-COL-34")
        void 보고서명_끝_공백을_지운다() {
            // when & then
            assertThat(Disclosure.backfill(보고서명("주식소각결정              "), clock).getReportNm()).isEqualTo("주식소각결정");
        }

        @Test
        void 접수번호가_없으면_입력_오류다() {
            // given
            RawDisclosure row = new RawDisclosure(null, "00126380", "테스트회사", "005930", "E", "주식소각결정", "테스트회사",
                    LocalDate.of(2021, 2, 15), "");

            // when & then
            assertThatThrownBy(() -> Disclosure.backfill(row, clock))
                    .isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(INVALID_INPUT);
        }
    }

    @Nested
    @DisplayName("상장 구분을 남길 때")
    @Tag("REQ-COL-36")
    class CorpCls {

        @Test
        void 실시간_수집은_행의_상장_구분을_남긴다() {
            // when & then
            assertThat(Disclosure.collect(시장구분("20261113000001", "K"), clock).getCorpCls()).isEqualTo("K");
        }

        @Test
        void 백필은_상장폐지_회사의_E도_그대로_남긴다() {
            // when & then
            assertThat(Disclosure.backfill(시장구분("20210215000001", "E"), clock).getCorpCls()).isEqualTo("E");
        }
    }

    @Nested
    @DisplayName("보고서명의 공백을 다룰 때")
    @Tag("REQ-COL-34")
    class ReportNameBlank {

        @Test
        void 끝_공백을_지운다() {
            // when & then
            assertThat(Disclosure.collect(보고서명("주식소각결정              "), clock).getReportNm()).isEqualTo("주식소각결정");
        }

        @Test
        void 앞과_가운데_공백은_그대로_둔다() {
            // when & then
            assertThat(Disclosure.collect(보고서명(" 투자유의안내   (관리종목지정)  "), clock).getReportNm())
                    .isEqualTo(" 투자유의안내   (관리종목지정)");
        }
    }
}
