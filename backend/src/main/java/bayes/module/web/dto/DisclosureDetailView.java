package bayes.module.web.dto;

import bayes.common.disclaimer.Disclaimer;
import bayes.domain.disclosure.Disclosure;
import bayes.module.web.DetailTypeName;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** stats는 통계를 읽지 못했을 때만 null이다. */
public record DisclosureDetailView(
        String rceptNo,
        String corpName,
        String marketText,
        String typeName,
        boolean correction,
        String filedAtText,
        List<FactView> facts,
        DetailStatsView stats,
        String statNotice) {

    private static final DateTimeFormatter DATE_TEXT = DateTimeFormatter.ofPattern("yyyy년 M월 d일");
    private static final DateTimeFormatter SEEN_AT_TEXT = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm")
            .withZone(ZoneId.of("Asia/Seoul"));

    public static DisclosureDetailView of(Disclosure disclosure, DetailStats stats) {
        return new DisclosureDetailView(disclosure.getRceptNo(), disclosure.getCorpName(),
                DisclosureListItemView.marketText(disclosure.getCorpCls()),
                DetailTypeName.of(disclosure.getTypeCode(), disclosure.getSubType(), disclosure.getConfidence()),
                disclosure.isCorrection(), filedAtText(disclosure), FactViews.of(disclosure.getFacts()),
                stats == null ? null : DetailStatsView.from(stats), Disclaimer.STAT_NOTICE);
    }

    private static String filedAtText(Disclosure disclosure) {
        return disclosure.getFirstSeenAt() == null
                ? DATE_TEXT.format(disclosure.getRceptDt())
                : SEEN_AT_TEXT.format(disclosure.getFirstSeenAt());
    }
}
