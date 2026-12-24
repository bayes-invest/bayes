package bayes.module.web.dto;

import bayes.domain.disclosure.DisclosureListItem;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public record DisclosureListItemView(
        String rceptNo,
        String corpName,
        String typeLabel,
        String marketText,
        boolean correction,
        String seenAtText) {

    private static final DateTimeFormatter SEEN_AT_TEXT = DateTimeFormatter.ofPattern("HH:mm")
            .withZone(ZoneId.of("Asia/Seoul"));

    public static DisclosureListItemView from(DisclosureListItem item) {
        return new DisclosureListItemView(item.rceptNo(), item.corpName(), item.typeLabel(),
                marketText(item.corpCls()), item.correction(), seenAtText(item.firstSeenAt()));
    }

    private static String marketText(String corpCls) {
        return switch (corpCls) {
            case "Y" -> "코스피";
            case "K" -> "코스닥";
            case null, default -> null;
        };
    }

    private static String seenAtText(Instant firstSeenAt) {
        return firstSeenAt == null ? null : SEEN_AT_TEXT.format(firstSeenAt);
    }
}
