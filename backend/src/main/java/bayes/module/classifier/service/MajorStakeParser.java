package bayes.module.classifier.service;

import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.MajorStakeFacts;
import bayes.domain.disclosure.ParseResult;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class MajorStakeParser implements DisclosureDetailParser {

    private static final String REPORT_KIND = "RPT_DST1";
    private static final String PREVIOUS_PERCENT = "SUM_BMT_RT";
    private static final String HOLDING_PERCENT = "SUM_TMT_RT";
    private static final String NEW_REPORT = "신규";

    @Override
    public DisclosureTypeCode type() {
        return DisclosureTypeCode.MAJOR_STAKE;
    }

    @Override
    public ParseResult parse(String document) {
        Map<String, String> cells = DisclosureCells.byCode(document);
        if (DisclosureCells.isUnreadable(cells.get(PREVIOUS_PERCENT))
                || DisclosureCells.isUnreadable(cells.get(HOLDING_PERCENT))) {
            return ParseResult.uncertain(null, null, "읽을 수 없는 보유비율");
        }
        BigDecimal previous = DisclosureCells.number(cells.get(PREVIOUS_PERCENT));
        BigDecimal holding = DisclosureCells.number(cells.get(HOLDING_PERCENT));
        if (holding == null) {
            return ParseResult.uncertain(null, null, "보유비율 없음");
        }

        MajorStakeFacts facts = MajorStakeFacts.of(holding, previous);
        String reportKind = cells.get(REPORT_KIND);
        if (DisclosureCells.isBlank(reportKind)) {
            return ParseResult.uncertain(null, facts, "보고구분 없음");
        }
        if (reportKind.contains(NEW_REPORT)) {
            return ParseResult.certain(DisclosureSubType.NEW, facts);
        }
        if (previous == null) {
            return ParseResult.uncertain(null, facts, "직전 보유비율 없음");
        }
        return ParseResult.certain(directionOf(facts.changePoint()), facts);
    }

    private static DisclosureSubType directionOf(BigDecimal changePoint) {
        return switch (changePoint.signum()) {
            case 1 -> DisclosureSubType.INCREASE;
            case -1 -> DisclosureSubType.DECREASE;
            default -> DisclosureSubType.UNCHANGED;
        };
    }
}
