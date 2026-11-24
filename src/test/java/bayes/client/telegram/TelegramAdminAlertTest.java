package bayes.client.telegram;

import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AlertThrottle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(OutputCaptureExtension.class)
class TelegramAdminAlertTest {

    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final Duration FAILURE_COOLDOWN = Duration.ofMinutes(1);
    private static final String TITLE = "DART 인증 실패";
    private static final int TELEGRAM_TEXT_LIMIT = 4096;

    private final TelegramAdminSender sender = mock(TelegramAdminSender.class);
    private final RecordingThrottle throttle = new RecordingThrottle();
    private final TelegramAdminAlert alert = new TelegramAdminAlert(sender, throttle, WINDOW, FAILURE_COOLDOWN);

    @Nested
    @DisplayName("같은 제목의 알림을 거를 때")
    @Tag("REQ-BASE-38")
    class Dedup {

        @Test
        void 창_안에_같은_제목이_있으면_보내지_않는다() {
            // given
            throttle.acquirable = false;

            // when
            alert.send(AlertLevel.ERROR, TITLE, "status=010");

            // then
            verify(sender, never()).send(anyString());
        }

        @Test
        void 창_안에_같은_제목이_없으면_한_번_보낸다() {
            // when
            alert.send(AlertLevel.ERROR, TITLE, "status=010");

            // then
            verify(sender).send(anyString());
        }

        @Test
        void 설정한_창과_제목으로_자리를_잡는다() {
            // when
            alert.send(AlertLevel.ERROR, TITLE, "status=010");

            // then
            assertSoftly(s -> {
                s.assertThat(throttle.acquiredTitles).containsExactly(TITLE);
                s.assertThat(throttle.windows).containsExactly(WINDOW);
            });
        }

        @Test
        void 보내기에_성공하면_자리의_남은_시간을_바꾸지_않는다() {
            // when
            alert.send(AlertLevel.ERROR, TITLE, "status=010");

            // then
            assertThat(throttle.heldTitles).isEmpty();
        }
    }

    @Nested
    @DisplayName("보내기에 실패하면")
    @Tag("REQ-BASE-37")
    class Failure {

        @Test
        void 외부_예외를_올리지_않고_WARN을_남긴다(CapturedOutput output) {
            // given
            doThrow(new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.TELEGRAM, true, null, null))
                    .when(sender)
                    .send(anyString());

            // when & then
            assertThatCode(() -> alert.send(AlertLevel.ERROR, TITLE, "status=010")).doesNotThrowAnyException();
            assertThat(output).contains("WARN");
        }

        @Test
        void 예상하지_못한_예외도_올리지_않고_WARN을_남긴다(CapturedOutput output) {
            // given
            doThrow(new IllegalStateException("unexpected")).when(sender).send(anyString());

            // when & then
            assertThatCode(() -> alert.send(AlertLevel.ERROR, TITLE, "status=010")).doesNotThrowAnyException();
            assertThat(output).contains("WARN");
        }

        @Test
        @Tag("REQ-BASE-38")
        void 자리를_실패_대기_시간으로_줄여_장애_중에는_그_간격으로만_다시_시도한다() {
            // given
            doThrow(new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.TELEGRAM, true, null, null))
                    .when(sender)
                    .send(anyString());

            // when
            alert.send(AlertLevel.ERROR, TITLE, "status=010");

            // then
            assertSoftly(s -> {
                s.assertThat(throttle.heldTitles).containsExactly(TITLE);
                s.assertThat(throttle.holdDurations).containsExactly(FAILURE_COOLDOWN);
            });
        }

        @Test
        void 실패_대기_설정에_실패해도_올리지_않고_발송_실패를_먼저_남긴다(CapturedOutput output) {
            // given
            doThrow(new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.TELEGRAM, true, null, null))
                    .when(sender)
                    .send(anyString());
            throttle.failOnHold = true;

            // when & then
            assertThatCode(() -> alert.send(AlertLevel.ERROR, TITLE, "status=010")).doesNotThrowAnyException();
            assertThat(output.getAll().indexOf("admin alert failed"))
                    .isNotNegative()
                    .isLessThan(output.getAll().indexOf("admin alert hold failed"));
        }
    }

    @Nested
    @DisplayName("중복 제거를 확인할 수 없으면")
    @Tag("REQ-BASE-37")
    class ThrottleUnavailable {

        @Test
        void 그냥_보내고_WARN을_남긴다(CapturedOutput output) {
            // given
            throttle.failOnAcquire = true;

            // when
            alert.send(AlertLevel.ERROR, TITLE, "status=010");

            // then
            verify(sender).send(anyString());
            assertThat(output).contains("WARN");
        }
    }

    @Nested
    @DisplayName("본문을 만들 때")
    @Tag("REQ-BASE-37")
    class Text {

        @Test
        void 수준과_제목_줄_다음에_상세_줄을_둔다() {
            // when
            alert.send(AlertLevel.ERROR, TITLE, "status=010");

            // then
            verify(sender).send("[ERROR] " + TITLE + "\nstatus=010");
        }

        @Test
        void 상세가_없으면_제목_줄만_보낸다() {
            // when
            alert.send(AlertLevel.WARN, TITLE, null);

            // then
            verify(sender).send("[WARN] " + TITLE);
        }

        @Test
        void 본문이_4096자면_그대로_보낸다() {
            // given
            String detail = 상세_길이를_맞춘다(TELEGRAM_TEXT_LIMIT);

            // when
            alert.send(AlertLevel.ERROR, "t", detail);

            // then
            verify(sender).send("[ERROR] t\n" + detail);
        }

        @Test
        void 본문이_4097자면_앞_4096자만_보낸다() {
            // given
            String detail = 상세_길이를_맞춘다(TELEGRAM_TEXT_LIMIT + 1);
            String full = "[ERROR] t\n" + detail;

            // when
            alert.send(AlertLevel.ERROR, "t", detail);

            // then
            verify(sender).send(full.substring(0, TELEGRAM_TEXT_LIMIT));
        }

        private static String 상세_길이를_맞춘다(int totalLength) {
            return "x".repeat(totalLength - "[ERROR] t\n".length());
        }
    }

    private static final class RecordingThrottle implements AlertThrottle {

        private boolean acquirable = true;
        private boolean failOnAcquire;
        private boolean failOnHold;
        private final List<String> acquiredTitles = new ArrayList<>();
        private final List<Duration> windows = new ArrayList<>();
        private final List<String> heldTitles = new ArrayList<>();
        private final List<Duration> holdDurations = new ArrayList<>();

        @Override
        public boolean tryAcquire(String title, Duration window) {
            if (failOnAcquire) {
                throw new IllegalStateException("throttle down");
            }
            acquiredTitles.add(title);
            windows.add(window);
            return acquirable;
        }

        @Override
        public void holdFor(String title, Duration duration) {
            if (failOnHold) {
                throw new IllegalStateException("throttle down");
            }
            heldTitles.add(title);
            holdDurations.add(duration);
        }
    }
}
