package bayes.module.web;

import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTypeCode;

/** 상세 화면의 유형 이름 (PLAN-97 D6). 세부 유형이 확실하지 않으면 유형 이름만 쓴다. */
public final class DetailTypeName {

    private DetailTypeName() {
    }

    public static String of(DisclosureTypeCode type, DisclosureSubType subType, Confidence confidence) {
        DisclosureSubType certain = confidence == Confidence.CERTAIN ? subType : null;
        return switch (type) {
            case RIGHTS_ISSUE -> prefixOf(certain) + "유상증자";
            case CB_ISSUE -> cbPrefixOf(certain) + "전환사채";
            case BUYBACK -> buybackName(certain);
            case STOCK_CANCEL -> "주식 소각";
            case BONUS_ISSUE -> "무상증자";
            case SUPPLY_CONTRACT -> "공급계약";
            case MAJOR_STAKE -> "대량보유";
            case OTHER -> throw new IllegalArgumentException("상세 화면이 없는 유형: " + type);
        };
    }

    private static String prefixOf(DisclosureSubType subType) {
        return switch (subType) {
            case THIRD_PARTY -> "제3자배정 ";
            case SHAREHOLDER -> "주주배정 ";
            case PUBLIC -> "일반공모 ";
            case null, default -> "";
        };
    }

    private static String cbPrefixOf(DisclosureSubType subType) {
        return switch (subType) {
            case PRIVATE -> "사모 ";
            case PUBLIC -> "공모 ";
            case null, default -> "";
        };
    }

    private static String buybackName(DisclosureSubType subType) {
        return switch (subType) {
            case DIRECT -> "자기주식 직접 취득";
            case TRUST -> "자기주식 신탁 취득";
            case null, default -> "자기주식 취득";
        };
    }
}
