package bayes.domain.disclosure;

public record DisclosureTypeRule(DisclosureTypeCode code, String nameRegex, boolean important, boolean enabled) {
}
