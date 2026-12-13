package bayes.domain.stats;

import bayes.domain.disclosure.DisclosureTypeCode;

import java.time.LocalDate;

/** 이벤트 수익률을 계산할 공시. */
public record EventTarget(String rceptNo, String stockCode, DisclosureTypeCode type, LocalDate d0) {
}
