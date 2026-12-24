package bayes.module.collector.service;

import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.module.collector.dto.PageStep;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static bayes.domain.fixture.RawDisclosureFixture.기타법인;
import static bayes.domain.fixture.RawDisclosureFixture.코넥스;
import static bayes.domain.fixture.RawDisclosureFixture.코스닥;
import static bayes.domain.fixture.RawDisclosureFixture.코스피;
import static org.assertj.core.api.Assertions.assertThat;

class PageScanTest {

    private static final int MANY_PAGES = 10;

    private final PageScan scan = new PageScan();

    private static DisclosurePage page(int pageNo, List<RawDisclosure> rows) {
        return new DisclosurePage(pageNo, MANY_PAGES, rows);
    }

    private static List<RawDisclosure> 신규_코스피_한_페이지(int pageNo) {
        return List.of(코스피(pageNo + "-a"), 코스피(pageNo + "-b"));
    }

    private static Set<String> 전부_신규(List<RawDisclosure> rows) {
        return Set.copyOf(rows.stream().map(RawDisclosure::rceptNo).toList());
    }

    @Nested
    @DisplayName("등록 대상을 고를 때")
    @Tag("REQ-COL-07")
    class ToRegister {

        @Test
        void 처음_본_상장사_행만_등록_대상이다() {
            // given
            List<RawDisclosure> rows = List.of(코스피("1"), 코스닥("2"), 코넥스("3"), 기타법인("4"), 코스피("5"));

            // when
            PageStep step = scan.next(page(1, rows), Set.of("1", "2", "3", "4"));

            // then
            assertThat(step.toRegister()).extracting(RawDisclosure::rceptNo).containsExactly("1", "2");
        }
    }

    @Nested
    @DisplayName("최대 페이지에서")
    @Tag("REQ-COL-08")
    class MaxPages {

        @Test
        void 네_번째_페이지까지_모두_신규면_다음_페이지를_읽는다() {
            // given
            for (int pageNo = 1; pageNo <= 3; pageNo++) {
                List<RawDisclosure> rows = 신규_코스피_한_페이지(pageNo);
                scan.next(page(pageNo, rows), 전부_신규(rows));
            }
            List<RawDisclosure> fourth = 신규_코스피_한_페이지(4);

            // when & then
            assertThat(scan.next(page(4, fourth), 전부_신규(fourth)).hasNext()).isTrue();
        }

        @Test
        void 다섯_번째_페이지까지_모두_신규여도_멈춘다() {
            // given
            for (int pageNo = 1; pageNo <= 4; pageNo++) {
                List<RawDisclosure> rows = 신규_코스피_한_페이지(pageNo);
                scan.next(page(pageNo, rows), 전부_신규(rows));
            }
            List<RawDisclosure> fifth = 신규_코스피_한_페이지(5);

            // when & then
            assertThat(scan.next(page(5, fifth), 전부_신규(fifth)).hasNext()).isFalse();
        }
    }

    @Nested
    @DisplayName("종료를 판정할 때 상장 필터 전 전체 행을 본다")
    @Tag("REQ-COL-09")
    class BeforeListingFilter {

        @Test
        void 비상장_신규만_있는_페이지_뒤도_읽는다() {
            // given
            List<RawDisclosure> unlisted = List.of(코넥스("1"), 기타법인("2"));

            // when
            PageStep step = scan.next(page(1, unlisted), Set.of("1", "2"));

            // then
            assertThat(step.toRegister()).isEmpty();
            assertThat(step.hasNext()).isTrue();
        }

        @Test
        void 비상장_신규만_있는_페이지가_두_번_이어져도_계속_읽는다() {
            // given
            scan.next(page(1, List.of(코넥스("1"))), Set.of("1"));

            // when & then
            assertThat(scan.next(page(2, List.of(기타법인("2"))), Set.of("2")).hasNext()).isTrue();
        }
    }

    @Nested
    @DisplayName("본 것만 있는 페이지에서")
    @Tag("REQ-COL-12")
    class AllSeen {

