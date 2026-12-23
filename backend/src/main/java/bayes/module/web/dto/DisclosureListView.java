package bayes.module.web.dto;

import bayes.domain.disclosure.DisclosureListItem;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public record DisclosureListView(LocalDate date, String dateText, List<DisclosureListItemView> items) {

    private static final DateTimeFormatter DATE_TEXT = DateTimeFormatter.ofPattern("yyyy년 M월 d일");

    public static DisclosureListView of(LocalDate date, List<DisclosureListItem> items) {
        return new DisclosureListView(date, date.format(DATE_TEXT),
                items.stream().map(DisclosureListItemView::from).toList());
    }
}
