package bayes.module.web.dto;

import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;

import java.util.List;

/** 세부 유형으로 나누지 않는 유형은 subType이 null이다. */
public record TypeStats(DisclosureTypeCode type, DisclosureSubType subType, List<MarketStats> markets) {
}
