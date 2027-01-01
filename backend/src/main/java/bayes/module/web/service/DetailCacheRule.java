package bayes.module.web.service;

import bayes.domain.disclosure.ProcessingStage;
import bayes.module.web.dto.DetailStats;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DetailCacheRule {

    /** 통계를 읽지 못했거나 원문을 읽는 중이면 곧 바뀔 응답이라 false다. */
    public static boolean isSettled(ProcessingStage stage, DetailStats stats) {
        return stats != null && stage != ProcessingStage.COLLECTED;
    }
}
