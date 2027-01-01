package bayes.module.classifier.service;

import bayes.domain.disclosure.BuybackFacts;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class BuybackParser implements DisclosureDetailParser {

    private static final String COMMON_STOCK_AMOUNT = "ACQ_OSTK_PRC";
    private static final String OTHER_STOCK_AMOUNT = "ACQ_ESTK_PRC";
    private static final String TRUST_AMOUNT = "SIG_PRC";
    private static final List<String> DIRECT_AMOUNTS = List.of(COMMON_STOCK_AMOUNT, OTHER_STOCK_AMOUNT);

    @Override
    public DisclosureTypeCode type() {
        return DisclosureTypeCode.BUYBACK;
    }

    @Override
    public ParseResult parse(String document) {
        Map<String, String> cells = DisclosureCells.byCode(document);
        if (cells.containsKey(TRUST_AMOUNT)) {
            return resultOf(DisclosureSubType.TRUST, DisclosureCells.number(cells.get(TRUST_AMOUNT)));
        }
        if (cells.containsKey(COMMON_STOCK_AMOUNT) || cells.containsKey(OTHER_STOCK_AMOUNT)) {
            if (DIRECT_AMOUNTS.stream().anyMatch(code -> DisclosureCells.isUnreadable(cells.get(code)))) {
                return ParseResult.uncertain(DisclosureSubType.DIRECT, null, "읽을 수 없는 취득 금액");
            }
            return resultOf(DisclosureSubType.DIRECT, directAmount(cells));
        }
        return ParseResult.uncertain(null, null, "취득 금액 칸 없음");
    }

    private static ParseResult resultOf(DisclosureSubType subType, BigDecimal amount) {
        if (!DisclosureCells.isPositive(amount)) {
            return ParseResult.uncertain(subType, null, "취득 금액 없음");
        }
        return ParseResult.certain(subType, new BuybackFacts(amount, null));
    }

    private static BigDecimal directAmount(Map<String, String> cells) {
        return DIRECT_AMOUNTS.stream()
                .map(code -> DisclosureCells.number(cells.get(code)))
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
