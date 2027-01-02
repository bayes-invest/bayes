package bayes.domain.stats;

import bayes.domain.market.Market;
import bayes.domain.stats.port.TypeStatQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static bayes.domain.disclosure.DisclosureTypeCode.CB_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static bayes.domain.fixture.TypeStatFixture.통계;
import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-STAT-24")
class TypeStatLookupTest {

    private static final String SUB = TypeStatRule.ALL_SUB_TYPES;
    private static final int WIN_0 = 0;
    private static final int WIN_5 = 5;
    private static final int WIN_20 = 20;

    private static TypeStatLookup 저장된(TypeStat... rows) {
        List<TypeStat> saved = List.of(rows);
        TypeStatQuery query = (type, subType, market) -> saved.stream()
                .filter(row -> row.typeCode() == type && row.subType().equals(subType) && row.market() == market)
                .toList();
        return new TypeStatLookup(query);
    }

    @Nested
    @DisplayName("시장 통계의 표본으로 고를 때")
    class MarketSample {

        @Test
        void 시장_표본이_30건이면_그_시장_통계를_고르고_전체_시장_기준이_아니다() {
            // given
            TypeStat kosdaq = 통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_5, 30);
            TypeStatLookup lookup = 저장된(kosdaq, 통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 100));

            // when
            Optional<StatChoice> choice = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5);

            // then
            assertThat(choice).contains(new StatChoice(kosdaq, false));
        }

        @Test
        void 시장_표본이_29건이면_ALL_통계를_고르고_전체_시장_기준이다() {
            // given
            TypeStat all = 통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 100);
            TypeStatLookup lookup = 저장된(통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_5, 29), all);

            // when
            Optional<StatChoice> choice = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5);

            // then
            assertThat(choice).contains(new StatChoice(all, true));
        }

        @Test
        void 그_시장의_통계_행이_없으면_ALL_통계를_고른다() {
            // given
            TypeStat all = 통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 100);
            TypeStatLookup lookup = 저장된(통계(RIGHTS_ISSUE, StatMarket.KOSPI, WIN_5, 100), all);

            // when
            Optional<StatChoice> choice = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5);

            // then
            assertThat(choice).contains(new StatChoice(all, true));
        }

        @Test
        void 코스피_종목은_코스피_통계를_고른다() {
            // given
            TypeStat kospi = 통계(RIGHTS_ISSUE, StatMarket.KOSPI, WIN_5, 50);
            TypeStatLookup lookup = 저장된(kospi, 통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_5, 200),
                    통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 250));

            // when
            Optional<StatChoice> choice = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSPI, WIN_5);

            // then
            assertThat(choice).contains(new StatChoice(kospi, false));
        }

        @Test
        void 유형이_다른_통계는_쓰지_않는다() {
            // given
            TypeStatLookup lookup = 저장된(통계(CB_ISSUE, StatMarket.KOSDAQ, WIN_5, 100),
                    통계(CB_ISSUE, StatMarket.ALL, WIN_5, 100));

            // when & then
            assertThat(lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5)).isEmpty();
        }
    }

    @Nested
    @DisplayName("ALL 통계도 표본이 부족할 때")
    @Tag("REQ-STAT-21")
    class AllSample {

        @Test
        void ALL_표본이_30건이면_ALL_통계를_고른다() {
            // given
            TypeStat all = 통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 30);
            TypeStatLookup lookup = 저장된(통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_5, 10), all);

            // when
            Optional<StatChoice> choice = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5);

            // then
            assertThat(choice).contains(new StatChoice(all, true));
        }

        @Test
        void ALL_표본이_29건이면_노출하지_않는다() {
            // given
            TypeStatLookup lookup = 저장된(통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_5, 10),
                    통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 29));

            // when & then
            assertThat(lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5)).isEmpty();
        }

        @Test
        void 시장과_ALL_통계_행이_모두_없으면_노출하지_않는다() {
            // when & then
            assertThat(저장된().find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5)).isEmpty();
        }
    }

    @Nested
    @DisplayName("창마다 따로 판정할 때 (PLAN-54 D1)")
    class PerWindow {

        @Test
        void 창_5는_30건이고_창_20은_29건이면_창_5는_시장_통계_창_20은_ALL_통계다() {
            // given
            TypeStat kosdaq5 = 통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_5, 30);
            TypeStat all20 = 통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_20, 90);
            TypeStatLookup lookup = 저장된(kosdaq5, 통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_20, 29),
                    통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 100), all20);

            // when
            Optional<StatChoice> win5 = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5);
            Optional<StatChoice> win20 = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_20);

            // then
            assertThat(win5).contains(new StatChoice(kosdaq5, false));
            assertThat(win20).contains(new StatChoice(all20, true));
        }

        @Test
        void 다른_창의_표본이_충분해도_요청한_창의_시장_행이_없으면_ALL_통계다() {
            // given
            TypeStat all5 = 통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 100);
            TypeStatLookup lookup = 저장된(통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_0, 100), all5);

            // when
            Optional<StatChoice> choice = lookup.find(RIGHTS_ISSUE, SUB, Market.KOSDAQ, WIN_5);

            // then
            assertThat(choice).contains(new StatChoice(all5, true));
        }
    }

    @Nested
    @DisplayName("여러 창을 한 번에 고를 때")
    class AllWindows {

        @Test
        void 창마다_판정하고_ALL도_부족한_창은_뺀다() {
            // given
            TypeStat kosdaq0 = 통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_0, 30);
            TypeStat all5 = 통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_5, 30);
            TypeStatLookup lookup = 저장된(kosdaq0, 통계(RIGHTS_ISSUE, StatMarket.KOSDAQ, WIN_5, 29), all5,
                    통계(RIGHTS_ISSUE, StatMarket.ALL, WIN_20, 29));

            // when & then
            assertThat(lookup.findAll(RIGHTS_ISSUE, SUB, Market.KOSDAQ, List.of(WIN_0, WIN_5, WIN_20)))
                    .containsExactly(new StatChoice(kosdaq0, false), new StatChoice(all5, true));
        }

        @Test
        void 창이_여럿이어도_시장마다_한_번만_읽는다() {
            // given
            List<StatMarket> reads = new ArrayList<>();
            TypeStatLookup lookup = new TypeStatLookup((type, subType, market) -> {
                reads.add(market);
                return List.of();
            });

            // when
            lookup.findAll(RIGHTS_ISSUE, SUB, Market.KOSDAQ, List.of(WIN_0, WIN_5, WIN_20));

            // then
            assertThat(reads).containsExactly(StatMarket.KOSDAQ, StatMarket.ALL);
        }
    }
}
