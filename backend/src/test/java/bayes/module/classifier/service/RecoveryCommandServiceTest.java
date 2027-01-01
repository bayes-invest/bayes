package bayes.module.classifier.service;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.port.DisclosureRecoveryRepository;
import bayes.domain.notify.port.AdminAlert;
import bayes.module.classifier.config.RecoveryProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static bayes.domain.fixture.RawDisclosureFixture.코스피;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class RecoveryCommandServiceTest {

    // 접수일(2026-11-05) 다음 날이라 모두 FAILED가 된다
    private static final Clock NEXT_DAY = Clock.fixed(Instant.parse("2026-11-06T03:00:00Z"), ZoneId.of("Asia/Seoul"));

    private final List<String> alerts = new ArrayList<>();
    private final AdminAlert adminAlert = (level, title, detail) -> alerts.add(detail);

    @Test
    @Tag("REQ-BASE-48")
    void 도중에_저장이_실패해도_이미_FAILED로_저장한_공시는_알린다() {
        // given
        DisclosureRecoveryRepository repository = new DisclosureRecoveryRepository() {

            @Override
            public List<Disclosure> findStuck(ProcessingStage stage, Instant updatedBefore, int limit) {
                return List.of(Disclosure.collect(코스피("20261105000001"), NEXT_DAY),
                        Disclosure.collect(코스피("20261105000002"), NEXT_DAY));
            }

            @Override
            public boolean updateStage(Disclosure disclosure) {
                if (disclosure.getRceptNo().equals("20261105000002")) {
                    throw new IllegalStateException("DB 오류");
                }
                return true;
            }
        };
        RecoveryCommandService service = new RecoveryCommandService(repository, adminAlert,
                new TransactionTemplate(mock(PlatformTransactionManager.class)), NEXT_DAY,
                mock(ApplicationEventPublisher.class),
                new RecoveryProperties(Duration.ofMinutes(5), Duration.ofMinutes(4), 200));

        // when & then
        assertThatThrownBy(service::recoverCollected).isInstanceOf(IllegalStateException.class);
        assertThat(alerts).hasSize(1);
        assertThat(alerts.getFirst()).contains("건수=1")
                .contains("20261105000001")
                .doesNotContain("20261105000002");
    }
}
