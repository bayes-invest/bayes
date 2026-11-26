package bayes.domain.event;

import bayes.domain.disclosure.Disclosure;

public record DisclosureClassifiedEvent(String rceptNo, boolean notifiable) {

    public static DisclosureClassifiedEvent from(Disclosure disclosure) {
        return new DisclosureClassifiedEvent(disclosure.getRceptNo(), !disclosure.isCorrection());
    }
}
