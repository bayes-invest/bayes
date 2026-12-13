package bayes.domain.fixture;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.DisclosureTypeRule;

public final class DisclosureTypeRuleFixture {

    private DisclosureTypeRuleFixture() {
    }

    public static DisclosureTypeRule 사용(DisclosureTypeCode code, String nameRegex) {
        return new DisclosureTypeRule(code, nameRegex, true, true);
    }

    public static DisclosureTypeRule 사용_안함(DisclosureTypeCode code, String nameRegex) {
        return new DisclosureTypeRule(code, nameRegex, true, false);
    }

    public static DisclosureTypeRule 기타() {
        return new DisclosureTypeRule(DisclosureTypeCode.OTHER, null, false, true);
    }
}
