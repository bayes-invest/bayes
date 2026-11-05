package bayes.persistence.fixture;

import bayes.domain.fixture.DomainFixtures;
import bayes.messaging.fixture.MessagingFixtures;
import bayes.module.collector.fixture.CollectorFixtures;

public final class PersistenceFixtures {

    private PersistenceFixtures() {
    }

    public static class Target {
    }

    public static class UsesDomain {

        DomainFixtures.Target target;
    }

    public static class UsesMessaging {

        MessagingFixtures.Target target;
    }

    public static class UsesCollector {

        CollectorFixtures.Target target;
    }
}
