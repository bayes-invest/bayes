package bayes.domain.stats.port;

import bayes.domain.stats.EventCandidate;
import bayes.domain.stats.EventDayRow;
import bayes.domain.stats.EventReturn;
import bayes.domain.stats.EventTarget;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface EventReturnRepository {

    /** 종목코드가 있는 공시 중 D0가 없거나 접수일이 recentFrom 이후인 것(all이면 전부), 접수번호 순으로 afterRceptNo 다음부터 limit건. */
    List<EventDayRow> findEventDaysAfter(String afterRceptNo, LocalDate recentFrom, boolean all, int limit);

    /** 값이 같은 행은 쓰지 않는다. 바뀐 행 수를 돌려준다. */
    int assignEventDays(Map<String, LocalDate> rceptNoToD0);

    /**
     * MVP 유형의 정정 아닌 공시 중 D0가 baseDate 이하이고, 결과가 없거나 complete가 아니거나 D0가 바뀐 것(recompute면 전부). (종목코드, 접수번호) 순으로 커서 다음부터
     * limit건. 커서가 null이면 처음부터.
     */
    List<EventTarget> findTargetsAfter(
            String afterStockCode,
            String afterRceptNo,
            LocalDate baseDate,
            boolean recompute,
            int limit);

    /** 종목별로, D0가 baseDate 이하인 OTHER 아닌 공시(정정 포함). */
    Map<String, List<EventCandidate>> findCandidates(Collection<String> stockCodes, LocalDate baseDate);

    /** 접수번호가 같으면 덮어쓴다. */
    void upsertAll(Map<String, EventReturn> rceptNoToResult);
}
