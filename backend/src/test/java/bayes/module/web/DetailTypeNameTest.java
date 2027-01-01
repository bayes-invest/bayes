package bayes.module.web;

import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-39")
class DetailTypeNameTest {

    @ParameterizedTest
    @CsvSource({
            "RIGHTS_ISSUE, THIRD_PARTY, CERTAIN, 제3자배정 유상증자",
            "RIGHTS_ISSUE, SHAREHOLDER, CERTAIN, 주주배정 유상증자",
            "RIGHTS_ISSUE, PUBLIC, CERTAIN, 일반공모 유상증자",
            "CB_ISSUE, PRIVATE, CERTAIN, 사모 전환사채",
            "CB_ISSUE, PUBLIC, CERTAIN, 공모 전환사채",
            "BUYBACK, DIRECT, CERTAIN, 자기주식 직접 취득",
            "BUYBACK, TRUST, CERTAIN, 자기주식 신탁 취득",
            "STOCK_CANCEL, , CERTAIN, 주식 소각",
            "BONUS_ISSUE, , CERTAIN, 무상증자",
            "SUPPLY_CONTRACT, , CERTAIN, 공급계약",
            "MAJOR_STAKE, INCREASE, CERTAIN, 대량보유"})
    void 세부_유형까지_읽었으면_그_이름이다(
            DisclosureTypeCode type,
            DisclosureSubType subType,
            Confidence confidence,
            String expected) {
        // when & then
        assertThat(DetailTypeName.of(type, subType, confidence)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "RIGHTS_ISSUE, MIXED, UNCERTAIN, 유상증자",
            "RIGHTS_ISSUE, THIRD_PARTY, UNCERTAIN, 유상증자",
            "RIGHTS_ISSUE, , , 유상증자",
            "CB_ISSUE, , UNCERTAIN, 전환사채",
            "BUYBACK, DIRECT, UNCERTAIN, 자기주식 취득"})
    void 세부_유형이_확실하지_않으면_유형_이름만_쓴다(
            DisclosureTypeCode type,
            DisclosureSubType subType,
            Confidence confidence,
            String expected) {
        // when & then
        assertThat(DetailTypeName.of(type, subType, confidence)).isEqualTo(expected);
    }
}
