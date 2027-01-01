package bayes.module.classifier.service;

import bayes.domain.disclosure.BonusIssueFacts;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class BonusIssueParser implements DisclosureDetailParser {

    private static final String COMMON_PER_SHARE = "NEW_ASN_CST";
    private static final String OTHER_PER_SHARE = "NEW_ASN_PST";

    @Override
    public DisclosureTypeCode type() {
        return DisclosureTypeCode.BONUS_ISSUE;
    }

    @Override
    public ParseResult parse(String document) {
        Map<String, String> cells = DisclosureCells.byCode(document);
        String common = cells.get(COMMON_PER_SHARE);
        String other = cells.get(OTHER_PER_SHARE);
        if (DisclosureCells.isUnreadable(common) || DisclosureCells.isUnreadable(other)) {
            return ParseResult.uncertain(null, null, "읽을 수 없는 배정 주식수");
        }

        BigDecimal commonPerShare = DisclosureCells.number(common);
        BigDecimal otherPerShare = DisclosureCells.number(other);
        if (!DisclosureCells.isPositive(commonPerShare) && !DisclosureCells.isPositive(otherPerShare)) {
            return ParseResult.uncertain(null, null, "배정 주식수 없음");
        }
        return ParseResult.certain(null, new BonusIssueFacts(commonPerShare, otherPerShare));
    }
}
