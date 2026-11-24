package bayes.domain.disclosure;

import bayes.common.error.BayesException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import static bayes.common.error.ErrorCode.INVALID_INPUT;

@Entity
@Table(name = "disclosure")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Disclosure {

    private static final List<String> CORRECTION_PREFIXES = List.of("[기재정정]", "[첨부정정]", "[첨부추가]", "[변경등록]",
            "[연장결정]", "[발행조건확정]", "[정정명령부과]", "[정정제출요구]");

    @Id
    @Column(name = "rcept_no", nullable = false, length = 14)
    private String rceptNo;

    @Column(name = "corp_code", nullable = false, length = 8)
    private String corpCode;

    @Column(name = "stock_code", length = 6)
    private String stockCode;

    @Column(name = "corp_name", nullable = false, length = 100)
    private String corpName;

    @Column(name = "corp_cls", length = 1)
    private String corpCls;

    @Column(name = "report_nm", nullable = false, length = 300)
    private String reportNm;

    @Column(name = "rcept_dt", nullable = false)
    private LocalDate rceptDt;

    @Column(name = "first_seen_at")
    private Instant firstSeenAt;

    @Column(name = "is_correction", nullable = false)
    private boolean correction;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_stage", nullable = false, length = 16)
    private ProcessingStage processingStage;

    @Column(name = "stage_updated_at", nullable = false)
    private Instant stageUpdatedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Builder(access = AccessLevel.PRIVATE)
    private Disclosure(
            String rceptNo,
            String corpCode,
            String stockCode,
            String corpName,
            String corpCls,
            String reportNm,
            LocalDate rceptDt,
            Instant firstSeenAt,
            boolean correction,
            ProcessingStage processingStage,
            Instant stageUpdatedAt,
            int retryCount) {
        this.rceptNo = rceptNo;
        this.corpCode = corpCode;
        this.stockCode = stockCode;
        this.corpName = corpName;
        this.corpCls = corpCls;
        this.reportNm = reportNm;
        this.rceptDt = rceptDt;
        this.firstSeenAt = firstSeenAt;
        this.correction = correction;
        this.processingStage = processingStage;
        this.stageUpdatedAt = stageUpdatedAt;
        this.retryCount = retryCount;
    }

    public static Disclosure collect(RawDisclosure row, Clock clock) {
        Instant now = clock.instant();
        return from(row, now, ProcessingStage.COLLECTED, now);
    }

    /** 과거 목록에서 적재한 공시. 수집 시각이 없고 이벤트 대상이 아니다. */
    public static Disclosure backfill(RawDisclosure row, Clock clock) {
        return from(row, null, ProcessingStage.BACKFILLED, clock.instant());
    }

    private static Disclosure from(RawDisclosure row, Instant firstSeenAt, ProcessingStage stage, Instant now) {
        String reportNm = required(row.reportNm(), "report_nm").stripTrailing();

        return Disclosure.builder()
                .rceptNo(required(row.rceptNo(), "rcept_no"))
                .corpCode(required(row.corpCode(), "corp_code"))
                .stockCode(row.stockCode())
                .corpName(required(row.corpName(), "corp_name"))
                .corpCls(row.corpCls())
                .reportNm(reportNm)
                .rceptDt(row.rceptDt())
                .firstSeenAt(firstSeenAt)
                .correction(CORRECTION_PREFIXES.stream().anyMatch(reportNm::startsWith))
                .processingStage(stage)
                .stageUpdatedAt(now)
                .retryCount(0)
                .build();
    }

    private static String required(String value, String field) {
        if (value == null) {
            throw new BayesException(INVALID_INPUT, field);
        }
        return value;
    }
}
