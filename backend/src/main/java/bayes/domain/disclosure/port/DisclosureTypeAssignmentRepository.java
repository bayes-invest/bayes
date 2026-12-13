package bayes.domain.disclosure.port;

import bayes.domain.disclosure.DisclosureTitle;
import bayes.domain.disclosure.DisclosureTypeCode;

import java.util.List;
import java.util.Map;

public interface DisclosureTypeAssignmentRepository {

    /** 접수번호 순으로 afterRceptNo 다음부터 limit건. afterRceptNo가 null이면 처음부터. */
    List<DisclosureTitle> findTitlesAfter(String afterRceptNo, int limit);

    /** 유형만 바꾼다. 처리 단계와 버전은 그대로 두고, 값이 같은 행은 쓰지 않는다. 바뀐 행 수를 돌려준다. */
    int assignTypes(Map<String, DisclosureTypeCode> rceptNoToType);
}
