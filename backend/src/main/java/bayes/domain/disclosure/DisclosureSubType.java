package bayes.domain.disclosure;

public enum DisclosureSubType {
    // RIGHTS_ISSUE
    THIRD_PARTY,
    SHAREHOLDER,
    MIXED,
    // RIGHTS_ISSUE, CB_ISSUE
    PUBLIC,
    // CB_ISSUE
    PRIVATE,
    // BUYBACK
    DIRECT,
    TRUST,
    // MAJOR_STAKE
    INCREASE,
    DECREASE,
    NEW,
    UNCHANGED
}
