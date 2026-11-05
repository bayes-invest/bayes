package bayes.domain.disclosure;

import java.time.LocalDate;
import java.util.Set;

public record RawDisclosure(
        String rceptNo,
        String corpCode,
        String corpName,
        String stockCode,
        String corpCls,
        String reportNm,
        String flrNm,
        LocalDate rceptDt,
        String rm) {

    private static final Set<String> LISTED_CORP_CLS = Set.of("Y", "K");

    public boolean isListed() {
        return corpCls != null && LISTED_CORP_CLS.contains(corpCls);
    }
}
