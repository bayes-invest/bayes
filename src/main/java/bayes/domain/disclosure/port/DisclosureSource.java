package bayes.domain.disclosure.port;

import bayes.domain.disclosure.DisclosurePage;

import java.time.LocalDate;

public interface DisclosureSource {

    /** 실패는 ExternalSourceException으로 던지고, 조회 데이터가 없으면 빈 페이지를 돌려준다. */
    DisclosurePage fetchPage(LocalDate date, int pageNo);
}
