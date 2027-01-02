package bayes.module.web.dto;

import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.stats.StatChoice;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static bayes.domain.disclosure.DisclosureTypeCode.BONUS_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static bayes.domain.stats.StatMarket.ALL;
import static bayes.domain.stats.StatMarket.KOSDAQ;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Tag("REQ-WEB-05")
class StatListViewTest {

    private static final int WIN = 5;
    private static final int SAMPLE_N = 124;
    private static final double RATIO = 0.01;
    private static final List<Integer> BINS = List.of(0, 0, 0, 0, SAMPLE_N, 0, 0, 0);

    private static MarketStats 표본_기간(StatMarket market, int fromYear, int toYear) {
        TypeStat stat = new TypeStat(BONUS_ISSUE, "ALL", market, WIN, RATIO, RATIO, RATIO, null, null, RATIO, RATIO,
                RATIO, BINS, BINS, SAMPLE_N, LocalDate.of(fromYear, 1, 4), LocalDate.of(toYear, 10, 31), true);
        return new MarketStats(market, List.of(new WindowStat(WIN, new StatChoice(stat, false), SAMPLE_N)));
    }

    private static TypeStats 유형(DisclosureTypeCode type, DisclosureSubType subType, MarketStats... markets) {
        return new TypeStats(type, subType, List.of(markets));
    }

    @Test
    void 표본_기간은_가장_이른_날부터_가장_늦은_날까지다() {
        // given
        List<TypeStats> types = List.of(유형(BONUS_ISSUE, null, 표본_기간(ALL, 2022, 2024), 표본_기간(KOSDAQ, 2023, 2025)),
                유형(RIGHTS_ISSUE, DisclosureSubType.PUBLIC, 표본_기간(ALL, 2021, 2023)));

        // when
        StatListView view = StatListView.from(types);

        // then
        assertThat(view.periodText()).isEqualTo("2021년~2025년");
        assertThat(view.types()).extracting(StatListView.TypeView::periodText)
                .containsExactly("2022년~2025년", "2021년~2023년");
    }

    @Test
    void 세부_유형이_있으면_이름과_코드에_함께_담는다() {
        // given
        List<TypeStats> types = List.of(유형(RIGHTS_ISSUE, DisclosureSubType.PUBLIC, 표본_기간(ALL, 2021, 2025)),
                유형(BONUS_ISSUE, null, 표본_기간(ALL, 2021, 2025)));

        // when
        StatListView view = StatListView.from(types);

        // then
        assertThat(view.types())
                .extracting(StatListView.TypeView::type, StatListView.TypeView::sub, StatListView.TypeView::name)
                .containsExactly(tuple("RIGHTS_ISSUE", "PUBLIC", "일반공모 유상증자"),
                        tuple("BONUS_ISSUE", null, "무상증자"));
    }

    @Test
    void 유형이_없으면_표본_기간도_없다() {
        // when & then
        assertThat(StatListView.from(List.of()).periodText()).isNull();
    }
}
