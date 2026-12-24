package bayes.domain.stats;

import bayes.domain.fixture.TradingDaysFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-STAT-02")
@Tag("REQ-STAT-03")
@Tag("REQ-STAT-04")
class EventDayTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    // 2025-11-03(월) ~ 2025-11-14(금), 11-12(수)는 휴장
    private static final LocalDate HOLIDAY = LocalDate.of(2025, 11, 12);
    private final TradingDays days = TradingDaysFixture
            .평일_달력(LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 14), HOLIDAY);

    private static Instant kst(int month, int day, int hour, int minute, int second) {
        return LocalDateTime.of(2025, month, day, hour, minute, second).atZone(KST).toInstant();
    }

    @Nested
    @DisplayName("실시간 수집 공시의 D0")
    class Realtime {

        @Test
        void 거래일_15시29분59초에_수집하면_그날이다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 5, 15, 29, 59), LocalDate.of(2025, 11, 5), days))
                    .contains(LocalDate.of(2025, 11, 5));
        }

        @Test
        void 거래일_15시30분에_수집하면_다음_거래일이다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 5, 15, 30, 0), LocalDate.of(2025, 11, 5), days))
                    .contains(LocalDate.of(2025, 11, 6));
        }

        @Test
        void 거래일_장_시작_전에_수집해도_그날이다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 5, 7, 0, 0), LocalDate.of(2025, 11, 5), days))
                    .contains(LocalDate.of(2025, 11, 5));
        }

        @Test
        void 토요일에_수집하면_다음_거래일인_월요일이다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 8, 10, 0, 0), LocalDate.of(2025, 11, 8), days))
                    .contains(LocalDate.of(2025, 11, 10));
        }

        @Test
        void 평일_휴장일_오전에_수집하면_다음_거래일이다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 12, 10, 0, 0), HOLIDAY, days))
                    .contains(LocalDate.of(2025, 11, 13));
        }

        @Test
        void 금요일_15시30분에_수집하면_다음_주_월요일이다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 7, 15, 30, 0), LocalDate.of(2025, 11, 7), days))
                    .contains(LocalDate.of(2025, 11, 10));
        }

        @Test
        void 달력의_마지막_거래일_15시30분에_수집하면_아직_D0를_정하지_않는다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 14, 15, 30, 0), LocalDate.of(2025, 11, 14), days)).isEmpty();
        }

        @Test
        void 달력에_아직_없는_날에_수집하면_D0를_정하지_않는다() {
            // when & then
            assertThat(EventDay.resolve(kst(11, 17, 10, 0, 0), LocalDate.of(2025, 11, 17), days)).isEmpty();
        }
    }

    @Nested
    @DisplayName("백필 공시(수집 시각 없음)의 D0")
    class Backfill {

        @Test
        void 접수일이_거래일이면_그날이다() {
            // when & then
            assertThat(EventDay.resolve(null, LocalDate.of(2025, 11, 5), days)).contains(LocalDate.of(2025, 11, 5));
        }

        @Test
        void 접수일_다음날이_휴장이어도_접수일이_거래일이면_그날이다() {
            // when & then
            assertThat(EventDay.resolve(null, LocalDate.of(2025, 11, 11), days)).contains(LocalDate.of(2025, 11, 11));
        }

        @Test
        void 접수일이_평일_휴장일이면_다음_거래일이다() {
            // when & then
            assertThat(EventDay.resolve(null, HOLIDAY, days)).contains(LocalDate.of(2025, 11, 13));
        }

        @Test
        void 접수일이_토요일이면_월요일이다() {
            // when & then
            assertThat(EventDay.resolve(null, LocalDate.of(2025, 11, 8), days)).contains(LocalDate.of(2025, 11, 10));
        }

        @Test
        void 접수일이_달력의_마지막_거래일이면_그날이다() {
            // when & then
            assertThat(EventDay.resolve(null, LocalDate.of(2025, 11, 14), days)).contains(LocalDate.of(2025, 11, 14));
        }

        @Test
        void 접수일이_달력에_아직_없는_날이면_D0를_정하지_않는다() {
            // when & then
            assertThat(EventDay.resolve(null, LocalDate.of(2025, 11, 17), days)).isEmpty();
        }
    }
}
