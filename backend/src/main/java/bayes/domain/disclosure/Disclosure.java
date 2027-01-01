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
import jakarta.persistence.Version;

import static bayes.common.error.ErrorCode.ILLEGAL_STATE_TRANSITION;
import static bayes.common.error.ErrorCode.INVALID_INPUT;

@Entity
@Table(name = "disclosure")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Disclosure {

    private static final int MAX_RETRIES = 3;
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

    @Column(name = "original_rcept_no", length = 14)
    private String originalRceptNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_code", length = 32)
    private DisclosureTypeCode typeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "sub_type", length = 32)
    private DisclosureSubType subType;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidence", length = 16)
    private Confidence confidence;

    @Column(name = "facts", columnDefinition = "jsonb")
    private DisclosureFacts facts;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_stage", nullable = false, length = 16)
    private ProcessingStage processingStage;

    @Column(name = "stage_updated_at", nullable = false)
    private Instant stageUpdatedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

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
            String originalRceptNo,
            DisclosureTypeCode typeCode,
            DisclosureDetail detail,
            ProcessingStage processingStage,
            Instant stageUpdatedAt,
            int retryCount,
            long version) {
        this.rceptNo = rceptNo;
        this.corpCode = corpCode;
        this.stockCode = stockCode;
        this.corpName = corpName;
        this.corpCls = corpCls;
        this.reportNm = reportNm;
        this.rceptDt = rceptDt;
        this.firstSeenAt = firstSeenAt;
        this.correction = correction;
        this.originalRceptNo = originalRceptNo;
        this.typeCode = typeCode;
        applyDetail(detail);
        this.processingStage = processingStage;
        this.stageUpdatedAt = stageUpdatedAt;
        this.retryCount = retryCount;
        this.version = version;
    }

    public static Disclosure collect(RawDisclosure row, Clock clock) {
        Instant now = clock.instant();
        return from(row, now, ProcessingStage.COLLECTED, now);
    }

    /** 과거 목록에서 적재한 공시. 수집 시각이 없고 이벤트 대상이 아니다. */
    public static Disclosure backfill(RawDisclosure row, Clock clock) {
        return from(row, null, ProcessingStage.BACKFILLED, clock.instant());
    }

    /** 저장소에서 읽은 공시를 다시 만든다. 검증 없이 저장된 값을 그대로 옮긴다. */
    public static Disclosure restore(RawDisclosure row, DisclosureState state) {
        return Disclosure.builder()
                .rceptNo(row.rceptNo())
                .corpCode(row.corpCode())
                .stockCode(row.stockCode())
                .corpName(row.corpName())
                .corpCls(row.corpCls())
                .reportNm(row.reportNm())
                .rceptDt(row.rceptDt())
                .firstSeenAt(state.firstSeenAt())
                .correction(state.correction())
                .originalRceptNo(state.originalRceptNo())
                .typeCode(state.typeCode())
                .detail(state.detail())
                .processingStage(state.processingStage())
                .stageUpdatedAt(state.stageUpdatedAt())
                .retryCount(state.retryCount())
                .version(state.version())
                .build();
    }

    public void classify(DisclosureTypeCode type, String originalRceptNo, Clock clock) {
        DisclosureTypeCode required = requireType(type);
        this.processingStage = processingStage.transitionTo(ProcessingStage.CLASSIFIED);
        this.typeCode = required;
        this.originalRceptNo = originalRceptNo;
        this.stageUpdatedAt = clock.instant();
    }

    private static DisclosureTypeCode requireType(DisclosureTypeCode type) {
        if (type == null) {
            throw new BayesException(INVALID_INPUT, "type_code");
        }
        return type;
    }

    /** 원문을 받기 전에 1차 유형만 정한다. 처리 단계는 그대로다. */
    public void assignType(DisclosureTypeCode type) {
        this.typeCode = requireType(type);
    }

    public void classify(DisclosureTypeCode type, String originalRceptNo, DisclosureDetail detail, Clock clock) {
        classify(type, originalRceptNo, clock);
        applyDetail(detail);
    }

    private void applyDetail(DisclosureDetail detail) {
        if (detail == null) {
            return;
        }
        this.subType = detail.subType();
        this.confidence = detail.confidence();
        this.facts = detail.facts();
    }

    /** 백필 공시의 상세만 채운다. 처리 단계와 단계 시각은 그대로다. */
    public void fillDetail(DisclosureDetail detail) {
        if (processingStage != ProcessingStage.BACKFILLED) {
            throw new BayesException(ILLEGAL_STATE_TRANSITION, "fillDetail stage=" + processingStage);
        }
        applyDetail(detail);
    }

    /** 다시 시도할 수 있으면 횟수를 올리고 true, 아니면 FAILED로 바꾸고 false를 돌려준다. */
    public boolean retryOrFail(Clock clock) {
        ProcessingStage failed = processingStage.transitionTo(ProcessingStage.FAILED);
        boolean retryable = retryCount < MAX_RETRIES && !rceptDt.isBefore(LocalDate.now(clock));

        if (retryable) {
            this.retryCount++;
        } else {
            this.processingStage = failed;
        }
        this.stageUpdatedAt = clock.instant();
        return retryable;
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
