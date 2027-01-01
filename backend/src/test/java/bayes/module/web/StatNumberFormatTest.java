package bayes.module.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-WEB-34")
class StatNumberFormatTest {

    @Nested
    @DisplayName("금액을 억 원으로 쓸 때")
    class Amount {

        @ParameterizedTest
        @CsvSource({
                "30000000000, 300억 원",
                "1250000000, 12.5억 원",
                "123456000000, '1,234.6억 원'"})
        void 소수_첫째_자리까지_쓰고_0이면_뺀다(BigDecimal won, String expected) {
            // when & then
            assertThat(StatNumberFormat.amount(won)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({
                "50000000, '5,000만 원'",
                "54000000, '5,400만 원'",
                "2547191, 255만 원",
                "2544999, 254만 원",
                "2545000, 255만 원",
                "99994999, '9,999만 원'",
                "99995000, 1억 원",
                "100000000, 1억 원"})
        void 일억_원_미만은_만_원_단위로_쓴다(BigDecimal won, String expected) {
            // when & then
            assertThat(StatNumberFormat.amount(won)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"1204999999, 12억 원", "1205000000, 12.1억 원"})
        void 소수_둘째_자리에서_반올림한다(BigDecimal won, String expected) {
            // when & then
            assertThat(StatNumberFormat.amount(won)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({
                "999994999999, '9,999.9억 원'",
                "999995000000, 1조 원",
                "1000000000000, 1조 원"})
        void 반올림해_1조_원이_되면_조로_쓴다(BigDecimal won, String expected) {
            // when & then
            assertThat(StatNumberFormat.amount(won)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({
                "3601200000000, '3조 6,012억 원'",
                "1000049999999, 1조 원",
                "1000050000000, 1조 1억 원",
                "1999950000000, 2조 원"})
        void 일조_원_이상은_억_원_단위로_반올림한다(BigDecimal won, String expected) {
            // when & then
            assertThat(StatNumberFormat.amount(won)).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("주가 변화와 시장 대비를 쓸 때")
    class Signed {

        @ParameterizedTest
        @CsvSource({"0.015, +1.5%", "-0.008, −0.8%", "0.1234, +12.3%"})
        void 부호와_소수_첫째_자리를_쓴다(double ratio, String expected) {
            // when & then
            assertThat(StatNumberFormat.signedPercent(ratio)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"0.00049, 0.0%", "0.0005, +0.1%", "-0.00049, 0.0%", "-0.0005, −0.1%"})
        void 반올림해_0이_되면_부호를_쓰지_않는다(double ratio, String expected) {
            // when & then
            assertThat(StatNumberFormat.signedPercent(ratio)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"0, 0.0%", "-0.0, 0.0%"})
        void 변화가_0이면_부호를_쓰지_않는다(double ratio, String expected) {
            // when & then
            assertThat(StatNumberFormat.signedPercent(ratio)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"0.018, +1.8%p", "-0.006, −0.6%p", "-0.00049, 0.0%p"})
        void 시장_대비는_퍼센트포인트로_쓴다(double ratio, String expected) {
            // when & then
            assertThat(StatNumberFormat.signedPoint(ratio)).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("비율과 나머지 숫자를 쓸 때")
    class Others {

        @ParameterizedTest
        @CsvSource({"12.4321, 12.4%", "12.45, 12.5%", "5, 5.0%", "0.049, 0.0%", "0.05, 0.1%"})
        void 비율은_부호_없이_소수_첫째_자리까지_쓴다(BigDecimal percent, String expected) {
            // when & then
            assertThat(StatNumberFormat.percent(percent)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"0.45, 45%", "0.4549, 45%", "0.455, 46%", "0, 0%", "1, 100%"})
        void 양인_비율은_정수로_쓴다(double ratio, String expected) {
            // when & then
            assertThat(StatNumberFormat.share(ratio)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"0, 0건", "999, 999건", "1000, '1,000건'"})
        void 건수는_천_단위_쉼표를_쓴다(int count, String expected) {
            // when & then
            assertThat(StatNumberFormat.count(count)).isEqualTo(expected);
        }

        @Test
        void 전환가액은_원_단위로_쓴다() {
            // when & then
            assertThat(StatNumberFormat.price(new BigDecimal("4120"))).isEqualTo("4,120원");
        }

        @Test
        void 기간은_시작한_해와_끝난_해를_쓴다() {
            // when & then
            assertThat(StatNumberFormat.period(LocalDate.of(2021, 1, 4), LocalDate.of(2025, 10, 31)))
                    .isEqualTo("2021년~2025년");
        }
    }
}
