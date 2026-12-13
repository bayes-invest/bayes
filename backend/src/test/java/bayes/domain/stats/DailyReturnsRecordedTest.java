package bayes.domain.stats;

import bayes.domain.fixture.TradingDaysFixture;
import bayes.domain.market.Market;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** KRX 합성 응답(src/test/resources/krx/README.md)의 권리락일 행. 직전 종가는 README에 적은 값이다. */
@Tag("REQ-STAT-35")
@Tag("REQ-STAT-37")
class DailyReturnsRecordedTest {

    private static String field(String json, String name) {
        Matcher matcher = Pattern.compile("\"" + name + "\": \"([^\"]*)\"").matcher(json);
        assertThat(matcher.find()).as(name).isTrue();
        return matcher.group(1);
    }

    private static String read(String recording) throws IOException {
        try (InputStream in = DailyReturnsRecordedTest.class.getResourceAsStream("/krx/" + recording)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "stk_bydd_trd/20210208-bonus-rights-issue.json, 2021-02-05, 2021-02-08, 152000",
            "stk_bydd_trd/20210125-rights-issue.json, 2021-01-22, 2021-01-25, 41250"})
    void 권리락일_수익률은_기준가로_계산해_마이너스_30퍼센트_이하로_떨어지지_않는다(
            String recording,
            LocalDate previousDay,
            LocalDate exRightsDay,
            long previousClose) throws IOException {
        // given
        String json = read(recording);
        BigDecimal close = new BigDecimal(field(json, "TDD_CLSPRC"));
        BigDecimal change = new BigDecimal(field(json, "CMPPREVDD_PRC"));
        double flucRate = Double.parseDouble(field(json, "FLUC_RT")) / 100;
        List<PriceBar> bars = List.of(
                new PriceBar(previousDay, Market.KOSPI, BigDecimal.valueOf(previousClose), BigDecimal.ZERO, 1000),
                new PriceBar(exRightsDay, Market.KOSPI, close, change, Long.parseLong(field(json, "ACC_TRDVOL"))));
        TradingDays days = TradingDays.of(TradingDaysFixture.평일(previousDay, exRightsDay));

        // when
        double value = DailyReturns.of(bars, days).get(exRightsDay);

        // then
        assertThat(value).isGreaterThan(-0.3).isCloseTo(flucRate, within(0.0001));
        assertThat(close.doubleValue() / previousClose - 1).as("원주가 종가끼리 나누면 하락으로 보인다").isNegative();
    }
}
