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
import bayes.module.web.StatNumberFormat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 유형별 핵심 숫자 (REQ-CLS-19~25). 읽지 못한 값은 뺀다. 금액, 가격, 주식 수의 0은 값이 없다는 뜻이라 함께 뺀다. */
final class FactViews {

    private static final String PURPOSE_SEPARATOR = ", ";

    private FactViews() {
    }

    static List<FactView> of(DisclosureFacts facts) {
        Stream<FactView> views = switch (facts) {
            case null -> Stream.empty();
            case RightsIssueFacts f -> Stream.of(key("조달 금액", positive(f.totalAmount()), StatNumberFormat::amount),
                    marketCap(f.marketCapRatio()), purposes(f));
            case CbIssueFacts f -> Stream.of(key("발행 금액", positive(f.faceAmount()), StatNumberFormat::amount),
                    positive(f.faceAmount()) == null ? null : marketCap(f.marketCapRatio()),
                    fact("전환가액", positive(f.conversionPrice()), StatNumberFormat::price));
            case BuybackFacts f -> Stream.of(key("취득 예정 금액", positive(f.plannedAmount()), StatNumberFormat::amount),
                    marketCap(f.marketCapRatio()));
            case StockCancelFacts f -> Stream.of(key("소각 금액", positive(f.amount()), StatNumberFormat::amount),
                    fact("소각 주식 수(보통주)", positive(f.commonShares()), StatNumberFormat::shares),
                    fact("소각 주식 수(종류주)", positive(f.otherShares()), StatNumberFormat::shares));
            case BonusIssueFacts f -> Stream.of(
                    key("1주당 배정 주식 수(보통주)", positive(f.commonPerShare()), StatNumberFormat::shares),
                    fact("1주당 배정 주식 수(종류주)", positive(f.otherPerShare()), StatNumberFormat::shares));
            case SupplyContractFacts f ->
                Stream.of(key("계약 금액", positive(f.contractAmount()), StatNumberFormat::amount),
                        fact("최근 매출액 대비",
                                positive(f.contractAmount()) == null ? positive(f.salesPercent()) : f.salesPercent(),
                                StatNumberFormat::percent));
            case MajorStakeFacts f -> Stream.of(key("보유 비율", f.holdingPercent(), StatNumberFormat::percent),
                    fact("증감 비율", f.changePoint(), StatNumberFormat::changePoint));
        };
        return views.filter(Objects::nonNull).toList();
    }

    private static BigDecimal positive(BigDecimal value) {
        return value != null && value.signum() > 0 ? value : null;
    }

    private static FactView key(String label, BigDecimal value, Function<BigDecimal, String> format) {
        return value == null ? null : new FactView(label, value, format.apply(value), true);
    }

    private static FactView fact(String label, BigDecimal value, Function<BigDecimal, String> format) {
        return value == null ? null : new FactView(label, value, format.apply(value), false);
    }

    private static FactView marketCap(MarketCapRatio ratio) {
        return fact("시가총액 대비", ratio == null ? null : ratio.percent(), StatNumberFormat::percent);
    }

    private static FactView purposes(RightsIssueFacts facts) {
        String text = Stream
                .of(purpose("시설 자금", facts.facility()), purpose("영업양수 자금", facts.businessAcquisition()),
                        purpose("운영 자금", facts.operation()), purpose("채무상환 자금", facts.debtRepayment()),
                        purpose("타법인 증권 취득 자금", facts.securitiesAcquisition()), purpose("기타 자금", facts.other()))
                .filter(Objects::nonNull)
                .collect(Collectors.joining(PURPOSE_SEPARATOR));
        return text.isEmpty() ? null : new FactView("자금 목적", null, text, false);
    }

    private static String purpose(String name, BigDecimal amount) {
        return amount != null && amount.signum() > 0 ? name : null;
    }
}
