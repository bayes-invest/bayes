package bayes.domain.disclosure.port;

import bayes.domain.disclosure.DisclosureCategory;
import bayes.domain.disclosure.DisclosurePage;

import java.time.LocalDate;

public interface DisclosureArchive {

    /** 공시 종류를 지정해 과거 목록을 읽는다. 실패는 ExternalSourceException으로 던지고, 데이터가 없으면 빈 페이지를 돌려준다. */
    DisclosurePage fetchPage(LocalDate date, DisclosureCategory category, int pageNo);
}
