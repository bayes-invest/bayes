package bayes.domain.disclosure;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class MarketCapRatioTest {

    private static final LocalDate RCEPT_DT = LocalDate.of(2027, 1, 15);
    private static final BigDecimal AMOUNT = new BigDecimal("5000000000");
    private static final BigDecimal CLOSE = new BigDecimal("10000");
    private static final Long SHARES = 10_000_000L;

    @Nested
    @DisplayName("접수일 전 종가와 주식수가 있으면")
    @Tag("REQ-CLS-26")
    class Available {

        @Test
        void 금액을_시가총액으로_나눈_퍼센트와_종가_기준일을_준다() {
            // given
            MarketCapBasis basis = new MarketCapBasis(RCEPT_DT.minusDays(2), CLOSE, SHARES);

            // when
            MarketCapRatio ratio = MarketCapRatio.of(AMOUNT, basis, RCEPT_DT).orElseThrow();

            // then
            assertSoftly(s -> {
                s.assertThat(ratio.percent()).isEqualByComparingTo("5");
                s.assertThat(ratio.priceDate()).isEqualTo(RCEPT_DT.minusDays(2));
            });
        }

        @Test
        void 접수일보다_10일_전_종가까지_쓴다() {
            // given
            MarketCapBasis basis = new MarketCapBasis(RCEPT_DT.minusDays(10), CLOSE, SHARES);

            // when & then
            assertThat(MarketCapRatio.of(AMOUNT, basis, RCEPT_DT)).isPresent();
        }
    }

    @Nested
    @DisplayName("쓸 값이 없으면 비율을 비운다")
    @Tag("REQ-CLS-27")
    class Missing {

        @Test
        void 종가가_접수일보다_11일_전이면_비운다() {
            // given
            MarketCapBasis basis = new MarketCapBasis(RCEPT_DT.minusDays(11), CLOSE, SHARES);

            // when & then
            assertThat(MarketCapRatio.of(AMOUNT, basis, RCEPT_DT)).isEmpty();
        }

        @Test
        void 접수일_당일_종가는_쓰지_않는다() {
            // given
            MarketCapBasis basis = new MarketCapBasis(RCEPT_DT, CLOSE, SHARES);

            // when & then
            assertThat(MarketCapRatio.of(AMOUNT, basis, RCEPT_DT)).isEmpty();
        }

        @Test
        void 종가_기록이나_금액이_없으면_비운다() {
            // given
            MarketCapBasis basis = new MarketCapBasis(RCEPT_DT.minusDays(1), CLOSE, SHARES);

            // when & then
            assertSoftly(s -> {
                s.assertThat(MarketCapRatio.of(AMOUNT, null, RCEPT_DT)).isEmpty();
                s.assertThat(MarketCapRatio.of(null, basis, RCEPT_DT)).isEmpty();
            });
        }

        @Test
        void 주식수나_종가가_없거나_0이면_비운다() {
            // given
            LocalDate priceDate = RCEPT_DT.minusDays(1);

            // when & then
            assertSoftly(s -> {
                s.assertThat(MarketCapRatio.of(AMOUNT, new MarketCapBasis(priceDate, CLOSE, null), RCEPT_DT))
                        .isEmpty();
                s.assertThat(MarketCapRatio.of(AMOUNT, new MarketCapBasis(priceDate, CLOSE, 0L), RCEPT_DT))
                        .isEmpty();
                s.assertThat(MarketCapRatio.of(AMOUNT, new MarketCapBasis(priceDate, null, SHARES), RCEPT_DT))
                        .isEmpty();
                s.assertThat(
                        MarketCapRatio.of(AMOUNT, new MarketCapBasis(priceDate, BigDecimal.ZERO, SHARES), RCEPT_DT))
                        .isEmpty();
            });
        }
    }
}
