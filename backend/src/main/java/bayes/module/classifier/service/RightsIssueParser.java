package bayes.module.classifier.service;

import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.RightsIssueFacts;
import bayes.domain.disclosure.RightsIssueMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

@Component
public class RightsIssueParser implements DisclosureDetailParser {

    private static final String METHOD = "CI_MTH";
    private static final String FACILITY = "FND_USE1";
    private static final String BUSINESS_ACQUISITION = "FND_USE_SQ";
    private static final String OPERATION = "FND_USE2";
    private static final String DEBT_REPAYMENT = "FND_USE_RD";
    private static final String SECURITIES_ACQUISITION = "ANC_ACQ_AMT";
    private static final String OTHER = "FND_USE3";
    private static final List<String> AMOUNTS = List.of(FACILITY, BUSINESS_ACQUISITION, OPERATION, DEBT_REPAYMENT,
            SECURITIES_ACQUISITION, OTHER);

    @Override
    public DisclosureTypeCode type() {
        return DisclosureTypeCode.RIGHTS_ISSUE;
    }

    @Override
    public ParseResult parse(String document) {
        Map<String, String> cells = DisclosureCells.byCode(document);
        if (!cells.containsKey(METHOD)) {
            return ParseResult.uncertain(null, null, "증자방식 칸 없음");
        }

        DisclosureSubType subType = RightsIssueMethod.subTypeOf(cells.get(METHOD));
        if (AMOUNTS.stream().anyMatch(code -> DisclosureCells.isUnreadable(cells.get(code)))) {
            return ParseResult.uncertain(subType, null, "읽을 수 없는 자금 금액");
        }
        RightsIssueFacts facts = factsOf(cells);
        if (facts == null) {
            return ParseResult.uncertain(subType, null, "자금 금액 없음");
        }
        if (subType == DisclosureSubType.MIXED) {
            return ParseResult.uncertain(subType, facts, "증자방식을 하나로 정할 수 없음");
        }
        return ParseResult.certain(subType, facts);
    }

    // 조달금액 합계 칸은 원문에 없다. 자금 목적의 합으로 구한다 (research/dart/RESULT.md)
    private static RightsIssueFacts factsOf(Map<String, String> cells) {
        BigDecimal facility = DisclosureCells.number(cells.get(FACILITY));
        BigDecimal businessAcquisition = DisclosureCells.number(cells.get(BUSINESS_ACQUISITION));
        BigDecimal operation = DisclosureCells.number(cells.get(OPERATION));
        BigDecimal debtRepayment = DisclosureCells.number(cells.get(DEBT_REPAYMENT));
        BigDecimal securitiesAcquisition = DisclosureCells.number(cells.get(SECURITIES_ACQUISITION));
        BigDecimal other = DisclosureCells.number(cells.get(OTHER));

        BigDecimal total = Stream
                .of(facility, businessAcquisition, operation, debtRepayment, securitiesAcquisition, other)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (!DisclosureCells.isPositive(total)) {
            return null;
        }
        return new RightsIssueFacts(total, facility, businessAcquisition, operation, debtRepayment,
                securitiesAcquisition, other, null);
    }
}
