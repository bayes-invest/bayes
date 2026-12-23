package bayes.domain.disclosure;

import java.time.Instant;

/** 목록 한 줄. firstSeenAt은 수집 시각이고 백필 공시는 null이다. */
public record DisclosureListItem(
        String rceptNo,
        String corpName,
        String corpCls,
        String typeLabel,
        boolean correction,
        Instant firstSeenAt) {
}
