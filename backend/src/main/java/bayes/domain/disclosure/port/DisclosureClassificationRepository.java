package bayes.domain.disclosure.port;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureTypeCode;

import java.util.Optional;

public interface DisclosureClassificationRepository {

    Optional<Disclosure> findByRceptNo(String rceptNo);

    /** 1차 유형만 저장한다. 읽은 뒤 버전이 바뀌었으면 저장하지 않고 false를 돌려준다. */
    boolean updateType(Disclosure disclosure);

    /** 읽은 뒤 버전이 바뀌었으면 저장하지 않고 false를 돌려준다. */
    boolean updateClassified(Disclosure disclosure);

    /** 같은 회사, 같은 유형의 정정이 아닌 공시 중 접수번호가 앞선 가장 늦은 공시. */
    Optional<String> findOriginalRceptNo(String corpCode, DisclosureTypeCode type, String beforeRceptNo);
}
