package bayes.domain.stats;

import bayes.domain.disclosure.DisclosureTypeCode;

import java.time.LocalDate;
import java.util.List;

/** type_stat 한 행 (REQ-DB-14). stdCar, tStat은 표본이 1건이거나 표준편차가 0이면 null. ret은 실제 주가 변화, bins는 구간별 건수 (REQ-STAT-42). */
public record TypeStat(
        DisclosureTypeCode typeCode,
        String subType,
        StatMarket market,
        int win,
        double meanCar,
        double medianCar,
        double winRate,
        Double stdCar,
        Double tStat,
        double meanRet,
        double medianRet,
        double retWinRate,
        List<Integer> carBins,
        List<Integer> retBins,
        int sampleN,
        LocalDate periodFrom,
        LocalDate periodTo,
        boolean visible) {
}
