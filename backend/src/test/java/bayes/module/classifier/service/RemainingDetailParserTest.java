package bayes.module.classifier.service;

import bayes.domain.disclosure.BonusIssueFacts;
import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureDetail;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.MajorStakeFacts;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.StockCancelFacts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.stream.Stream;

import static bayes.module.classifier.fixture.DisclosureDocumentFixture.바꾼_원문;
import static bayes.module.classifier.fixture.DisclosureDocumentFixture.원문;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-CLS-28")
class RemainingDetailParserTest {

    @Nested
    @DisplayName("주식소각 원문에서")
    @Tag("REQ-CLS-06")
    @Tag("REQ-CLS-22")
    class StockCancel {

        private static final String FILE = "stock-cancel.html";
        private static final String COMMON_SHARES = ">999,100<";
        private static final String AMOUNT = ">22,027,527,840<";

        private final DisclosureDetailParser parser = new StockCancelParser();

        @Test
        void 소각금액과_보통주식_수를_읽는다() {
            // when
            DisclosureDetail detail = parser.parse(원문(FILE)).detail();

            // then
            StockCancelFacts facts = (StockCancelFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isNull();
                s.assertThat(facts.amount()).isEqualByComparingTo("22027527840");
                s.assertThat(facts.commonShares()).isEqualByComparingTo("999100");
                s.assertThat(facts.otherShares()).isNull();
            });
        }

