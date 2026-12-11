package bayes.domain.stats;

import bayes.domain.disclosure.DisclosureTypeCode;

import java.time.LocalDate;

/** type_stat 한 행 (REQ-DB-14). stdCar, tStat은 표본이 1건이거나 표준편차가 0이면 null. */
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
        int sampleN,
        LocalDate periodFrom,
        LocalDate periodTo,
        boolean visible) {
}
