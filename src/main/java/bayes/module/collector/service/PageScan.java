package bayes.module.collector.service;

import bayes.domain.disclosure.DisclosurePage;
import bayes.module.collector.dto.PageStep;

import java.util.Set;

/** 회차 하나의 페이지 진행 상태. 회차마다 새로 만든다. */
public class PageScan {

    public static final int MAX_PAGES = 5; // REQ-COL-08

    public PageStep next(DisclosurePage page, Set<String> unseenRceptNos) {
        throw new UnsupportedOperationException();
    }
}
