package bayes.common.fixture;

import bayes.domain.fixture.DomainFixtures;

import java.util.List;

public final class CommonFixtures {

    private CommonFixtures() {
    }

    public static class Target {
    }

    public static class UsesJdkOnly {

        List<String> values;
    }

    public static class UsesDomain {

        DomainFixtures.Target target;
    }
}
