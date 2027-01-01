package bayes.module.web.service;

import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.market.Market;
import bayes.domain.stats.StatChoice;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import bayes.domain.stats.TypeStatLookup;
import bayes.domain.stats.TypeStatRule;
import bayes.domain.stats.port.TypeStatQuery;
import bayes.module.web.dto.DetailStats;
import bayes.module.web.dto.NoStatReason;
import bayes.module.web.dto.WindowStat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.stream.Stream;

import static bayes.domain.disclosure.Confidence.CERTAIN;
import static bayes.domain.disclosure.Confidence.UNCERTAIN;
import static bayes.domain.disclosure.DisclosureTypeCode.CB_ISSUE;
import static bayes.domain.disclosure.DisclosureTypeCode.MAJOR_STAKE;
import static bayes.domain.disclosure.DisclosureTypeCode.RIGHTS_ISSUE;
import static bayes.domain.fixture.TypeStatFixture.통계;
import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-39")
class DetailStatChooserTest {

    private static final String THIRD_PARTY = DisclosureSubType.THIRD_PARTY.name();
    private static final String WHOLE_TYPE = TypeStatRule.ALL_SUB_TYPES;
    private static final List<Integer> WINDOWS = List.of(0, 1, 5, 20);

    private static DetailStatChooser 저장된(List<TypeStat> rows) {
        TypeStatQuery query = (type, subType, market) -> rows.stream()
                .filter(row -> row.typeCode() == type && row.subType().equals(subType) && row.market() == market)
                .toList();
        return new DetailStatChooser(new TypeStatLookup(query), query);
    }

    private static List<TypeStat> 모든_기간(DisclosureTypeCode type, String subType, StatMarket market, int sampleN) {
        return WINDOWS.stream().map(win -> 통계(type, subType, market, win, sampleN)).toList();
    }

    @SafeVarargs
    private static List<TypeStat> 합친(List<TypeStat>... rows) {
        return Stream.of(rows).flatMap(List::stream).toList();
    }

    private static DetailStats 제3자배정_코스닥(List<TypeStat> rows) {
        return 저장된(rows).choose(RIGHTS_ISSUE, DisclosureSubType.THIRD_PARTY, CERTAIN, Market.KOSDAQ);
    }

    @Nested
    @DisplayName("세부 유형 통계를 고를 때")
    class SubTypeStat {

        @Test
        void 기간_4개를_당일부터_차례로_돌려준다() {
            // given
            List<TypeStat> kosdaq = 모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.KOSDAQ, 100);

            // when
            DetailStats stats = 제3자배정_코스닥(kosdaq);

            // then
            assertThat(stats.reason()).isNull();
            assertThat(stats.windows()).containsExactlyElementsOf(
                    kosdaq.stream().map(row -> new WindowStat(row.win(), new StatChoice(row, false), 100)).toList());
        }

        @Test
        void 세부_유형_표본이_30건이면_보인다() {
            // given
            List<TypeStat> all = 모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 30);

            // when
            DetailStats stats = 제3자배정_코스닥(all);

