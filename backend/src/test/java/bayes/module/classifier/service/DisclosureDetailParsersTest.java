package bayes.module.classifier.service;

import bayes.common.error.BayesException;
import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.stream.Stream;

import static bayes.common.error.ErrorCode.INVALID_INPUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class DisclosureDetailParsersTest {

    private static final List<DisclosureDetailParser> ALL = List.of(new RightsIssueParser(), new CbIssueParser(),
            new BuybackParser(), new SupplyContractParser(), new StockCancelParser(), new BonusIssueParser(),
            new MajorStakeParser());

    @Nested
    @DisplayName("파서를 모을 때")
    @Tag("REQ-BASE-08")
    class Collect {

        @ParameterizedTest
        @EnumSource(value = DisclosureTypeCode.class, names = "OTHER", mode = EnumSource.Mode.EXCLUDE)
        @Tag("REQ-CLS-02")
        void 일곱_유형은_상세를_읽는다(DisclosureTypeCode type) {
            // when & then
            assertThat(new DisclosureDetailParsers(ALL).supports(type)).isTrue();
        }

        @Test
        void OTHER는_상세를_읽지_않는다() {
            // when & then
            assertThat(new DisclosureDetailParsers(ALL).supports(DisclosureTypeCode.OTHER)).isFalse();
        }

        @ParameterizedTest
        @EnumSource(value = DisclosureTypeCode.class, names = "OTHER", mode = EnumSource.Mode.EXCLUDE)
        void 한_유형이라도_파서가_빠지면_실패한다(DisclosureTypeCode missing) {
            // given
            List<DisclosureDetailParser> parsers = ALL.stream().filter(parser -> parser.type() != missing).toList();

            // when & then
            assertThatThrownBy(() -> new DisclosureDetailParsers(parsers)).isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(INVALID_INPUT);
        }

        @Test
        void 같은_유형의_파서가_둘이면_실패한다() {
            // given
            List<DisclosureDetailParser> duplicated = Stream.concat(ALL.stream(), Stream.of(new BuybackParser()))
                    .toList();

            // when & then
            assertThatThrownBy(() -> new DisclosureDetailParsers(duplicated)).isInstanceOf(BayesException.class)
                    .extracting(e -> ((BayesException) e).getErrorCode())
                    .isEqualTo(INVALID_INPUT);
        }
    }

    @Test
    @Tag("REQ-CLS-32")
    void 파서가_예외를_던져도_UNCERTAIN으로_흡수한다() {
        // given
        DisclosureDetailParser broken = new DisclosureDetailParser() {

            @Override
            public DisclosureTypeCode type() {
                return DisclosureTypeCode.BUYBACK;
            }

            @Override
            public ParseResult parse(String document) {
                throw new IllegalStateException("깨진 원문");
            }
        };
        DisclosureDetailParsers parsers = new DisclosureDetailParsers(ALL.stream()
                .map(parser -> parser.type() == DisclosureTypeCode.BUYBACK ? broken : parser)
                .toList());

        // when
        ParseResult result = parsers.parse(DisclosureTypeCode.BUYBACK, "원문");

        // then
        assertSoftly(s -> {
            s.assertThat(result.detail().confidence()).isEqualTo(Confidence.UNCERTAIN);
            s.assertThat(result.reason()).contains("IllegalStateException").doesNotContain("깨진 원문");
        });
    }
}
