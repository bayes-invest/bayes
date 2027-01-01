package bayes.module.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.util.Locale;

/** 사용자에게 보이는 숫자의 반올림과 표시 형식. 기준은 OQ-15 (PLAN-97 D2, D8). */
public final class StatNumberFormat {

    private static final BigDecimal MAN = BigDecimal.valueOf(10_000);
    private static final BigDecimal EOK = BigDecimal.valueOf(100_000_000);
    private static final BigDecimal EOK_PER_JO = BigDecimal.valueOf(10_000);
    private static final String INTEGER = "#,##0";
    private static final String UP_TO_ONE_DECIMAL = "#,##0.#";
    private static final String ONE_DECIMAL = "#,##0.0";
    private static final String AS_IS = "#,##0.##########";
    private static final String PLUS = "+";
    private static final String MINUS = "−";

    private StatNumberFormat() {
    }

    public static String amount(BigDecimal won) {
        BigDecimal man = won.divide(MAN, 0, RoundingMode.HALF_UP);
        if (man.multiply(MAN).compareTo(EOK) < 0) {
            return format(INTEGER, man) + "만 원";
        }

        BigDecimal eok = won.divide(EOK, 1, RoundingMode.HALF_UP);
        if (eok.compareTo(EOK_PER_JO) < 0) {
            return format(UP_TO_ONE_DECIMAL, eok) + "억 원";
        }

        BigDecimal[] joAndEok = won.divide(EOK, 0, RoundingMode.HALF_UP).divideAndRemainder(EOK_PER_JO);
        String jo = format(INTEGER, joAndEok[0]) + "조";
        return joAndEok[1].signum() == 0 ? jo + " 원" : jo + " " + format(INTEGER, joAndEok[1]) + "억 원";
    }

    // DecimalFormat은 스레드 안전하지 않아 부를 때마다 만든다
    private static String format(String pattern, BigDecimal value) {
        DecimalFormat format = new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.KOREA));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    public static String price(BigDecimal won) {
        return format(INTEGER, won) + "원";
    }

    public static String shares(BigDecimal shares) {
        return format(AS_IS, shares) + "주";
    }

    public static String percent(BigDecimal percent) {
        return format(ONE_DECIMAL, percent) + "%";
    }

    public static String signedPercent(double ratio) {
        return signed(percentOf(ratio)) + "%";
    }

    public static String signedPoint(double ratio) {
        return changePoint(percentOf(ratio));
    }

    private static BigDecimal percentOf(double ratio) {
        return BigDecimal.valueOf(ratio).movePointRight(2);
    }

    public static String changePoint(BigDecimal point) {
        return signed(point) + "%p";
    }

    private static String signed(BigDecimal value) {
        BigDecimal rounded = value.setScale(1, RoundingMode.HALF_UP);
        String sign = switch (rounded.signum()) {
            case 1 -> PLUS;
            case -1 -> MINUS;
            default -> "";
        };
        return sign + format(ONE_DECIMAL, rounded.abs());
    }

    public static String share(double ratio) {
        return format(INTEGER, percentOf(ratio)) + "%";
    }

    public static String count(int count) {
        return format(INTEGER, BigDecimal.valueOf(count)) + "건";
    }

    public static String period(LocalDate from, LocalDate to) {
        String start = from.getYear() + "년";
        return from.getYear() == to.getYear() ? start : start + "~" + to.getYear() + "년";
    }
}
