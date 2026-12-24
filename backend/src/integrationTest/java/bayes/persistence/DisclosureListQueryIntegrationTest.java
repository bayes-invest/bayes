package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureListItem;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureListQuery;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.disclosure.port.DisclosureTypeAssignmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-WEB-21")
@Tag("REQ-WEB-30")
class DisclosureListQueryIntegrationTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 23);
    private static final Instant NINE = Instant.parse("2026-12-23T00:00:00Z");
    private static final Instant TEN = Instant.parse("2026-12-23T01:00:00Z");

    private final DisclosureListQuery query;
    private final DisclosureRepository disclosures;
    private final DisclosureTypeAssignmentRepository types;
    private final JdbcTemplate jdbc;

    DisclosureListQueryIntegrationTest(
            DisclosureListQuery query,
            DisclosureRepository disclosures,
            DisclosureTypeAssignmentRepository types,
            JdbcTemplate jdbc) {
        this.query = query;
        this.disclosures = disclosures;
        this.types = types;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 공시_원장을_비운다() {
        jdbc.update("DELETE FROM disclosure");
    }

    private void 수집(String rceptNo, LocalDate rceptDt, Instant seenAt, String reportNm, DisclosureTypeCode type) {
        disclosures.insertIfAbsent(Disclosure.collect(공시(rceptNo, rceptDt, reportNm), clockAt(seenAt)));
        유형(rceptNo, type);
    }

    private void 백필(String rceptNo, DisclosureTypeCode type) {
        disclosures.insertIfAbsent(Disclosure.backfill(공시(rceptNo, DATE, "유상증자결정"), clockAt(TEN)));
        유형(rceptNo, type);
    }

    private void 유형(String rceptNo, DisclosureTypeCode type) {
        if (type != null) {
            types.assignTypes(Map.of(rceptNo, type));
        }
    }

    private static RawDisclosure 공시(String rceptNo, LocalDate rceptDt, String reportNm) {
        return new RawDisclosure(rceptNo, "00126380", "테스트회사", "005930", "K", reportNm, "테스트회사", rceptDt, "");
    }

    private static Clock clockAt(Instant instant) {
        return Clock.fixed(instant, ZoneId.of("Asia/Seoul"));
    }

    @Test
    void 목록_한_줄에_유형_이름과_정정_여부와_수집_시각을_담는다() {
        // given
        수집("20261223000001", DATE, NINE, "[기재정정]유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);

        // when & then
        assertThat(query.findByDate(DATE, true))
                .containsExactly(new DisclosureListItem("20261223000001", "테스트회사", "K", "유상증자", true, NINE));
    }

    @Test
    void 접수일이_같은_공시만_읽는다() {
        // given
        수집("20261222000001", DATE.minusDays(1), NINE, "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223000001", DATE, NINE, "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261224000001", DATE.plusDays(1), NINE, "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);

        // when & then
        assertThat(query.findByDate(DATE, true)).extracting(DisclosureListItem::rceptNo)
                .containsExactly("20261223000001");
    }

    @Test
    void 중요_공시만_읽으면_중요하지_않은_유형과_분류_전_공시가_빠진다() {
        // given
        수집("20261223000001", DATE, NINE, "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223000002", DATE, NINE, "주식등의대량보유상황보고서(일반)", DisclosureTypeCode.MAJOR_STAKE);
        수집("20261223000003", DATE, NINE, "기타 공시", DisclosureTypeCode.OTHER);
        수집("20261223000004", DATE, NINE, "유상증자결정", null);

        // when & then
        assertThat(query.findByDate(DATE, true)).extracting(DisclosureListItem::rceptNo)
                .containsExactly("20261223000001");
        assertThat(query.findByDate(DATE, false)).extracting(DisclosureListItem::rceptNo)
                .containsExactly("20261223000004", "20261223000003", "20261223000002", "20261223000001");
    }

    @Test
    void 늦게_수집한_순이고_같으면_접수번호가_큰_순이며_수집_시각이_없으면_뒤에_온다() {
        // given
        백필("20261223000009", DisclosureTypeCode.BUYBACK);
        수집("20261223000002", DATE, NINE, "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223000003", DATE, NINE, "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223000001", DATE, TEN, "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);

        // when & then
        assertThat(query.findByDate(DATE, true)).extracting(DisclosureListItem::rceptNo)
                .containsExactly("20261223000001", "20261223000003", "20261223000002", "20261223000009");
    }

    @Test
    void 같은_분에_수집한_공시는_DART가_준_최신순을_지킨다() {
        // given: DART가 최신부터 준 순서대로 조금씩 늦은 시각이 찍힌다
        수집("20261223900174", DATE, NINE.plusMillis(100), "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223800171", DATE, NINE.plusMillis(250), "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223900125", DATE, NINE.plusSeconds(59), "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);
        수집("20261223800239", DATE, NINE.plusSeconds(60), "유상증자결정", DisclosureTypeCode.RIGHTS_ISSUE);

        // when & then
        assertThat(query.findByDate(DATE, true)).extracting(DisclosureListItem::rceptNo)
                .containsExactly("20261223800239", "20261223900174", "20261223800171", "20261223900125");
    }
}
