package bayes.module.classifier.service;

import bayes.domain.disclosure.BuybackFacts;
import bayes.domain.disclosure.CbIssueFacts;
import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureDetail;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.RightsIssueFacts;
import bayes.domain.disclosure.SupplyContractFacts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static bayes.module.classifier.fixture.DisclosureDocumentFixture.바꾼_원문;
import static bayes.module.classifier.fixture.DisclosureDocumentFixture.원문;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-CLS-28")
class DisclosureDetailParserTest {

    private final DisclosureDetailParser rightsIssue = new RightsIssueParser();
    private final DisclosureDetailParser cbIssue = new CbIssueParser();
    private final DisclosureDetailParser buyback = new BuybackParser();
    private final DisclosureDetailParser supplyContract = new SupplyContractParser();

    @Nested
    @DisplayName("유상증자 원문에서")
    @Tag("REQ-CLS-03")
    @Tag("REQ-CLS-19")
    class RightsIssue {

        @Test
        void 증자방식과_자금_목적과_합계를_읽는다() {
            // when
            DisclosureDetail detail = rightsIssue.parse(원문("rights-issue.xml")).detail();

            // then
            RightsIssueFacts facts = (RightsIssueFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isEqualTo(DisclosureSubType.THIRD_PARTY);
                s.assertThat(facts.totalAmount()).isEqualByComparingTo("999999675");
                s.assertThat(facts.operation()).isEqualByComparingTo("999999675");
                s.assertThat(facts.facility()).isNull();
                s.assertThat(facts.businessAcquisition()).isNull();
                s.assertThat(facts.debtRepayment()).isNull();
                s.assertThat(facts.securitiesAcquisition()).isNull();
                s.assertThat(facts.other()).isNull();
            });
        }

        @Test
        void 자금_목적이_둘이면_합계는_두_금액의_합이다() {
            // given
            String document = 바꾼_원문("rights-issue.xml", "ACODE=\"FND_USE1\">-<", "ACODE=\"FND_USE1\">325<");

            // when
            RightsIssueFacts facts = (RightsIssueFacts) rightsIssue.parse(document).detail().facts();

            // then
            assertSoftly(s -> {
                s.assertThat(facts.facility()).isEqualByComparingTo("325");
                s.assertThat(facts.totalAmount()).isEqualByComparingTo("1000000000");
            });
        }

        @Test
        @Tag("REQ-CLS-30")
        void 자금_칸이_모두_비면_증자방식만_남기고_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문("rights-issue.xml", ">999,999,675<", ">-<");

            // when
            ParseResult result = rightsIssue.parse(document);

            // then
            assertSoftly(s -> {
                s.assertThat(result.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(result.detail().subType()).isEqualTo(DisclosureSubType.THIRD_PARTY);
                s.assertThat(result.reason()).isNotBlank();
            });
        }

        @Test
        @Tag("REQ-CLS-15")
        @Tag("REQ-CLS-30")
        void 방식이_MIXED면_금액을_읽어도_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문("rights-issue.xml", ">제3자배정증자<", ">주주우선공모증자<");

