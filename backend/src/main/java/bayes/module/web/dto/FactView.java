package bayes.module.web.dto;

import java.math.BigDecimal;

/** 핵심 숫자 한 칸. 글자로만 된 값(자금 목적)은 value가 null이다. key는 가장 중요한 값 하나다. */
public record FactView(String label, BigDecimal value, String text, boolean key) {
}
