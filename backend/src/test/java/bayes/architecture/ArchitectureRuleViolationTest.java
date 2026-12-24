package bayes.architecture;

import bayes.app.server.fixture.AppFixtures;
import bayes.client.dart.fixture.DartFixtures;
import bayes.client.publicdata.fixture.PublicDataFixtures;
import bayes.common.fixture.CommonFixtures;
import bayes.domain.fixture.DomainFixtures;
import bayes.messaging.fixture.MessagingFixtures;
import bayes.module.classifier.fixture.ClassifierFixtures;
import bayes.module.collector.fixture.CollectorFixtures;
import bayes.persistence.fixture.PersistenceFixtures;
import bayes.stray.fixture.StrayFixtures;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-ARCH-13")
class ArchitectureRuleViolationTest {

    private static JavaClasses classes(Class<?>... types) {
        return new ClassFileImporter().importClasses(types);
    }

    private static boolean violates(Supplier<ArchRule> rule, Class<?>... types) {
        return rule.get().evaluate(classes(types)).hasViolation();
    }

    @Nested
    @DisplayName("의존 방향 규칙은")
    @Tag("REQ-ARCH-03")
    class LayerDependencies {

        @Test
        void app이_모든_계층을_참조하는_것은_허용한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::layerDependencies, AppFixtures.UsesEveryLayer.class,
                    CollectorFixtures.Target.class, PersistenceFixtures.Target.class, MessagingFixtures.Target.class,
                    DartFixtures.Target.class, DomainFixtures.Target.class, CommonFixtures.Target.class)).isFalse();
        }

        @Test
        void 모듈이_domain과_common을_참조하는_것은_허용한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::layerDependencies, CollectorFixtures.UsesDomainAndCommon.class,
                    DomainFixtures.Target.class, CommonFixtures.Target.class)).isFalse();
        }

        @Test
        void domain이_app을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::layerDependencies, DomainFixtures.UsesApp.class,
                    AppFixtures.Target.class)).isTrue();
        }

        @Test
        void client가_persistence를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::layerDependencies, DartFixtures.UsesPersistence.class,
                    PersistenceFixtures.Target.class)).isTrue();
        }
    }

    @Nested
    @DisplayName("domain 순수성 규칙은")
    @Tag("REQ-ARCH-04")
    class DomainPurity {

        @Test
        void JPA_표준과_common만_쓰면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::domainPurity, DomainFixtures.UsesJpaAndCommon.class))
                    .isFalse();
        }

        @Test
        void 스프링을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::domainPurity, DomainFixtures.UsesSpring.class)).isTrue();
        }

        @Test
        void persistence를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::domainPurity, DomainFixtures.UsesPersistence.class)).isTrue();
        }

        @Test
        void JDBC를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::domainPurity, DomainFixtures.UsesJdbc.class)).isTrue();
        }

        @Test
        void JDK_HTTP_클라이언트를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::domainPurity, DomainFixtures.UsesJdkHttpClient.class)).isTrue();
        }
    }

    @Nested
    @DisplayName("기능 모듈 규칙은")
    @Tag("REQ-ARCH-05")
    class Modules {

        @Test
        void domain과_common만_참조하면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::modulesDontUseAdapters,
                    CollectorFixtures.UsesDomainAndCommon.class)).isFalse();
        }

        @Test
        void client를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::modulesDontUseAdapters, CollectorFixtures.UsesClient.class))
                    .isTrue();
        }

        @Test
        void persistence를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::modulesDontUseAdapters,
                    CollectorFixtures.UsesPersistence.class)).isTrue();
        }

        @Test
        void messaging을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::modulesDontUseAdapters, CollectorFixtures.UsesMessaging.class))
                    .isTrue();
        }

        @Test
        void 다른_모듈을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::modulesIndependent, CollectorFixtures.UsesOtherModule.class,
                    ClassifierFixtures.Target.class)).isTrue();
        }

        @Test
        void 다른_모듈을_참조하지_않으면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::modulesIndependent,
                    CollectorFixtures.UsesDomainAndCommon.class, ClassifierFixtures.Target.class)).isFalse();
        }
    }

    @Nested
    @DisplayName("client 규칙은")
    @Tag("REQ-ARCH-06")
    class Clients {

        @Test
        void 다른_client를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::clientsIndependent, DartFixtures.UsesPublicData.class,
                    PublicDataFixtures.Target.class)).isTrue();
        }

        @Test
        void 다른_client를_참조하지_않으면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::clientsIndependent, DartFixtures.UsesDomain.class,
                    PublicDataFixtures.Target.class)).isFalse();
        }
    }

    @Nested
    @DisplayName("어댑터 계층 규칙은")
    @Tag("REQ-ARCH-07")
    class Adapters {

        @Test
        void client가_모듈을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::adaptersDontKnowModules, DartFixtures.UsesCollector.class))
                    .isTrue();
        }

        @Test
        void persistence가_모듈을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::adaptersDontKnowModules,
                    PersistenceFixtures.UsesCollector.class)).isTrue();
        }

        @Test
        void domain만_참조하면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::adaptersDontKnowModules, DartFixtures.UsesDomain.class,
                    PersistenceFixtures.UsesDomain.class, MessagingFixtures.UsesDomain.class)).isFalse();
        }
    }

    @Nested
    @DisplayName("common 규칙은")
    @Tag("REQ-ARCH-08")
    class Common {

        @Test
        void JDK만_참조하면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::commonKnowsNothing, CommonFixtures.UsesJdkOnly.class))
                    .isFalse();
        }

        @Test
        void 다른_bayes_모듈을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::commonKnowsNothing, CommonFixtures.UsesDomain.class)).isTrue();
        }
    }

    @Nested
    @DisplayName("루트 패키지 규칙은")
    @Tag("REQ-ARCH-09")
    class RootPackages {

        @Test
        void 정해진_루트_패키지_아래면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::rootPackages, CommonFixtures.Target.class,
                    DomainFixtures.Target.class, PersistenceFixtures.Target.class, MessagingFixtures.Target.class,
                    DartFixtures.Target.class, CollectorFixtures.Target.class, AppFixtures.Target.class)).isFalse();
        }

        @Test
        void 정해지지_않은_루트_패키지면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::rootPackages, StrayFixtures.OutsideRootPackages.class))
                    .isTrue();
        }
    }

    @Nested
    @DisplayName("시각 규칙은")
    @Tag("REQ-ARCH-15")
    class ImplicitNow {

        @Test
        void 주입한_Clock으로_시각을_얻으면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::noImplicitNow, CollectorFixtures.UsesInjectedClock.class))
                    .isFalse();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(classes = {
                CollectorFixtures.CallsLocalDateTimeNow.class,
                CollectorFixtures.CallsLocalDateNow.class,
                CollectorFixtures.CallsInstantNow.class,
                CollectorFixtures.CallsCurrentTimeMillis.class,
                CollectorFixtures.CallsSystemUtcClock.class,
                CollectorFixtures.CallsNowWithZone.class,
                CollectorFixtures.CreatesSystemClock.class})
        void 시스템_시계를_직접_읽으면_실패한다(Class<?> fixture) {
            // when & then
            assertThat(violates(BayesArchitectureRules::noImplicitNow, fixture)).isTrue();
        }
    }

    @Nested
    @DisplayName("persistence와 messaging 규칙은")
    @Tag("REQ-ARCH-18")
    class PersistenceAndMessaging {

        @Test
        void persistence가_messaging을_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::persistenceAndMessagingApart,
                    PersistenceFixtures.UsesMessaging.class)).isTrue();
        }

        @Test
        void messaging이_persistence를_참조하면_실패한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::persistenceAndMessagingApart,
                    MessagingFixtures.UsesPersistence.class)).isTrue();
        }

        @Test
        void 서로_참조하지_않으면_통과한다() {
            // when & then
            assertThat(violates(BayesArchitectureRules::persistenceAndMessagingApart,
                    PersistenceFixtures.UsesDomain.class, MessagingFixtures.UsesDomain.class)).isFalse();
        }
    }
}
