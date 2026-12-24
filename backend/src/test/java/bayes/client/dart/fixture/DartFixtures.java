package bayes.client.dart.fixture;

import bayes.client.publicdata.fixture.PublicDataFixtures;
import bayes.domain.fixture.DomainFixtures;
import bayes.module.collector.fixture.CollectorFixtures;
import bayes.persistence.fixture.PersistenceFixtures;

public final class DartFixtures {

    private DartFixtures() {
    }

    public static class Target {
    }

    public static class UsesDomain {

        DomainFixtures.Target target;
    }

    public static class UsesPublicData {

        PublicDataFixtures.Target target;
    }

    public static class UsesCollector {

        CollectorFixtures.Target target;
    }

    public static class UsesPersistence {

        PersistenceFixtures.Target target;
    }
}
