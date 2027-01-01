package bayes.domain.disclosure;

import java.util.regex.Pattern;

public final class RightsIssueMethod {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final String THIRD_PARTY = "제3자배정";
    private static final String SHAREHOLDER = "주주배정";
    private static final String PUBLIC = "일반공모";
    private static final String SHAREHOLDER_PRIORITY = "주주우선공모";

    private RightsIssueMethod() {
    }

    public static DisclosureSubType subTypeOf(String method) {
        if (method == null) {
            return DisclosureSubType.MIXED;
        }
        String name = WHITESPACE.matcher(method).replaceAll("");
        boolean thirdParty = name.contains(THIRD_PARTY);
        boolean shareholder = name.contains(SHAREHOLDER);
        boolean publicOffering = name.contains(PUBLIC);

        if (name.contains(SHAREHOLDER_PRIORITY)) {
            return DisclosureSubType.MIXED;
        }
        if (shareholder && !thirdParty) {
            return DisclosureSubType.SHAREHOLDER;
        }
        if (thirdParty && !shareholder && !publicOffering) {
            return DisclosureSubType.THIRD_PARTY;
        }
        if (publicOffering && !thirdParty) {
            return DisclosureSubType.PUBLIC;
        }
        return DisclosureSubType.MIXED;
    }
}
