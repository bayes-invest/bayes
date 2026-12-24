package bayes.domain.disclosure.port;

import bayes.domain.disclosure.DisclosureListItem;

import java.time.LocalDate;
import java.util.List;

public interface DisclosureListQuery {

    /** 접수일이 date인 공시를 늦게 수집한 순으로. 수집 시각이 없는 공시는 뒤에 온다. 정정 공시도 넣는다. */
    List<DisclosureListItem> findByDate(LocalDate date, boolean importantOnly);
}
