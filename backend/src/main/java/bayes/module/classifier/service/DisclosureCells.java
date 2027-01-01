package bayes.module.classifier.service;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** 공시 원문의 표에서 칸 값을 찾는다. 주요사항보고서는 칸의 코드로, 거래소 공시는 라벨의 오른쪽 칸으로 찾는다. */
final class DisclosureCells {

    private static final Pattern BLANK = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern UNIT = Pattern.compile("[,원%]");
    private static final Pattern NUMBER = Pattern.compile("[0-9]+(\\.[0-9]+)?");
    private static final String LINE_BREAK = "&cr;";
    private static final String EMPTY_VALUE = "-";
    private static final String CODED_CELLS = "te, tu";
    private static final String HTML_CELLS = "td, th";
    private static final List<String> CODE_ATTRIBUTES = List.of("ACODE", "AUNIT");

    private DisclosureCells() {
    }

    static Map<String, String> byCode(String document) {
        Document parsed = Jsoup.parse(document.replace(LINE_BREAK, " "), Parser.xmlParser());
        Map<String, String> codeToValue = new HashMap<>();
        for (Element cell : parsed.select(CODED_CELLS)) {
            for (String attribute : CODE_ATTRIBUTES) {
                if (cell.hasAttr(attribute)) {
                    codeToValue.putIfAbsent(cell.attr(attribute), withoutBlank(cell.text()));
                }
            }
        }
        return codeToValue;
    }

    /** 정정공시는 앞의 정정 전후 표에 같은 라벨이 먼저 나온다. bodyStart에 맞는 마지막 칸부터 본문으로 본다. */
    static List<String> bodyCells(String document, Pattern bodyStart) {
        List<String> cells = Jsoup.parse(document)
                .select(HTML_CELLS)
                .stream()
                .map(cell -> withoutBlank(cell.text()))
                .toList();
        for (int i = cells.size() - 1; i >= 0; i--) {
            if (bodyStart.matcher(cells.get(i)).lookingAt()) {
                return cells.subList(i, cells.size());
            }
        }
        return List.of();
    }

    static String rightOf(List<String> cells, Pattern label) {
        for (int i = 0; i < cells.size() - 1; i++) {
            if (label.matcher(cells.get(i)).matches()) {
                return cells.get(i + 1);
            }
        }
        return null;
    }

    private static String withoutBlank(String text) {
        return BLANK.matcher(text).replaceAll("");
    }

    static BigDecimal number(String value) {
        return Optional.ofNullable(value)
                .filter(text -> !EMPTY_VALUE.equals(text))
                .map(text -> UNIT.matcher(text).replaceAll(""))
                .filter(text -> NUMBER.matcher(text).matches())
                .map(BigDecimal::new)
                .orElse(null);
    }

    /** 값이 적혀 있는데 숫자로 읽지 못한 칸. "-"와 빈 칸은 값이 없는 것이라 해당하지 않는다. */
    static boolean isUnreadable(String value) {
        return !isBlank(value) && number(value) == null;
    }

    static boolean isBlank(String value) {
        return value == null || value.isEmpty() || EMPTY_VALUE.equals(value);
    }

    static boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }
}
