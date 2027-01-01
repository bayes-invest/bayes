package bayes.module.web.dto;

import bayes.domain.disclosure.BonusIssueFacts;
import bayes.domain.disclosure.BuybackFacts;
import bayes.domain.disclosure.CbIssueFacts;
import bayes.domain.disclosure.DisclosureFacts;
import bayes.domain.disclosure.MajorStakeFacts;
import bayes.domain.disclosure.MarketCapRatio;
import bayes.domain.disclosure.RightsIssueFacts;
import bayes.domain.disclosure.StockCancelFacts;
import bayes.domain.disclosure.SupplyContractFacts;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-04")
@Tag("REQ-WEB-34")
class FactViewsTest {

    private static final MarketCapRatio RATIO = new MarketCapRatio(수("12.4321"), LocalDate.of(2026, 1, 2));

    private static BigDecimal 수(String value) {
        return new BigDecimal(value);
    }

    private static Stream<Arguments> 유형별_핵심_숫자() {
        return Stream.of(
                Arguments.of(
                        new RightsIssueFacts(수("30000000000"), 수("20000000000"), null, 수("10000000000"),
                                BigDecimal.ZERO, null, null, RATIO),
                        List.of("조달 금액 300억 원", "시가총액 대비 12.4%", "자금 목적 시설 자금, 운영 자금")),
                Arguments.of(new CbIssueFacts(수("8000000000"), 수("4120"), RATIO),
                        List.of("발행 금액 80억 원", "시가총액 대비 12.4%", "전환가액 4,120원")),
                Arguments.of(new BuybackFacts(수("5000000000"), RATIO),
                        List.of("취득 예정 금액 50억 원", "시가총액 대비 12.4%")),
                Arguments.of(new StockCancelFacts(수("1000000000"), 수("1234567"), 수("100")),
                        List.of("소각 금액 10억 원", "소각 주식 수(보통주) 1,234,567주", "소각 주식 수(종류주) 100주")),
                Arguments.of(new BonusIssueFacts(수("0.50"), 수("1")),
                        List.of("1주당 배정 주식 수(보통주) 0.5주", "1주당 배정 주식 수(종류주) 1주")),
                Arguments.of(new SupplyContractFacts(수("45600000000"), 수("23.71")),
                        List.of("계약 금액 456억 원", "최근 매출액 대비 23.7%")),
                Arguments.of(MajorStakeFacts.of(수("7.12"), 수("8.37")),
                        List.of("보유 비율 7.1%", "증감 비율 −1.3%p")));
    }

    @ParameterizedTest
    @MethodSource("유형별_핵심_숫자")
    void 유형마다_정한_핵심_숫자를_차례로_보인다(DisclosureFacts facts, List<String> expected) {
        // when
        List<FactView> views = FactViews.of(facts);

        // then
        assertThat(views).extracting(view -> view.label() + " " + view.text()).isEqualTo(expected);
        assertThat(views).extracting(FactView::key).startsWith(true).containsOnlyOnce(true);
    }

    @Test
    void 읽지_못한_값은_뺀다() {
        // when & then
        assertThat(FactViews.of(new CbIssueFacts(null, 수("4120"), null)))
                .containsExactly(new FactView("전환가액", 수("4120"), "4,120원", false));
        assertThat(FactViews.of(MajorStakeFacts.of(수("5.1"), null))).extracting(FactView::label)
                .containsExactly("보유 비율");
    }

    @Test
    void 금액과_가격과_주식_수가_0이면_뺀다() {
        // when & then
        assertThat(FactViews.of(new CbIssueFacts(BigDecimal.ZERO, 수("0.00"), RATIO))).isEmpty();
        assertThat(FactViews.of(new StockCancelFacts(수("0"), 수("100"), 수("0")))).extracting(FactView::label)
                .containsExactly("소각 주식 수(보통주)");
    }

    @Test
    void 금액이_0이면_그_금액으로_계산한_비율도_뺀다() {
        // when & then
        assertThat(FactViews.of(new CbIssueFacts(수("0"), 수("4120"), RATIO))).extracting(FactView::label)
                .containsExactly("전환가액");
        assertThat(FactViews.of(new SupplyContractFacts(수("0"), 수("0")))).isEmpty();
    }

    @Test
    void 비율의_0은_그대로_보인다() {
        // when & then
        assertThat(FactViews.of(MajorStakeFacts.of(수("5.1"), 수("5.1")))).extracting(FactView::text)
                .containsExactly("5.1%", "0.0%p");
        assertThat(FactViews.of(new SupplyContractFacts(수("100000000"), 수("0")))).extracting(FactView::text)
                .containsExactly("1억 원", "0.0%");
    }

    @Test
    void 상세를_읽지_못했으면_비운다() {
        // when & then
        assertThat(FactViews.of(null)).isEmpty();
    }
}
