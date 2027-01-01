package bayes.module.web.service;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.stats.TypeStatLookup;
import bayes.domain.stats.port.TypeStatQuery;
import bayes.module.web.dto.DisclosureDetailResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-WEB-22")
class DisclosureDetailQueryServiceTest {

    private static final String RCEPT_NO = "20261223000001";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-23T00:12:00Z"), ZoneId.of("Asia/Seoul"));

    // 처리 단계가 BACKFILLED라 원문을 읽는 중이 아니다
    private static Disclosure 처리가_끝난_무상증자() {
        Disclosure disclosure = Disclosure.backfill(new RawDisclosure(RCEPT_NO, "00126380", "테스트회사", "005930", "K",
                "무상증자결정", "테스트회사", LocalDate.of(2026, 12, 23), ""), CLOCK);
        disclosure.assignType(DisclosureTypeCode.BONUS_ISSUE);
        return disclosure;
    }

    private static DisclosureDetailResult 조회한다(TypeStatQuery stats) {
        Disclosure disclosure = 처리가_끝난_무상증자();
        return new DisclosureDetailQueryService(rceptNo -> Optional.of(disclosure),
                new DetailStatChooser(new TypeStatLookup(stats), stats)).find(RCEPT_NO);
    }

    @Test
    void 통계_조회가_실패해도_공시를_돌려주고_굳지_않았다고_알린다() {
        // when
        DisclosureDetailResult result = 조회한다((type, subType, market) -> {
            throw new IllegalStateException("통계 저장소 장애");
        });

        // then
        assertSoftly(s -> {
            s.assertThat(result.view().corpName()).isEqualTo("테스트회사");
            s.assertThat(result.view().stats()).isNull();
            s.assertThat(result.settled()).isFalse();
        });
    }

    @Test
    void 통계_표본이_없는_것은_실패가_아니라_굳었다고_알린다() {
        // when
        DisclosureDetailResult result = 조회한다((type, subType, market) -> List.of());

        // then
        assertSoftly(s -> {
            s.assertThat(result.view().stats()).isNotNull();
            s.assertThat(result.settled()).isTrue();
        });
    }
}
