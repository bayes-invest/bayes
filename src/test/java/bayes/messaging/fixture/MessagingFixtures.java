package bayes.messaging.fixture;

import bayes.domain.fixture.DomainFixtures;
import bayes.persistence.fixture.PersistenceFixtures;

public final class MessagingFixtures {

    private MessagingFixtures() {
    }

    public static class Target {
    }

    public static class UsesDomain {

        DomainFixtures.Target target;
    }

    public static class UsesPersistence {

        PersistenceFixtures.Target target;
    }
}