        @Test
        void 종류주식만_소각하면_종류주식_수만_담는다() {
            // given: 소각할 종류주식 칸이 원문에서 처음 나오는 "-"다
            String document = 바꾼_원문(FILE, COMMON_SHARES, ">없음<").replaceFirst(">-<", ">1,330,796<")
                    .replace(">없음<", ">-<");

            // when
            DisclosureDetail detail = parser.parse(document).detail();

            // then
            StockCancelFacts facts = (StockCancelFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(facts.commonShares()).isNull();
                s.assertThat(facts.otherShares()).isEqualByComparingTo("1330796");
            });
        }

        @Test
        void 정정_전후_표가_앞에_있어도_본문_값을_읽는다() {
            // given
            String document = 바꾼_원문(FILE, "<body>", """
                    <body><table>
                    <tr><td>1. 소각할 주식의 종류와 수_보통주식(주)</td><td>500,000</td><td>999,100</td></tr>
                    <tr><td>4. 소각예정금액(원)</td><td>1,000</td><td>2,000</td></tr>
                    </table>""");

            // when
            StockCancelFacts facts = (StockCancelFacts) parser.parse(document).detail().facts();

            // then
            assertSoftly(s -> {
                s.assertThat(facts.amount()).isEqualByComparingTo("22027527840");
                s.assertThat(facts.commonShares()).isEqualByComparingTo("999100");
            });
        }

        @Test
        @Tag("REQ-CLS-30")
        void 소각할_주식_수가_모두_비면_발행주식_총수를_대신_읽지_않고_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문(FILE, COMMON_SHARES, ">-<");

            // when
            DisclosureDetail detail = parser.parse(document).detail();

            // then
            StockCancelFacts facts = (StockCancelFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(facts.amount()).isEqualByComparingTo("22027527840");
                s.assertThat(facts.commonShares()).isNull();
                s.assertThat(facts.otherShares()).isNull();
            });
        }

        @Test
        @Tag("REQ-CLS-30")
        void 소각금액이_비면_주식_수는_남기고_UNCERTAIN이다() {
            // given
            String document = 바꾼_원문(FILE, AMOUNT, ">-<");

            // when
            DisclosureDetail detail = parser.parse(document).detail();

            // then
            StockCancelFacts facts = (StockCancelFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(facts.amount()).isNull();
                s.assertThat(facts.commonShares()).isEqualByComparingTo("999100");
            });
        }

        @ParameterizedTest
        @ValueSource(strings = {COMMON_SHARES, AMOUNT})
        @Tag("REQ-CLS-29")
        @Tag("REQ-CLS-30")
        void 적힌_값을_읽을_수_없으면_숫자_없이_UNCERTAIN이다(String cell) {
            // given
            String document = 바꾼_원문(FILE, cell, ">1,000(주1)<");

            // when
            DisclosureDetail detail = parser.parse(document).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(detail.facts()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("무상증자 원문에서")
    @Tag("REQ-CLS-07")
    @Tag("REQ-CLS-23")
    class BonusIssue {

        private static final String FILE = "bonus-issue.xml";
        private static final String COMMON = "ACODE=\"NEW_ASN_CST\">1<";
        private static final String OTHER = "ACODE=\"NEW_ASN_PST\">-<";

        private final DisclosureDetailParser parser = new BonusIssueParser();

        @Test
        void 보통주_1주당_배정_주식수를_읽는다() {
            // when
            DisclosureDetail detail = parser.parse(원문(FILE)).detail();

            // then
            BonusIssueFacts facts = (BonusIssueFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isNull();
                s.assertThat(facts.commonPerShare()).isEqualByComparingTo("1");
                s.assertThat(facts.otherPerShare()).isNull();
            });
        }

        @Test
        void 소수_배정과_기타주식_배정을_읽는다() {
            // given
            String document = 바꾼_원문(FILE, COMMON, "ACODE=\"NEW_ASN_CST\">0.20<").replace(OTHER,
                    "ACODE=\"NEW_ASN_PST\">0.3<");

            // when
            BonusIssueFacts facts = (BonusIssueFacts) parser.parse(document).detail().facts();

            // then
            assertSoftly(s -> {
                s.assertThat(facts.commonPerShare()).isEqualByComparingTo("0.2");
                s.assertThat(facts.otherPerShare()).isEqualByComparingTo("0.3");
            });
        }

        @ParameterizedTest
        @ValueSource(strings = {"-", "0", "1주당 0.5주"})
        @Tag("REQ-CLS-29")
        @Tag("REQ-CLS-30")
        void 배정_주식수가_없거나_읽을_수_없으면_숫자_없이_UNCERTAIN이다(String value) {
            // given
            String document = 바꾼_원문(FILE, COMMON, "ACODE=\"NEW_ASN_CST\">" + value + "<");

            // when
            DisclosureDetail detail = parser.parse(document).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(detail.facts()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("대량보유 원문에서")
    @Tag("REQ-CLS-09")
    @Tag("REQ-CLS-18")
    @Tag("REQ-CLS-25")
    class MajorStake {

        private static final String FILE = "major-stake.xml";
        private static final String REPORT_KIND = "AUNITVALUE=\"1\">신규<";
        private static final String PREVIOUS = "ACODE=\"SUM_BMT_RT\">-<";
        private static final String HOLDING = "ACODE=\"SUM_TMT_RT\">6.98<";

        private final DisclosureDetailParser parser = new MajorStakeParser();

        private static String 보고(String kind, String previous, String holding) {
            return 바꾼_원문(FILE, REPORT_KIND, "AUNITVALUE=\"1\">" + kind + "<")
                    .replace(PREVIOUS, "ACODE=\"SUM_BMT_RT\">" + previous + "<")
                    .replace(HOLDING, "ACODE=\"SUM_TMT_RT\">" + holding + "<");
        }

        @Test
        void 직전_비율이_없는_신규_보고는_증감을_비운다() {
            // when
            DisclosureDetail detail = parser.parse(원문(FILE)).detail();

            // then
            MajorStakeFacts facts = (MajorStakeFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isEqualTo(DisclosureSubType.NEW);
                s.assertThat(facts.holdingPercent()).isEqualByComparingTo("6.98");
                s.assertThat(facts.previousPercent()).isNull();
                s.assertThat(facts.changePoint()).isNull();
            });
        }

        @ParameterizedTest(name = "{0} {1} → {2} = {3}")
        @CsvSource({
                "신규, 4.91, 5.10, NEW, 0.19",
                "변동, 6.97, 6.98, INCREASE, 0.01",
                "변동, 6.98, 6.98, UNCHANGED, 0",
                "변동, 6.99, 6.98, DECREASE, -0.01",
                "변경, 28.25, 28.25, UNCHANGED, 0",
                "변동ㆍ변경, 15.60, 14.19, DECREASE, -1.41",
                "변동, 5.0, 5.00, UNCHANGED, 0"
        })
        void 직전과_이번_비율로_세부_유형과_증감을_정한다(
                String kind,
                String previous,
                String holding,
                DisclosureSubType subType,
                BigDecimal changePoint) {
            // when
            DisclosureDetail detail = parser.parse(보고(kind, previous, holding)).detail();

            // then
            MajorStakeFacts facts = (MajorStakeFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.CERTAIN);
                s.assertThat(detail.subType()).isEqualTo(subType);
                s.assertThat(facts.holdingPercent()).isEqualByComparingTo(holding);
                s.assertThat(facts.previousPercent()).isEqualByComparingTo(previous);
                s.assertThat(facts.changePoint()).isEqualByComparingTo(changePoint);
            });
        }

        @Test
        @Tag("REQ-CLS-30")
        void 신규가_아닌데_직전_비율이_없으면_보유비율만_남기고_UNCERTAIN이다() {
            // when
            DisclosureDetail detail = parser.parse(보고("변동", "-", "6.98")).detail();

            // then
            MajorStakeFacts facts = (MajorStakeFacts) detail.facts();
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(detail.subType()).isNull();
                s.assertThat(facts.holdingPercent()).isEqualByComparingTo("6.98");
                s.assertThat(facts.changePoint()).isNull();
            });
        }

        @ParameterizedTest(name = "직전 {0}, 이번 {1}")
        @CsvSource({"5.01, -", "5.01, 약 7", "약 5, 6.98"})
        @Tag("REQ-CLS-29")
        @Tag("REQ-CLS-30")
        void 이번_비율이_없거나_읽을_수_없는_비율이_있으면_숫자_없이_UNCERTAIN이다(String previous, String holding) {
            // when
            DisclosureDetail detail = parser.parse(보고("변동", previous, holding)).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(detail.facts()).isNull();
            });
        }

        @Test
        @Tag("REQ-CLS-30")
        void 보고구분이_비면_비율만으로_유형을_정하지_않고_UNCERTAIN이다() {
            // when
            DisclosureDetail detail = parser.parse(보고("-", "4.91", "5.10")).detail();

            // then
            assertSoftly(s -> {
                s.assertThat(detail.confidence()).isEqualTo(Confidence.UNCERTAIN);
                s.assertThat(detail.subType()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("읽을 수 없는 원문이면")
    @Tag("REQ-CLS-30")
    class Unreadable {

        static Stream<DisclosureDetailParser> parsers() {
            return Stream.of(new StockCancelParser(), new BonusIssueParser(), new MajorStakeParser());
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
