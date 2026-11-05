package bayes.domain.disclosure;

import java.time.LocalDate;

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

    public boolean isListed() {
        throw new UnsupportedOperationException();
    }
}
