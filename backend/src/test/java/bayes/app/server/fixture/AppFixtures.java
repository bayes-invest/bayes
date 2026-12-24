package bayes.app.server.fixture;

import bayes.client.dart.fixture.DartFixtures;
import bayes.common.fixture.CommonFixtures;
import bayes.domain.fixture.DomainFixtures;
import bayes.messaging.fixture.MessagingFixtures;
import bayes.module.collector.fixture.CollectorFixtures;
import bayes.persistence.fixture.PersistenceFixtures;

public final class AppFixtures {

    private AppFixtures() {
    }

    public static class Target {
    }

    public static class UsesEveryLayer {

        CollectorFixtures.Target module;
        PersistenceFixtures.Target persistence;
        MessagingFixtures.Target messaging;
        DartFixtures.Target client;
        DomainFixtures.Target domain;
        CommonFixtures.Target common;
    }
}
