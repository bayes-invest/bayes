package bayes.module.classifier.service;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import bayes.domain.disclosure.StockCancelFacts;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Component
public class StockCancelParser implements DisclosureDetailParser {

    private static final Pattern BODY_START = Pattern.compile("1\\.소각할주식의종류와수$");
    private static final Pattern ISSUED_SHARES = Pattern.compile("2\\.발행주식총수");
    private static final Pattern COMMON_SHARES = Pattern.compile("보통주식\\(주\\)");
    private static final Pattern OTHER_SHARES = Pattern.compile("종류주식\\(주\\)");
    private static final Pattern AMOUNT = Pattern.compile("4\\.소각예정금액\\(원\\)");

    @Override
    public DisclosureTypeCode type() {
        return DisclosureTypeCode.STOCK_CANCEL;
    }

    @Override
    public ParseResult parse(String document) {
        List<String> cells = DisclosureCells.bodyCells(document, BODY_START);
        // 발행주식 총수 밑에도 같은 라벨이 있어 그 앞까지만 본다
        List<String> canceled = cells.stream().takeWhile(cell -> !ISSUED_SHARES.matcher(cell).matches()).toList();
        String amount = DisclosureCells.rightOf(cells, AMOUNT);
        String commonShares = DisclosureCells.rightOf(canceled, COMMON_SHARES);
        String otherShares = DisclosureCells.rightOf(canceled, OTHER_SHARES);

        if (Stream.of(amount, commonShares, otherShares).anyMatch(DisclosureCells::isUnreadable)) {
            return ParseResult.uncertain(null, null, "읽을 수 없는 소각 금액이나 주식 수");
        }
        return resultOf(new StockCancelFacts(DisclosureCells.number(amount), DisclosureCells.number(commonShares),
                DisclosureCells.number(otherShares)));
    }

    private static ParseResult resultOf(StockCancelFacts facts) {
        boolean hasAmount = DisclosureCells.isPositive(facts.amount());
        boolean hasShares = DisclosureCells.isPositive(facts.commonShares())
                || DisclosureCells.isPositive(facts.otherShares());

        if (!hasAmount && !hasShares) {
            return ParseResult.uncertain(null, null, "소각 금액과 주식 수 없음");
        }
        if (!hasAmount || !hasShares) {
            return ParseResult.uncertain(null, facts, "소각 금액이나 주식 수 없음");
        }
        return ParseResult.certain(null, facts);
    }
}
