package bayes.module.collector.service;

import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.module.collector.dto.PageStep;

import java.util.List;
import java.util.Set;

public class PageScan {

    public static final int MAX_PAGES = 5;
    private static final int ALL_SEEN_PAGES_TO_STOP = 2;
    private int pagesRead;
    private int consecutiveAllSeen;

    public static PageScan fullSweep() {
        throw new UnsupportedOperationException();
    }

    public PageStep next(DisclosurePage page, Set<String> unseenRceptNos) {
        List<RawDisclosure> rows = page.rows();
        if (rows.isEmpty()) {
            return new PageStep(List.of(), false);
        }
        pagesRead++;

        boolean allSeen = rows.stream().noneMatch(row -> unseenRceptNos.contains(row.rceptNo()));
        consecutiveAllSeen = allSeen ? consecutiveAllSeen + 1 : 0;

        List<RawDisclosure> toRegister = rows.stream()
                .filter(row -> unseenRceptNos.contains(row.rceptNo()))
                .filter(RawDisclosure::isListed)
                .toList();
        boolean hasNext = pagesRead < MAX_PAGES
                && consecutiveAllSeen < ALL_SEEN_PAGES_TO_STOP
                && page.pageNo() < page.totalPage();
        return new PageStep(toRegister, hasNext);
    }
}
