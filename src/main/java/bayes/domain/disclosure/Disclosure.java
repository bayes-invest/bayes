package bayes.domain.disclosure;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Disclosure {

    private String rceptNo;
    private String corpCode;
    private String stockCode;
    private String corpName;
    private String reportNm;
    private LocalDate rceptDt;
    private Instant firstSeenAt;
    private boolean correction;
    private ProcessingStage processingStage;
    private Instant stageUpdatedAt;
    private int retryCount;

    public static Disclosure collect(RawDisclosure row, Clock clock) {
        throw new UnsupportedOperationException();
    }
}
