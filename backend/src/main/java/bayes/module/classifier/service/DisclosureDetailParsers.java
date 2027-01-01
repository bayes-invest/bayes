package bayes.module.classifier.service;

import bayes.common.error.BayesException;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static bayes.common.error.ErrorCode.INVALID_INPUT;

@Component
public class DisclosureDetailParsers {

    // 상세 파서가 아직 없는 유형. 파서를 만들면 여기서 지운다 (PLAN-87 D3, #88)
    private static final Set<DisclosureTypeCode> WITHOUT_DETAIL = EnumSet.of(DisclosureTypeCode.OTHER,
            DisclosureTypeCode.STOCK_CANCEL, DisclosureTypeCode.BONUS_ISSUE, DisclosureTypeCode.MAJOR_STAKE);

    private final Map<DisclosureTypeCode, DisclosureDetailParser> typeToParser = new EnumMap<>(
            DisclosureTypeCode.class);

    public DisclosureDetailParsers(List<DisclosureDetailParser> parsers) {
        for (DisclosureDetailParser parser : parsers) {
            if (typeToParser.put(parser.type(), parser) != null) {
                throw new BayesException(INVALID_INPUT, "duplicate detail parser of " + parser.type());
            }
        }
        if (!typeToParser.keySet().equals(EnumSet.complementOf(EnumSet.copyOf(WITHOUT_DETAIL)))) {
            throw new BayesException(INVALID_INPUT, "detail parsers of " + typeToParser.keySet());
        }
    }

    public boolean supports(DisclosureTypeCode type) {
        return typeToParser.containsKey(type);
    }

    // 원문 모양은 바깥에서 정해진다. 예상 못한 모양이 이벤트 체인을 끊지 않게 여기서 흡수한다 (REQ-CLS-32)
    public ParseResult parse(DisclosureTypeCode type, String document) {
        try {
            return typeToParser.get(type).parse(document);
        } catch (RuntimeException e) {
            return ParseResult.uncertain(null, null, "파서 오류 " + e.getClass().getSimpleName());
        }
    }
}