            // then
            assertThat(stats.reason()).isNull();
            assertThat(stats.windows()).allSatisfy(window -> assertThat(window.choice()).isNotNull());
        }

        @Test
        void 세부_유형_표본이_29건이면_유형_전체로_대신하지_않는다() {
            // given
            List<TypeStat> rows = 합친(모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 29),
                    모든_기간(RIGHTS_ISSUE, WHOLE_TYPE, StatMarket.KOSDAQ, 900),
                    모든_기간(RIGHTS_ISSUE, WHOLE_TYPE, StatMarket.ALL, 1000));

            // when
            DetailStats stats = 제3자배정_코스닥(rows);

            // then
            assertThat(stats.reason()).isEqualTo(NoStatReason.SMALL_SAMPLE);
            assertThat(stats.windows()).containsExactlyElementsOf(
                    WINDOWS.stream().map(win -> new WindowStat(win, null, 29)).toList());
        }

        @Test
        void 통계_행이_없으면_표본은_0건이다() {
            // when
            DetailStats stats = 제3자배정_코스닥(List.of());

            // then
            assertThat(stats.reason()).isEqualTo(NoStatReason.SMALL_SAMPLE);
            assertThat(stats.windows()).extracting(WindowStat::sampleN).containsOnly(0);
        }
    }

    @Nested
    @DisplayName("시장 표본이 모자랄 때")
    @Tag("REQ-STAT-24")
    class MarketFallback {

        @Test
        void 시장_표본이_30건이면_시장_통계다() {
            // given
            List<TypeStat> rows = 합친(모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.KOSDAQ, 30),
                    모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 80));

            // when & then
            assertThat(제3자배정_코스닥(rows).windows()).allSatisfy(window -> {
                assertThat(window.choice().allMarketBasis()).isFalse();
                assertThat(window.sampleN()).isEqualTo(30);
            });
        }

        @Test
        void 시장_표본이_29건이면_같은_세부_유형의_전체_시장_통계다() {
            // given
            List<TypeStat> rows = 합친(모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.KOSDAQ, 29),
                    모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 80),
                    모든_기간(RIGHTS_ISSUE, WHOLE_TYPE, StatMarket.KOSDAQ, 900));

            // when & then
            assertThat(제3자배정_코스닥(rows).windows()).allSatisfy(window -> {
                assertThat(window.choice().allMarketBasis()).isTrue();
                assertThat(window.choice().stat().subType()).isEqualTo(THIRD_PARTY);
                assertThat(window.sampleN()).isEqualTo(80);
            });
        }

        @Test
        void 기간마다_따로_판정한다() {
            // given
            List<TypeStat> rows = List.of(
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.KOSDAQ, 0, 30),
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.KOSDAQ, 1, 29),
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.KOSDAQ, 5, 29),
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.KOSDAQ, 20, 20),
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 0, 40),
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 1, 31),
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 5, 30),
                    통계(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 20, 29));

            // when
            DetailStats stats = 제3자배정_코스닥(rows);

            // then
            assertThat(stats.reason()).isNull();
            assertThat(stats.windows()).containsExactly(
                    new WindowStat(0, new StatChoice(rows.get(0), false), 30),
                    new WindowStat(1, new StatChoice(rows.get(5), true), 31),
                    new WindowStat(5, new StatChoice(rows.get(6), true), 30),
                    new WindowStat(20, null, 29));
        }
    }

    @Nested
    @DisplayName("세부 유형을 정하지 못했을 때")
    class NoSubType {

        private final DetailStatChooser chooser = 저장된(
                합친(모든_기간(RIGHTS_ISSUE, WHOLE_TYPE, StatMarket.ALL, 1000),
                        모든_기간(RIGHTS_ISSUE, THIRD_PARTY, StatMarket.ALL, 500),
                        모든_기간(CB_ISSUE, WHOLE_TYPE, StatMarket.ALL, 1000)));

        @Test
        void 배정_방식을_하나로_정할_수_없으면_MIXED다() {
            // when & then
            assertThat(chooser.choose(RIGHTS_ISSUE, DisclosureSubType.MIXED, UNCERTAIN, Market.KOSDAQ))
                    .isEqualTo(new DetailStats(NoStatReason.MIXED, List.of()));
        }

        @Test
        void 세부_유형을_읽지_못했으면_UNREAD다() {
            // when & then
            assertThat(chooser.choose(CB_ISSUE, null, UNCERTAIN, Market.KOSDAQ))
                    .isEqualTo(new DetailStats(NoStatReason.UNREAD, List.of()));
        }

        @Test
        void 세부_유형이_있어도_확실하지_않으면_UNREAD다() {
            // when & then
            assertThat(chooser.choose(RIGHTS_ISSUE, DisclosureSubType.THIRD_PARTY, UNCERTAIN, Market.KOSDAQ))
                    .isEqualTo(new DetailStats(NoStatReason.UNREAD, List.of()));
        }

        @Test
        void 아직_상세를_읽지_않은_공시도_UNREAD다() {
            // when & then
            assertThat(chooser.choose(RIGHTS_ISSUE, null, null, Market.KOSDAQ))
                    .isEqualTo(new DetailStats(NoStatReason.UNREAD, List.of()));
        }
    }

    @Nested
    @DisplayName("세부 유형 통계가 없는 유형일 때")
    class WholeType {

        @ParameterizedTest
        @EnumSource(names = {"MAJOR_STAKE", "STOCK_CANCEL", "BONUS_ISSUE", "SUPPLY_CONTRACT"})
        void 유형_전체_통계를_보인다(DisclosureTypeCode type) {
            // when & then
            유형_전체를_고른다(type, null, CERTAIN);
        }

        @ParameterizedTest
        @EnumSource(names = {"MAJOR_STAKE", "STOCK_CANCEL", "BONUS_ISSUE", "SUPPLY_CONTRACT"})
        void 원문을_읽지_못했어도_보인다(DisclosureTypeCode type) {
            // when & then
            유형_전체를_고른다(type, null, UNCERTAIN);
        }

        @Test
        void 대량보유는_세부_유형이_있어도_유형_전체_통계다() {
            // when & then
            유형_전체를_고른다(MAJOR_STAKE, DisclosureSubType.INCREASE, CERTAIN);
        }

        private void 유형_전체를_고른다(DisclosureTypeCode type, DisclosureSubType subType, Confidence confidence) {
            DetailStats stats = 저장된(모든_기간(type, WHOLE_TYPE, StatMarket.KOSPI, 50))
                    .choose(type, subType, confidence, Market.KOSPI);

            assertThat(stats.reason()).isNull();
            assertThat(stats.windows()).hasSize(WINDOWS.size())
                    .allSatisfy(
                            window -> assertThat(window.choice().stat().subType()).isEqualTo(WHOLE_TYPE));
        }
    }
}
