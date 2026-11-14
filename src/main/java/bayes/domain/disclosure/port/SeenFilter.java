package bayes.domain.disclosure.port;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;

public interface SeenFilter {

    /** 판정에 실패하면 예외 대신 받은 접수번호를 전부 돌려준다. */
    Set<String> unseen(LocalDate date, Collection<String> rceptNos);

    /** 표시에 실패해도 예외를 던지지 않는다. */
    void markSeen(LocalDate date, Collection<String> rceptNos);
}
