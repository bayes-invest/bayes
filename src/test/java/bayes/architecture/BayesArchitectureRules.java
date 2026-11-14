package bayes.architecture;

import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

// 패키지 규약: ADR-0007. 모듈이 비어 있는 동안 allowEmptyShould를 둔다 (REQ-ARCH-14에서 제거).
// rootPackages는 항상 클래스가 있으므로 두지 않는다. 임포트가 0건이면 이 규칙이 실패해 알려 준다
final class BayesArchitectureRules {

    private static final String COMMON = "bayes.common..";
    private static final String DOMAIN = "bayes.domain..";
    private static final String PERSISTENCE = "bayes.persistence..";
    private static final String MESSAGING = "bayes.messaging..";
    private static final String CLIENT = "bayes.client..";
    private static final String MODULE = "bayes.module..";
    private static final String APP = "bayes.app..";

    private BayesArchitectureRules() {
    }

    // REQ-ARCH-03
    static ArchRule layerDependencies() {
        return layeredArchitecture().consideringOnlyDependenciesInLayers()
                .withOptionalLayers(true)
                .layer("Common")
                .definedBy(COMMON)
                .layer("Domain")
                .definedBy(DOMAIN)
                .layer("Persistence")
                .definedBy(PERSISTENCE)
                .layer("Messaging")
                .definedBy(MESSAGING)
                .layer("Client")
                .definedBy(CLIENT)
                .layer("Module")
                .definedBy(MODULE)
                .layer("App")
                .definedBy(APP)
                .whereLayer("App")
                .mayNotBeAccessedByAnyLayer()
                .whereLayer("Module")
                .mayOnlyBeAccessedByLayers("App")
                .whereLayer("Persistence")
                .mayOnlyBeAccessedByLayers("App")
                .whereLayer("Messaging")
                .mayOnlyBeAccessedByLayers("App")
                .whereLayer("Client")
                .mayOnlyBeAccessedByLayers("App")
                .whereLayer("Domain")
                .mayOnlyBeAccessedByLayers("Persistence", "Messaging", "Client", "Module", "App");
    }

    // REQ-ARCH-04. java.. 안의 JDBC(java.sql), HTTP 클라이언트(java.net.http)도 막는다.
    // lombok..은 컴파일 때만 쓰는 Lombok이 남기는 @lombok.Generated 표시라 허용한다 (PLAN-25)
    static ArchRule domainPurity() {
        return CompositeArchRule
                .of(classes().that()
                        .resideInAPackage(DOMAIN)
                        .should()
                        .onlyDependOnClassesThat()
                        .resideInAnyPackage("java..", "jakarta.persistence..", "lombok..", COMMON, DOMAIN)
                        .allowEmptyShould(true))
                .and(noClasses().that()
                        .resideInAPackage(DOMAIN)
                        .should()
                        .dependOnClassesThat()
                        .resideInAnyPackage("java.sql..", "java.net.http..")
                        .allowEmptyShould(true));
    }

    // REQ-ARCH-05
    static ArchRule modulesDontUseAdapters() {
        return noClasses().that()
                .resideInAPackage(MODULE)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(CLIENT, PERSISTENCE, MESSAGING)
                .allowEmptyShould(true);
    }

    // REQ-ARCH-05
    static ArchRule modulesIndependent() {
        return slices().matching("bayes.module.(*)..").should().notDependOnEachOther().allowEmptyShould(true);
    }

    // REQ-ARCH-06
    static ArchRule clientsIndependent() {
        return slices().matching("bayes.client.(*)..").should().notDependOnEachOther().allowEmptyShould(true);
    }

    // REQ-ARCH-07
    static ArchRule adaptersDontKnowModules() {
        return noClasses().that()
                .resideInAnyPackage(CLIENT, PERSISTENCE, MESSAGING)
                .should()
                .dependOnClassesThat()
                .resideInAPackage(MODULE)
                .allowEmptyShould(true);
    }

    // REQ-ARCH-08
    static ArchRule commonKnowsNothing() {
        return noClasses().that()
                .resideInAPackage(COMMON)
                .should()
                .dependOnClassesThat(resideInAPackage("bayes..").and(not(resideInAPackage(COMMON))))
                .allowEmptyShould(true);
    }

    // REQ-ARCH-09
    static ArchRule rootPackages() {
        return classes().that()
                .resideInAPackage("bayes..")
                .should()
                .resideInAnyPackage(COMMON, DOMAIN, PERSISTENCE, MESSAGING, "bayes.client.*..",
                        "bayes.module.*..", "bayes.app.*..");
    }

    // REQ-ARCH-15. Clock.system은 실행 단위의 ClockConfig에서만 만든다
    static ArchRule noImplicitNow() {
        return CompositeArchRule
                .of(noClasses()
                        .should()
                        .callMethod(LocalDateTime.class, "now")
                        .orShould()
                        .callMethod(LocalDateTime.class, "now", ZoneId.class)
                        .orShould()
                        .callMethod(LocalDate.class, "now")
                        .orShould()
                        .callMethod(LocalDate.class, "now", ZoneId.class)
                        .orShould()
                        .callMethod(LocalTime.class, "now")
                        .orShould()
                        .callMethod(LocalTime.class, "now", ZoneId.class)
                        .orShould()
                        .callMethod(ZonedDateTime.class, "now")
                        .orShould()
                        .callMethod(ZonedDateTime.class, "now", ZoneId.class)
                        .orShould()
                        .callMethod(OffsetDateTime.class, "now")
                        .orShould()
                        .callMethod(OffsetDateTime.class, "now", ZoneId.class)
                        .orShould()
                        .callMethod(Instant.class, "now")
                        .orShould()
                        .callMethod(Year.class, "now")
                        .orShould()
                        .callMethod(Year.class, "now", ZoneId.class)
                        .orShould()
                        .callMethod(YearMonth.class, "now")
                        .orShould()
                        .callMethod(YearMonth.class, "now", ZoneId.class)
                        .orShould()
                        .callMethod(System.class, "currentTimeMillis")
                        .orShould()
                        .callMethod(Clock.class, "systemDefaultZone")
                        .orShould()
                        .callMethod(Clock.class, "systemUTC")
                        .because("시각은 주입받은 Clock으로만 얻는다")
                        .allowEmptyShould(true))
                .and(noClasses().that()
                        .resideOutsideOfPackage("bayes.app.*.config")
                        .should()
                        .callMethod(Clock.class, "system", ZoneId.class)
                        .because("Clock 빈은 실행 단위의 ClockConfig에서만 만든다 (REQ-BASE-09)")
                        .allowEmptyShould(true));
    }

    // REQ-ARCH-18
    static ArchRule persistenceAndMessagingApart() {
        return CompositeArchRule
                .of(noClasses().that()
                        .resideInAPackage(PERSISTENCE)
                        .should()
                        .dependOnClassesThat()
                        .resideInAPackage(MESSAGING)
                        .allowEmptyShould(true))
                .and(noClasses().that()
                        .resideInAPackage(MESSAGING)
                        .should()
                        .dependOnClassesThat()
                        .resideInAPackage(PERSISTENCE)
                        .allowEmptyShould(true));
    }
}