            // when
            DisclosureDetail detail = rightsIssue.parse(document).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(detail.subType()).isEqualTo(DisclosureSubType.MIXED);
                s.assertThat(((RightsIssueFacts) detail.facts()).totalAmount()).isEqualByComparingTo("999999675");
            });
        }
    }

    @Nested
    @DisplayName("전환사채 원문에서")
    @Tag("REQ-CLS-04")
    @Tag("REQ-CLS-16")
    @Tag("REQ-CLS-20")
    class CbIssue {

        @Test
        void 사모와_권면총액과_전환가액을_읽는다() {
            // when
            DisclosureDetail detail = cbIssue.parse(원문("cb-issue.xml")).detail();

            // then
            CbIssueFacts facts = (CbIssueFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isEqualTo(DisclosureSubType.PRIVATE);
                s.assertThat(facts.faceAmount()).isEqualByComparingTo("10000000000");
                s.assertThat(facts.conversionPrice()).isEqualByComparingTo("2672");
            });
        }

        @Test
        void 공모면_PUBLIC이다() {
            // given
            String document = 바꾼_원문("cb-issue.xml", "AUNITVALUE=\"2\">사모<", "AUNITVALUE=\"1\">공모<");

            // when & then
            assertThat(cbIssue.parse(document).detail().subType()).isEqualTo(DisclosureSubType.PUBLIC);
        }

        @Test
        @Tag("REQ-CLS-30")
        void 전환가액이_비면_권면총액은_남기고_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문("cb-issue.xml", "ACODE=\"EXE_PRC\">2,672<", "ACODE=\"EXE_PRC\">-<");

            // when
            DisclosureDetail detail = cbIssue.parse(document).detail();

            // then
            CbIssueFacts facts = (CbIssueFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(facts.faceAmount()).isEqualByComparingTo("10000000000");
                s.assertThat(facts.conversionPrice()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("자기주식 취득 원문에서")
    @Tag("REQ-CLS-05")
    @Tag("REQ-CLS-17")
    @Tag("REQ-CLS-21")
    class Buyback {

        @Test
        void 직접_취득은_DIRECT와_취득예정금액을_읽는다() {
            // when
            DisclosureDetail detail = buyback.parse(원문("buyback-direct.xml")).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isEqualTo(DisclosureSubType.DIRECT);
                s.assertThat(((BuybackFacts) detail.facts()).plannedAmount()).isEqualByComparingTo("4326200000");
            });
        }

        @Test
        void 기타주식_금액이_있으면_보통주식과_더한다() {
            // given
            String document = 바꾼_원문("buyback-direct.xml", "ACODE=\"ACQ_ESTK_PRC\">-<",
                    "ACODE=\"ACQ_ESTK_PRC\">800,000<");

            // when & then
            assertThat(((BuybackFacts) buyback.parse(document).detail().facts()).plannedAmount())
                    .isEqualByComparingTo("4327000000");
        }

        @Test
        void 신탁은_TRUST와_계약금액을_읽는다() {
            // when
            DisclosureDetail detail = buyback.parse(원문("buyback-trust.xml")).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isEqualTo(DisclosureSubType.TRUST);
                s.assertThat(((BuybackFacts) detail.facts()).plannedAmount()).isEqualByComparingTo("1700000000");
            });
        }
    }

    @Nested
    @DisplayName("공급계약 원문에서")
    @Tag("REQ-CLS-08")
    @Tag("REQ-CLS-24")
    class SupplyContract {

        @Test
        void 계약금액_총액_서식의_금액과_매출액_대비를_읽는다() {
            // when
            DisclosureDetail detail = supplyContract.parse(원문("supply-contract.html")).detail();

            // then
            SupplyContractFacts facts = (SupplyContractFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isNull();
                s.assertThat(facts.contractAmount()).isEqualByComparingTo("53250200000");
                s.assertThat(facts.salesPercent()).isEqualByComparingTo("16.67");
            });
        }

        @Test
        void 정정공시의_계약금액_서식을_읽는다() {
            // when
            DisclosureDetail detail = supplyContract.parse(원문("supply-contract-correction.html")).detail();

            // then
            SupplyContractFacts facts = (SupplyContractFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(facts.contractAmount()).isEqualByComparingTo("19738400000");
                s.assertThat(facts.salesPercent()).isEqualByComparingTo("7.19");
            });
        }

        @Test
        void 정정_전후_표에_같은_라벨이_있어도_본문_값을_읽는다() {
            // given
            String document = 바꾼_원문("supply-contract-correction.html", "<body>",
                    "<body><table><tr><td>계약금액(원)</td><td>1,000</td><td>2,000</td></tr></table>");

            // when
            SupplyContractFacts facts = (SupplyContractFacts) supplyContract.parse(document).detail().facts();

            // then
            assertThat(facts.contractAmount()).isEqualByComparingTo("19738400000");
        }

        @Test
        @Tag("REQ-CLS-29")
        void 단위가_붙은_숫자는_단위를_지우고_읽는다() {
            // given
            String document = 바꾼_원문("supply-contract.html", ">53,250,200,000<", ">53,250,200,000 원<")
                    .replace(">16.67<", ">16.67 %<");

            // when
            SupplyContractFacts facts = (SupplyContractFacts) supplyContract.parse(document).detail().facts();

            // then
            assertSoftly(s -> {
                s.assertThat(facts.contractAmount()).isEqualByComparingTo("53250200000");
                s.assertThat(facts.salesPercent()).isEqualByComparingTo("16.67");
            });
        }

        @Test
        @Tag("REQ-CLS-30")
        void 매출액_대비가_비면_금액은_남기고_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문("supply-contract.html", ">16.67<", ">-<");

            // when
            DisclosureDetail detail = supplyContract.parse(document).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(((SupplyContractFacts) detail.facts()).contractAmount())
                        .isEqualByComparingTo("53250200000");
            });
        }
    }

    @Nested
    @DisplayName("읽을 수 없는 원문이면")
    @Tag("REQ-CLS-30")
    @Tag("REQ-CLS-32")
    class Unreadable {

        static Stream<DisclosureDetailParser> parsers() {
            return Stream.of(new RightsIssueParser(), new CbIssueParser(), new BuybackParser(),
                    new SupplyContractParser());
        }

        @ParameterizedTest
        @MethodSource("parsers")
        void 예외_없이_이유를_담은_UNCERTAIN이다(DisclosureDetailParser parser) {
            // when
            ParseResult empty = parser.parse("");
            ParseResult noTable = parser.parse("<html><body>본문 없음</body></html>");

            // then
            assertSoftly(s -> {
                s.assertThat(empty.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(empty.reason()).isNotBlank();
                s.assertThat(noTable.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(noTable.reason()).isNotBlank();
            });
        }
    }
}
