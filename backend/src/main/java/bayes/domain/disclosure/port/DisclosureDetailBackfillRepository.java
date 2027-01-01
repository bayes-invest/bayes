package bayes.domain.disclosure.port;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureTypeCode;

import java.util.List;
import java.util.Set;

/** 대상은 백필한 공시 중 정정이 아니고 상세(confidence)가 비어 있는 것이다. */
public interface DisclosureDetailBackfillRepository {

    /** 접수번호 순으로 afterRceptNo 다음부터 limit건. afterRceptNo가 null이면 처음부터. */
    List<Disclosure> findWithoutDetail(Set<DisclosureTypeCode> types, String afterRceptNo, int limit);

    int countWithoutDetail(Set<DisclosureTypeCode> types);

    /** 상세만 저장한다. 읽은 뒤 유형이나 버전이 바뀌었으면 쓰지 않고 false. */
    boolean updateDetail(Disclosure disclosure);
}
