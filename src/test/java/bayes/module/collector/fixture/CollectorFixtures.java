package bayes.module.collector.fixture;

import bayes.client.dart.fixture.DartFixtures;
import bayes.common.fixture.CommonFixtures;
import bayes.domain.fixture.DomainFixtures;
import bayes.messaging.fixture.MessagingFixtures;
import bayes.module.classifier.fixture.ClassifierFixtures;
import bayes.persistence.fixture.PersistenceFixtures;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

public final class CollectorFixtures {

    private CollectorFixtures() {
    }

    public static class Target {
    }

    public static class UsesDomainAndCommon {

        DomainFixtures.Target domain;
        CommonFixtures.Target common;
    }

    public static class UsesClient {

        DartFixtures.Target target;
    }

    public static class UsesPersistence {

        PersistenceFixtures.Target target;
    }

    public static class UsesMessaging {

        MessagingFixtures.Target target;
    }

    public static class UsesOtherModule {

        ClassifierFixtures.Target target;
    }

    public static class UsesInjectedClock {

        LocalDateTime seenAt(Clock clock) {
            return LocalDateTime.now(clock);
        }

        Instant at(Clock clock) {
            return Instant.now(clock);
        }

        long millis(Clock clock) {
            return clock.millis();
        }
    }

    public static class CallsLocalDateTimeNow {

        LocalDateTime seenAt() {
            return LocalDateTime.now();
        }
    }

    public static class CallsLocalDateNow {

        LocalDate today() {
            return LocalDate.now();
        }
    }

    public static class CallsInstantNow {

        Instant at() {
            return Instant.now();
        }
    }

    public static class CallsCurrentTimeMillis {

        long millis() {
            return System.currentTimeMillis();
        }
    }

    public static class CallsSystemUtcClock {

        Clock clock() {
            return Clock.systemUTC();
        }
    }

    public static class CallsNowWithZone {

        LocalDateTime seenAt() {
            return LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        }
    }

    public static class CreatesSystemClock {

        Clock clock() {
            return Clock.system(ZoneId.of("Asia/Seoul"));
        }
    }
}
