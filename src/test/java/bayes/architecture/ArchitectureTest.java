package bayes.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTag;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "bayes", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    @ArchTag("REQ-ARCH-03")
    static final ArchRule 계층_의존_방향을_지킨다 = BayesArchitectureRules.layerDependencies();

    @ArchTest
    @ArchTag("REQ-ARCH-04")
    static final ArchRule domain은_JPA_표준과_common만_안다 = BayesArchitectureRules.domainPurity();

    @ArchTest
    @ArchTag("REQ-ARCH-05")
    static final ArchRule 모듈은_어댑터를_직접_쓰지_않는다 = BayesArchitectureRules.modulesDontUseAdapters();

    @ArchTest
    @ArchTag("REQ-ARCH-05")
    static final ArchRule 모듈끼리_참조하지_않는다 = BayesArchitectureRules.modulesIndependent();

    @ArchTest
    @ArchTag("REQ-ARCH-06")
    static final ArchRule client끼리_참조하지_않는다 = BayesArchitectureRules.clientsIndependent();

    @ArchTest
    @ArchTag("REQ-ARCH-07")
    static final ArchRule 어댑터는_모듈을_모른다 = BayesArchitectureRules.adaptersDontKnowModules();

    @ArchTest
    @ArchTag("REQ-ARCH-08")
    static final ArchRule common은_다른_bayes_패키지를_모른다 = BayesArchitectureRules.commonKnowsNothing();

    @ArchTest
    @ArchTag("REQ-ARCH-09")
    static final ArchRule 정해진_루트_패키지에만_둔다 = BayesArchitectureRules.rootPackages();

    @ArchTest
    @ArchTag("REQ-ARCH-15")
    static final ArchRule 시스템_시계를_직접_읽지_않는다 = BayesArchitectureRules.noImplicitNow();

    @ArchTest
    @ArchTag("REQ-ARCH-18")
    static final ArchRule persistence와_messaging은_서로_모른다 = BayesArchitectureRules.persistenceAndMessagingApart();
}
