package bayes.domain.stats;

import bayes.domain.disclosure.DisclosureTypeCode;

import java.time.LocalDate;
import java.util.Objects;

/** 같은 종목 공시 중 표본 선별에 쓰는 값. important는 disclosure_type.is_important. */
public record EventCandidate(
        String rceptNo,
        DisclosureTypeCode type,
        LocalDate d0,
        boolean correction,
        boolean important) {

    public EventCandidate {
        Objects.requireNonNull(rceptNo, "rceptNo");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(d0, "d0");
    }
}
