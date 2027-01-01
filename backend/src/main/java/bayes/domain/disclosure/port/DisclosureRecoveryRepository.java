package bayes.domain.disclosure.port;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.ProcessingStage;

import java.time.Instant;
import java.util.List;

public interface DisclosureRecoveryRepository {

    /** 그 단계에 머문 지 오래된 순서로 돌려준다. */
    List<Disclosure> findStuck(ProcessingStage stage, Instant updatedBefore, int limit);

    /** 읽은 뒤 버전이 바뀌었으면 저장하지 않고 false를 돌려준다. */
    boolean updateStage(Disclosure disclosure);
}
