package bayes.module.classifier.service;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.SupplyContractFacts;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class SupplyContractParser implements DisclosureDetailParser {

    private static final Pattern BODY_START = Pattern.compile("1\\.판매.?공급계약(내용|구분)$");
    private static final Pattern AMOUNT = Pattern.compile("계약금액(총액)?\\(원\\)");
    private static final Pattern SALES_PERCENT = Pattern.compile("매출액대비\\(%\\)");

    @Override
    public DisclosureTypeCode type() {
        return DisclosureTypeCode.SUPPLY_CONTRACT;
    }

    @Override
    public ParseResult parse(String document) {
        List<String> cells = DisclosureCells.bodyCells(document, BODY_START);
        BigDecimal amount = DisclosureCells.number(DisclosureCells.rightOf(cells, AMOUNT));
        BigDecimal salesPercent = DisclosureCells.number(DisclosureCells.rightOf(cells, SALES_PERCENT));

        if (amount == null && salesPercent == null) {
            return ParseResult.uncertain(null, null, "계약금액과 매출액 대비 없음");
        }
        SupplyContractFacts facts = new SupplyContractFacts(amount, salesPercent);
        if (!DisclosureCells.isPositive(amount) || salesPercent == null) {
            return ParseResult.uncertain(null, facts, "계약금액이나 매출액 대비 없음");
        }
        return ParseResult.certain(null, facts);
    }
}
