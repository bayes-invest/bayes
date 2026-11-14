package bayes.module.collector.service;

import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.module.collector.dto.PageStep;

import java.util.List;
import java.util.Set;

public class PageScan {

    public static final int MAX_PAGES = 5;
    private static final int ALL_SEEN_PAGES_TO_STOP = 2;
    private final boolean fullSweep;
    private int pagesRead;
    private int consecutiveAllSeen;

    public PageScan() {
        this(false);
    }

    private PageScan(boolean fullSweep) {
        this.fullSweep = fullSweep;
    }

    public static PageScan fullSweep() {
        return new PageScan(true);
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
        boolean hasNext = page.pageNo() < page.totalPage() && (fullSweep || withinRoundLimits());
        return new PageStep(toRegister, hasNext);
    }

    private boolean withinRoundLimits() {
        return pagesRead < MAX_PAGES && consecutiveAllSeen < ALL_SEEN_PAGES_TO_STOP;
    }
}
