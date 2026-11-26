package bayes.app.server;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.Async;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import({StoppedPollingConfig.class, AsyncConfigIntegrationTest.Probe.class})
@Tag("REQ-BASE-52")
@Tag("REQ-BASE-40")
class AsyncConfigIntegrationTest {

    private static final String TRACE_KEY = "traceId";
    private static final String TRACE_ID = "trace-48";

    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Probe probe;

    AsyncConfigIntegrationTest(ApplicationEventPublisher events, TransactionTemplate tx, Probe probe) {
        this.events = events;
        this.tx = tx;
        this.probe = probe;
    }

    @AfterEach
    void MDC를_비운다() {
        MDC.clear();
    }

    @Test
    void 비동기_리스너_안에서_발행_쪽_MDC_값이_보이고_가상_스레드에서_돈다() throws Exception {
        // given
        MDC.put(TRACE_KEY, TRACE_ID);
        CompletableFuture<Seen> seen = new CompletableFuture<>();

        // when
        tx.executeWithoutResult(status -> events.publishEvent(new Ping(seen)));

        // then
        Seen result = seen.get(5, TimeUnit.SECONDS);
        assertSoftly(s -> {
            s.assertThat(result.mdc()).containsEntry(TRACE_KEY, TRACE_ID);
            s.assertThat(result.thread()).isNotEqualTo(Thread.currentThread());
            s.assertThat(result.thread().isVirtual()).isTrue();
        });
    }

    record Ping(CompletableFuture<Seen> seen) {
    }

    record Seen(Map<String, String> mdc, Thread thread) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probe {

        @Async
        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        void on(Ping ping) {
            Map<String, String> mdc = MDC.getCopyOfContextMap();
            ping.seen().complete(new Seen(mdc == null ? Map.of() : mdc, Thread.currentThread()));
        }
    }
}
