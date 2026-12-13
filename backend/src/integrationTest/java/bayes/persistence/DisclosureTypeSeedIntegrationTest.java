package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.DisclosureClassifier;
import bayes.domain.disclosure.DisclosureTypeCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

// 제목은 로컬 백필(2021-11-24 ~ 2026-11-25)에 실제로 있는 report_nm이다 (PLAN-48 사전 조사)
@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-CLS-02")
class DisclosureTypeSeedIntegrationTest {

    private final DisclosureClassifier classifier;

    DisclosureTypeSeedIntegrationTest(JdbcDisclosureTypeRepository repository) {
        this.classifier = DisclosureClassifier.of(repository.findAll());
    }

    @ParameterizedTest(name = "{0} → {1}")
    @Tag("REQ-CLS-03")
    @CsvSource(delimiter = '|', textBlock = """
            주요사항보고서(유상증자결정)                         | RIGHTS_ISSUE
            [기재정정]주요사항보고서(유상증자결정)               | RIGHTS_ISSUE
            [첨부정정]주요사항보고서(유상증자결정)               | RIGHTS_ISSUE
            유상증자결정                                         | RIGHTS_ISSUE
            [기재정정]유상증자결정                               | RIGHTS_ISSUE
            유상증자결정(종속회사의주요경영사항)                 | OTHER
            [기재정정]유상증자결정(종속회사의주요경영사항)       | OTHER
            주요사항보고서(유상증자결정)(자회사의주요경영사항)   | OTHER
            주요사항보고서(유무상증자결정)                       | OTHER
            [기재정정]주요사항보고서(유무상증자결정)             | OTHER
            유상증자최종발행가액확정                             | OTHER
            권리락(유상증자)                                     | OTHER
            증권발행결과(자율공시)(제3자배정유상증자)            | OTHER
            """)
    void 유상증자(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @Tag("REQ-CLS-04")
    @CsvSource(delimiter = '|', textBlock = """
            주요사항보고서(전환사채권발행결정)                   | CB_ISSUE
            [기재정정]주요사항보고서(전환사채권발행결정)         | CB_ISSUE
            [첨부추가]주요사항보고서(전환사채권발행결정)         | CB_ISSUE
            [정정명령부과]주요사항보고서(전환사채권발행결정)     | CB_ISSUE
            주요사항보고서(자기전환사채매도결정)                 | OTHER
            주요사항보고서(자기전환사채만기전취득결정)           | OTHER
            전환사채(해외전환사채포함)발행후만기전사채취득       | OTHER
            주요사항보고서(전환사채매수선택권행사자지정)         | OTHER
            """)
    void 전환사채(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @Tag("REQ-CLS-05")
    @CsvSource(delimiter = '|', textBlock = """
            주요사항보고서(자기주식취득결정)                                   | BUYBACK
            주요사항보고서(자기주식취득신탁계약체결결정)                       | BUYBACK
            [연장결정]주요사항보고서(자기주식취득신탁계약체결결정)             | BUYBACK
            [기재정정]자기주식취득신탁계약체결결정                             | BUYBACK
            주요사항보고서(자기주식취득신탁계약해지결정)                       | OTHER
            주요사항보고서(자기주식취득결정)(자회사의주요경영사항)             | OTHER
            주요사항보고서(자기주식취득신탁계약체결결정)(자회사의주요경영사항) | OTHER
            """)
    void 자기주식_취득(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @Tag("REQ-CLS-06")
    @CsvSource(delimiter = '|', textBlock = """
            주식소각결정                         | STOCK_CANCEL
            [기재정정]주식소각결정               | STOCK_CANCEL
            [첨부추가]주식소각결정               | STOCK_CANCEL
            주식소각결정(자회사의주요경영사항)   | OTHER
            """)
    void 주식소각(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @Tag("REQ-CLS-07")
    @CsvSource(delimiter = '|', textBlock = """
            주요사항보고서(무상증자결정)             | BONUS_ISSUE
            [기재정정]주요사항보고서(무상증자결정)   | BONUS_ISSUE
            무상증자결정                             | BONUS_ISSUE
            권리락(무상증자)                         | OTHER
            주권매매거래정지(무상증자)               | OTHER
            """)
    void 무상증자(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @Tag("REQ-CLS-08")
    @CsvSource(delimiter = '|', textBlock = """
            단일판매ㆍ공급계약체결                                   | SUPPLY_CONTRACT
            [기재정정]단일판매ㆍ공급계약체결                         | SUPPLY_CONTRACT
            단일판매ㆍ공급계약체결(자율공시)                         | SUPPLY_CONTRACT
            [기재정정]단일판매ㆍ공급계약체결(자율공시)               | SUPPLY_CONTRACT
            단일판매ㆍ공급계약체결(자회사의주요경영사항)             | OTHER
            [기재정정]단일판매ㆍ공급계약체결(자회사의주요경영사항)   | OTHER
            단일판매ㆍ공급계약해지                                   | OTHER
            단일판매ㆍ공급계약해지(자율공시)                         | OTHER
            주권매매거래정지(단일판매공급계약)                       | OTHER
            유동성공급계약의체결                                     | OTHER
            """)
    void 공급계약(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @Tag("REQ-CLS-09")
    @CsvSource(delimiter = '|', textBlock = """
            주식등의대량보유상황보고서(일반)             | MAJOR_STAKE
            주식등의대량보유상황보고서(약식)             | MAJOR_STAKE
            [기재정정]주식등의대량보유상황보고서(일반)   | MAJOR_STAKE
            [기재정정]주식등의대량보유상황보고서(약식)   | MAJOR_STAKE
            """)
    void 대량보유(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @Tag("REQ-CLS-01")
    @CsvSource(delimiter = '|', textBlock = """
            주요사항보고서 (유상증자결정)    | RIGHTS_ISSUE
            단일판매ㆍ공급계약체결           | SUPPLY_CONTRACT
            """)
    void 제목의_공백은_판정에_영향이_없다(String reportNm, DisclosureTypeCode expected) {
        // when & then
        assertThat(classifier.classify(reportNm)).isEqualTo(expected);
    }
}
