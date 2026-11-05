package bayes.domain.fixture;

import bayes.app.server.fixture.AppFixtures;
import bayes.common.fixture.CommonFixtures;
import bayes.persistence.fixture.PersistenceFixtures;
import org.springframework.util.StringUtils;

import jakarta.persistence.Entity;

public final class DomainFixtures {

    private DomainFixtures() {
    }

    public static class Target {
    }

    @Entity
    public static class UsesJpaAndCommon {

        CommonFixtures.Target common;
    }

    public static class UsesSpring {

        boolean hasText(String s) {
            return StringUtils.hasText(s);
        }
    }

    public static class UsesJdbc {

        java.sql.Connection connection;
    }

    public static class UsesJdkHttpClient {

        java.net.http.HttpClient client;
    }

    public static class UsesPersistence {

        PersistenceFixtures.Target target;
    }

    public static class UsesApp {

        AppFixtures.Target target;
    }
}
