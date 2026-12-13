package bayes.domain.disclosure;

import bayes.common.error.BayesException;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

import static bayes.common.error.ErrorCode.INVALID_INPUT;

public final class DisclosureClassifier {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final Map<DisclosureTypeCode, Pattern> typeToPattern;

    private DisclosureClassifier(Map<DisclosureTypeCode, Pattern> typeToPattern) {
        this.typeToPattern = typeToPattern;
    }

    public static DisclosureClassifier of(List<DisclosureTypeRule> rules) {
        validate(rules);
        Map<DisclosureTypeCode, Pattern> typeToPattern = rules.stream()
                .filter(rule -> rule.code() != DisclosureTypeCode.OTHER && rule.enabled())
                .collect(Collectors.toUnmodifiableMap(DisclosureTypeRule::code, DisclosureClassifier::compile));
        return new DisclosureClassifier(typeToPattern);
    }

    private static void validate(List<DisclosureTypeRule> rules) {
        long otherCount = rules.stream().filter(rule -> rule.code() == DisclosureTypeCode.OTHER).count();
        if (otherCount != 1) {
            throw new BayesException(INVALID_INPUT, "OTHER rule count=" + otherCount);
        }
        for (DisclosureTypeRule rule : rules) {
            boolean other = rule.code() == DisclosureTypeCode.OTHER;
            if (other != (rule.nameRegex() == null)) {
                throw new BayesException(INVALID_INPUT, "name_regex of " + rule.code());
            }
        }
        long distinct = rules.stream().map(DisclosureTypeRule::code).distinct().count();
        if (distinct != rules.size()) {
            throw new BayesException(INVALID_INPUT, "duplicate type_code");
        }
    }

    private static Pattern compile(DisclosureTypeRule rule) {
        try {
            return Pattern.compile(rule.nameRegex());
        } catch (PatternSyntaxException e) {
            throw new BayesException(INVALID_INPUT, "name_regex of " + rule.code());
        }
    }

    public DisclosureTypeCode classify(String reportNm) {
        String name = WHITESPACE.matcher(reportNm).replaceAll("");
        List<DisclosureTypeCode> matched = typeToPattern.entrySet()
                .stream()
                .filter(entry -> entry.getValue().matcher(name).find())
                .map(Map.Entry::getKey)
                .toList();
        return matched.size() == 1 ? matched.getFirst() : DisclosureTypeCode.OTHER;
    }
}
