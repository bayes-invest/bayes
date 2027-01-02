package bayes.module.web.service;

import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import bayes.domain.stats.TypeStatLookup;
import bayes.domain.stats.TypeStatRule;
import bayes.domain.stats.port.TypeStatQuery;
import bayes.module.web.dto.MarketStats;
import bayes.module.web.dto.TypeStats;
import bayes.module.web.dto.WindowStat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static bayes.domain.disclosure.DisclosureTypeCode.BONUS_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.BUYBACK;
import static bayes.domain.disclosure.DisclosureTypeCode.CB_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.MAJOR_STAKE;
import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.STOCK_CANCEL;
import static bayes.domain.disclosure.DisclosureTypeCode.SUPPLY_CONTRACT;
import static bayes.domain.fixture.TypeStatFixture.통계;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Tag("REQ-WEB-05")
class StatListChooserTest {

    private static final String PUBLIC = DisclosureSubType.PUBLIC.name();
    private static final String WHOLE_TYPE = TypeStatRule.ALL_SUB_TYPES;
    private static final List<Integer> WINDOWS = List.of(0, 1, 5, 20);

    private static List<TypeStats> 목록(List<TypeStat> rows) {
        TypeStatQuery query = (type, subType, market) -> rows.stream()
                .filter(row -> row.typeCode() == type && row.subType().equals(subType) && row.market() == market)
                .toList();
        return new StatListChooser(new TypeStatLookup(query)).choose();
    }

    private static List<TypeStat> 모든_기간(DisclosureTypeCode type, String subType, StatMarket market, int sampleN) {
        return WINDOWS.stream().map(win -> 통계(type, subType, market, win, sampleN)).toList();
    }

    @SafeVarargs
    private static List<TypeStat> 합친(List<TypeStat>... rows) {
        return Stream.of(rows).flatMap(List::stream).toList();
    }

    private static List<WindowStat> 기간들(List<TypeStats> list, StatMarket market) {
        return list.getFirst()
                .markets()
                .stream()
                .filter(each -> each.market() == market)
                .findFirst()
                .orElseThrow()
                .windows();
    }

    @Nested
    @DisplayName("목록에 넣을 유형을 고를 때")
    class Types {

        @Test
        void 세부_유형을_나눈_10개_유형을_정한_차례로_돌려준다() {
            // given
            List<TypeStat> rows = Stream.of(DisclosureTypeCode.values())
                    .flatMap(type -> Stream.concat(Stream.of(WHOLE_TYPE),
                            Stream.of(DisclosureSubType.values()).map(Enum::name))
                            .filter(subType -> type != CB_ISSUE || !subType.equals(PUBLIC))
                            .flatMap(subType -> 모든_기간(type, subType, StatMarket.ALL, 100).stream()))
                    .toList();

            // when & then
            assertThat(목록(rows)).extracting(TypeStats::type, TypeStats::subType)
                    .containsExactly(tuple(RIGHTS_ISSUE, DisclosureSubType.THIRD_PARTY),
                            tuple(RIGHTS_ISSUE, DisclosureSubType.SHAREHOLDER),
                            tuple(RIGHTS_ISSUE, DisclosureSubType.PUBLIC),
                            tuple(CB_ISSUE, DisclosureSubType.PRIVATE),
                            tuple(BUYBACK, DisclosureSubType.DIRECT),
                            tuple(BUYBACK, DisclosureSubType.TRUST),
                            tuple(STOCK_CANCEL, null),
                            tuple(BONUS_ISSUE, null),
                            tuple(SUPPLY_CONTRACT, null),
                            tuple(MAJOR_STAKE, null));
        }

        @Test
        @Tag("REQ-STAT-21")
        void 전체_시장_표본이_30건이면_넣는다() {
            // when & then
            assertThat(목록(모든_기간(CB_ISSUE, PUBLIC, StatMarket.ALL, 30)))
                    .extracting(TypeStats::type, TypeStats::subType)
                    .containsExactly(tuple(CB_ISSUE, DisclosureSubType.PUBLIC));
        }

