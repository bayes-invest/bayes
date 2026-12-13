package bayes.app.batch.backfill;

import bayes.domain.disclosure.RawDisclosure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

// DART 목록의 corp_cls는 조회 시점 값이라 상장폐지된 회사가 E로 나온다. 종목코드가 남은 E도 저장한다 (PLAN-39 D1)
@Tag("REQ-COL-36")
class BackfillRowFilterTest {

    private static RawDisclosure 행(String corpCls, String stockCode) {
        return new RawDisclosure("20210215000001", "00126380", "테스트회사", stockCode, corpCls, "주요사항보고서(유상증자결정)",
                "테스트회사", LocalDate.of(2021, 2, 15), "");
    }

    @Nested
    @DisplayName("종목코드가 있으면")
    class WithStockCode {

        @ParameterizedTest
        @ValueSource(strings = {"Y", "K", "E"})
        void 코스피_코스닥_기타법인은_저장한다(String corpCls) {
            // when & then
            assertThat(BackfillRowFilter.accepts(행(corpCls, "158310"))).isTrue();
        }

        @Test
        void 코넥스는_저장하지_않는다() {
            // when & then
            assertThat(BackfillRowFilter.accepts(행("N", "158310"))).isFalse();
        }

        @Test
        void 상장_구분이_없으면_저장하지_않는다() {
            // when & then
            assertThat(BackfillRowFilter.accepts(행(null, "158310"))).isFalse();
        }
    }

    @Nested
    @DisplayName("종목코드가 없으면")
    class WithoutStockCode {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"      ", " "})
        void 기타법인은_저장하지_않는다(String stockCode) {
            // when & then
            assertThat(BackfillRowFilter.accepts(행("E", stockCode))).isFalse();
        }

        @ParameterizedTest
        @NullAndEmptySource
        void 코스피여도_저장하지_않는다(String stockCode) {
            // when & then
            assertThat(BackfillRowFilter.accepts(행("Y", stockCode))).isFalse();
        }
    }
}
