package bayes.module.classifier.service;

import bayes.domain.disclosure.CbIssueFacts;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class CbIssueParser implements DisclosureDetailParser {

    private static final String METHOD = "ISSU_MTH";
    private static final String FACE_AMOUNT = "DNM_SUM";
    private static final String CONVERSION_PRICE = "EXE_PRC";
    private static final String PRIVATE = "사모";
    private static final String PUBLIC = "공모";

    @Override
    public DisclosureTypeCode type() {
        return DisclosureTypeCode.CB_ISSUE;
    }

    @Override
    public ParseResult parse(String document) {
        Map<String, String> cells = DisclosureCells.byCode(document);
        DisclosureSubType subType = subTypeOf(cells.get(METHOD));
        BigDecimal faceAmount = DisclosureCells.number(cells.get(FACE_AMOUNT));
        BigDecimal conversionPrice = DisclosureCells.number(cells.get(CONVERSION_PRICE));

        if (faceAmount == null && conversionPrice == null) {
            return ParseResult.uncertain(subType, null, "권면총액과 전환가액 없음");
        }
        CbIssueFacts facts = new CbIssueFacts(faceAmount, conversionPrice, null);
        if (!DisclosureCells.isPositive(faceAmount) || !DisclosureCells.isPositive(conversionPrice)) {
            return ParseResult.uncertain(subType, facts, "권면총액이나 전환가액 없음");
        }
        if (subType == null) {
            return ParseResult.uncertain(null, facts, "발행방법을 읽을 수 없음");
        }
        return ParseResult.certain(subType, facts);
    }

    private static DisclosureSubType subTypeOf(String method) {
        if (PRIVATE.equals(method)) {
            return DisclosureSubType.PRIVATE;
        }
        return PUBLIC.equals(method) ? DisclosureSubType.PUBLIC : null;
    }
}