        @Test
        @Tag("REQ-STAT-21")
        void 전체_시장_표본이_29건이면_빼고_유형_전체로_대신하지_않는다() {
            // given
            List<TypeStat> rows = 합친(모든_기간(CB_ISSUE, PUBLIC, StatMarket.ALL, 29),
                    모든_기간(CB_ISSUE, WHOLE_TYPE, StatMarket.ALL, 1000));

            // when & then
            assertThat(목록(rows)).isEmpty();
        }

        @Test
        @Tag("REQ-STAT-21")
        void 한_기간이라도_전체_시장_표본이_29건이면_뺀다() {
            // given
            List<TypeStat> rows = List.of(통계(BONUS_ISSUE, StatMarket.ALL, 0, 31),
                    통계(BONUS_ISSUE, StatMarket.ALL, 1, 30),
                    통계(BONUS_ISSUE, StatMarket.ALL, 5, 30),
                    통계(BONUS_ISSUE, StatMarket.ALL, 20, 29));

            // when & then
            assertThat(목록(rows)).isEmpty();
        }
    }

    @Nested
    @DisplayName("시장과 기간마다 통계를 고를 때")
    @Tag("REQ-STAT-24")
    class Markets {

        @Test
        void 시장은_전체_코스피_코스닥_기간은_당일부터다() {
            // when
            List<TypeStats> list = 목록(모든_기간(BONUS_ISSUE, WHOLE_TYPE, StatMarket.ALL, 100));

            // then
            assertThat(list.getFirst().markets()).extracting(MarketStats::market)
                    .containsExactly(StatMarket.ALL, StatMarket.KOSPI, StatMarket.KOSDAQ);
            assertThat(list.getFirst().markets()).allSatisfy(market -> assertThat(market.windows())
                    .extracting(WindowStat::win)
                    .containsExactlyElementsOf(WINDOWS));
        }

        @Test
        void 전체를_고른_통계는_대체로_표시하지_않는다() {
            // given
            List<TypeStat> rows = 모든_기간(BONUS_ISSUE, WHOLE_TYPE, StatMarket.ALL, 100);

            // when & then
            assertThat(기간들(목록(rows), StatMarket.ALL)).allSatisfy(window -> {
                assertThat(window.choice().allMarketBasis()).isFalse();
                assertThat(window.sampleN()).isEqualTo(100);
            });
        }

        @Test
        void 시장_표본이_30건이면_시장_통계다() {
            // given
            List<TypeStat> rows = 합친(모든_기간(BONUS_ISSUE, WHOLE_TYPE, StatMarket.ALL, 100),
                    모든_기간(BONUS_ISSUE, WHOLE_TYPE, StatMarket.KOSPI, 30));

            // when & then
            assertThat(기간들(목록(rows), StatMarket.KOSPI)).allSatisfy(window -> {
                assertThat(window.choice().allMarketBasis()).isFalse();
                assertThat(window.choice().stat().market()).isEqualTo(StatMarket.KOSPI);
                assertThat(window.sampleN()).isEqualTo(30);
            });
        }

        @Test
        void 시장_표본이_29건인_기간만_전체_시장_통계로_대신한다() {
            // given
            List<TypeStat> rows = 합친(모든_기간(BONUS_ISSUE, WHOLE_TYPE, StatMarket.ALL, 100),
                    List.of(통계(BONUS_ISSUE, StatMarket.KOSPI, 0, 31),
                            통계(BONUS_ISSUE, StatMarket.KOSPI, 1, 30),
                            통계(BONUS_ISSUE, StatMarket.KOSPI, 5, 29),
                            통계(BONUS_ISSUE, StatMarket.KOSPI, 20, 29)));

            // when & then
            assertThat(기간들(목록(rows), StatMarket.KOSPI))
                    .extracting(WindowStat::win, window -> window.choice().allMarketBasis(), WindowStat::sampleN)
                    .containsExactly(tuple(0, false, 31), tuple(1, false, 30), tuple(5, true, 100),
                            tuple(20, true, 100));
        }
    }
}
