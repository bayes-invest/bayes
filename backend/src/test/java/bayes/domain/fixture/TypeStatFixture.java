package bayes.domain.fixture;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import bayes.domain.stats.TypeStatRule;

import java.time.LocalDate;
import java.util.List;

public final class TypeStatFixture {

    private static final LocalDate PERIOD_FROM = LocalDate.of(2021, 1, 4);
    private static final LocalDate PERIOD_TO = LocalDate.of(2025, 10, 31);
    private static final double MEAN_CAR = 0.012;
    private static final double MEDIAN_CAR = 0.004;
    private static final double WIN_RATE = 0.55;
    private static final double STD_CAR = 0.08;
    private static final double T_STAT = 2.1;
    private static final double MEAN_RET = 0.015;
    private static final double MEDIAN_RET = 0.006;
    private static final double RET_WIN_RATE = 0.53;

    private TypeStatFixture() {
    }

    public static TypeStat 통계(DisclosureTypeCode type, StatMarket market, int win, int sampleN) {
        return 통계(type, TypeStatRule.ALL_SUB_TYPES, market, win, sampleN);
    }

    public static TypeStat 통계(DisclosureTypeCode type, String subType, StatMarket market, int win, int sampleN) {
        return new TypeStat(type, subType, market, win, MEAN_CAR, MEDIAN_CAR, WIN_RATE, STD_CAR,
                T_STAT, MEAN_RET, MEDIAN_RET, RET_WIN_RATE, 한_구간에_모두(sampleN), 한_구간에_모두(sampleN), sampleN, PERIOD_FROM,
                PERIOD_TO, sampleN >= TypeStatRule.MIN_VISIBLE_SAMPLE);
    }

    private static List<Integer> 한_구간에_모두(int sampleN) {
        return List.of(0, 0, 0, 0, sampleN, 0, 0, 0);
    }
}
