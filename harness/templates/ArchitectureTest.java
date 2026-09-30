package com.bayes.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

// 위치: 골격 이슈에서 app-server의 src/test로 옮긴다.
// 패키지 이름은 OQ-09, 모듈 목록은 추적표 ARCH 영역을 따른다. 바뀌면 MODULES를 함께 고친다.
// 골격 단계에서는 대상 클래스가 없어 규칙이 비는 것을 allowEmptyShould로 허용한다. 모듈이 생기면 제거한다.
@AnalyzeClasses(packages = "com.bayes", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String MODULES = "com.bayes.(collector|classifier|stats|summary|notifier|web)..";

    @ArchTest
    static final ArchRule domain은_JPA_표준_외의_외부_기술을_모른다 = noClasses()
            .that().resideInAPackage("com.bayes.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.web..",
                    "org.springframework.http..",
                    "org.springframework.data..",
                    "org.springframework.jdbc..",
                    "com.bayes.persistence..",
                    "com.bayes.client..",
                    "com.bayes.app..",
                    MODULES)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule 모듈은_client와_persistence를_직접_쓰지_않는다 = noClasses()
            .that().resideInAPackage(MODULES)
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.bayes.client..",
                    "com.bayes.persistence..",
                    "org.springframework.http..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule 모듈끼리_참조하지_않는다 = slices()
            .matching("com.bayes.(collector|classifier|stats|summary|notifier|web)..")
            .should().notDependOnEachOther()
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule client끼리_참조하지_않는다 = slices()
            .matching("com.bayes.client.(*)..")
            .should().notDependOnEachOther()
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule client와_persistence는_모듈을_모른다 = noClasses()
            .that().resideInAnyPackage("com.bayes.client..", "com.bayes.persistence..")
            .should().dependOnClassesThat().resideInAPackage(MODULES)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule common은_다른_bayes_패키지를_모른다 = noClasses()
            .that().resideInAPackage("com.bayes.common..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.bayes.domain..",
                    "com.bayes.persistence..",
                    "com.bayes.client..",
                    "com.bayes.app..",
                    MODULES)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule 인자_없는_now를_부르지_않는다 = noClasses()
            .should().callMethod(LocalDateTime.class, "now")
            .orShould().callMethod(LocalDate.class, "now")
            .orShould().callMethod(LocalTime.class, "now")
            .orShould().callMethod(ZonedDateTime.class, "now")
            .orShould().callMethod(OffsetDateTime.class, "now")
            .orShould().callMethod(Instant.class, "now")
            .orShould().callMethod(System.class, "currentTimeMillis")
            .because("시각은 주입받은 Clock으로만 얻는다 (common.md)")
            .allowEmptyShould(true);
}
