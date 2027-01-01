package bayes.domain.disclosure;

public record ParseResult(DisclosureDetail detail, String reason) {

    public static ParseResult certain(DisclosureSubType subType, DisclosureFacts facts) {
        return new ParseResult(new DisclosureDetail(subType, Confidence.CERTAIN, facts), null);
    }

    public static ParseResult uncertain(DisclosureSubType subType, DisclosureFacts facts, String reason) {
        return new ParseResult(new DisclosureDetail(subType, Confidence.UNCERTAIN, facts), reason);
    }
}