        @Test
        void 첫_번째로_전부_본_페이지면_한_페이지_더_읽는다() {
            // when & then
            assertThat(scan.next(page(1, List.of(코스피("1"), 코스피("2"))), Set.of()).hasNext()).isTrue();
        }

        @Test
        void 연속_두_페이지가_전부_본_것이면_멈춘다() {
            // given
            scan.next(page(1, List.of(코스피("1"))), Set.of());

            // when & then
            assertThat(scan.next(page(2, List.of(코스피("2"))), Set.of()).hasNext()).isFalse();
        }

        @Test
        void 전부_본_페이지_사이에_신규가_끼면_연속으로_세지_않는다() {
            // given
            scan.next(page(1, List.of(코스피("1"))), Set.of());
            scan.next(page(2, List.of(코스피("2"), 코스피("3"))), Set.of("3"));

            // when & then
            assertThat(scan.next(page(3, List.of(코스피("4"))), Set.of()).hasNext()).isTrue();
        }
    }

    @Nested
    @DisplayName("목록 끝에서")
    @Tag("REQ-COL-08")
    class EndOfList {

        @Test
        void 빈_페이지면_멈춘다() {
            // when & then
            assertThat(scan.next(new DisclosurePage(1, 0, List.of()), Set.of()).hasNext()).isFalse();
        }

        @Test
        void 마지막_페이지면_멈춘다() {
            // given
            List<RawDisclosure> rows = 신규_코스피_한_페이지(1);

            // when & then
            assertThat(scan.next(new DisclosurePage(1, 1, rows), 전부_신규(rows)).hasNext()).isFalse();
        }

        @Test
        void 마지막_페이지_전이면_계속_읽는다() {
            // given
            List<RawDisclosure> rows = 신규_코스피_한_페이지(1);

            // when & then
            assertThat(scan.next(new DisclosurePage(1, 2, rows), 전부_신규(rows)).hasNext()).isTrue();
        }
    }

    @Nested
    @DisplayName("안전망으로 목록 전체를 읽을 때")
    @Tag("REQ-COL-32")
    class FullSweep {

        private static final int SWEEP_TOTAL_PAGES = 8;

        private final PageScan sweep = PageScan.fullSweep();

        private static DisclosurePage sweepPage(int pageNo) {
            return new DisclosurePage(pageNo, SWEEP_TOTAL_PAGES, 신규_코스피_한_페이지(pageNo));
        }

        @Test
        void 전부_본_페이지가_연속_두_번이어도_계속_읽는다() {
            // when
            sweep.next(sweepPage(1), Set.of());
            PageStep second = sweep.next(sweepPage(2), Set.of());

            // then
            assertThat(second.hasNext()).isTrue();
        }

        @Test
        void 다섯_페이지를_넘어도_계속_읽는다() {
            // given
            for (int pageNo = 1; pageNo <= 5; pageNo++) {
                sweep.next(sweepPage(pageNo), Set.of());
            }

            // when
            PageStep sixth = sweep.next(sweepPage(6), Set.of());

            // then
            assertThat(sixth.hasNext()).isTrue();
        }

        @Test
        void 마지막_페이지에서_멈춘다() {
            // given
            for (int pageNo = 1; pageNo < SWEEP_TOTAL_PAGES; pageNo++) {
                sweep.next(sweepPage(pageNo), Set.of());
            }

            // when
            PageStep last = sweep.next(sweepPage(SWEEP_TOTAL_PAGES), Set.of());

            // then
            assertThat(last.hasNext()).isFalse();
        }

        @Test
        void 빈_페이지면_멈춘다() {
            // when & then
            assertThat(sweep.next(new DisclosurePage(1, 0, List.of()), Set.of()).hasNext()).isFalse();
        }

        @Test
        void 처음_본_상장사_행만_등록_대상이다() {
            // given
            List<RawDisclosure> rows = List.of(코스피("1"), 코넥스("2"), 코스닥("3"));

            // when
            PageStep step = sweep.next(new DisclosurePage(1, SWEEP_TOTAL_PAGES, rows), Set.of("1", "2"));

            // then
            assertThat(step.toRegister()).extracting(RawDisclosure::rceptNo).containsExactly("1");
        }
    }
}
