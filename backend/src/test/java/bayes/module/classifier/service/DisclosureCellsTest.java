package bayes.module.classifier.service;

import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.SupplyContractFacts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static bayes.module.classifier.fixture.DisclosureDocumentFixture.바꾼_원문;
import static bayes.module.classifier.fixture.DisclosureDocumentFixture.원문;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class DisclosureCellsTest {

    @Nested
    @DisplayName("값이 적혀 있는데 숫자로 읽지 못하면")
    @Tag("REQ-CLS-29")
    @Tag("REQ-CLS-30")
    class Unreadable {

        @Test
        void 유상증자는_나머지_칸만_더하지_않고_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문("rights-issue.xml", "ACODE=\"FND_USE1\">-<",
                    "ACODE=\"FND_USE1\">5,000,000,000(주1)<");

            // when
            ParseResult result = new RightsIssueParser().parse(document);

            // then
            assertSoftly(s -> {
                s.assertThat(result.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(result.detail().subType()).isEqualTo(DisclosureSubType.THIRD_PARTY);
                s.assertThat(result.detail().facts()).isNull();
            });
        }

        @Test
        void 자기주식은_보통주식만으로_확실하다고_하지_않는다() {
            // given
            String document = 바꾼_원문("buyback-direct.xml", "ACODE=\"ACQ_ESTK_PRC\">-<",
                    "ACODE=\"ACQ_ESTK_PRC\">10억<");

            // when
            ParseResult result = new BuybackParser().parse(document);

            // then
            assertSoftly(s -> {
                s.assertThat(result.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(result.detail().subType()).isEqualTo(DisclosureSubType.DIRECT);
                s.assertThat(result.detail().facts()).isNull();
            });
        }

        @Test
        void 주식소각은_종류주식_수만_읽을_수_없어도_UNCERTAIN이다() {
            // given: 소각할 종류주식 칸이 원문에서 처음 나오는 "-"다
            String document = 원문("stock-cancel.html").replaceFirst(">-<", ">1,000(주1)<");

            // when
            ParseResult result = new StockCancelParser().parse(document);

            // then
            assertSoftly(s -> {
                s.assertThat(result.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(result.detail().facts()).isNull();
            });
        }

        @Test
        void 무상증자는_기타주식_배정만_읽을_수_없어도_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문("bonus-issue.xml", "ACODE=\"NEW_ASN_PST\">-<",
                    "ACODE=\"NEW_ASN_PST\">1주당 0.5주<");

            // when
            ParseResult result = new BonusIssueParser().parse(document);

            // then
            assertSoftly(s -> {
                s.assertThat(result.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(result.detail().facts()).isNull();
            });
        }
    }

    @Test
    @Tag("REQ-CLS-28")
    void 비고가_본문_제목처럼_시작해도_본문의_계약금액을_읽는다() {
        // given
        String document = 바꾼_원문("supply-contract.html", "</body>",
                "<table><tr><td>1. 판매ㆍ공급계약 금액은 부가세 별도입니다</td><td>-</td></tr></table></body>");

        // when
        ParseResult result = new SupplyContractParser().parse(document);

        // then
        assertThat(((SupplyContractFacts) result.detail().facts()).contractAmount())
                .isEqualByComparingTo("53250200000");
    }
}
