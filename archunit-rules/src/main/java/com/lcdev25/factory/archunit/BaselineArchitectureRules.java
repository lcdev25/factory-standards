package com.lcdev25.factory.archunit;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JODATIME;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchRule;

public final class BaselineArchitectureRules {

    private BaselineArchitectureRules() {}

    public static void assertAll(String basePackage, JavaClasses classes) {
        // 1. Hexagonal architecture & strict inward dependencies
        hexagonalArchitectureRule().check(classes);
        domainPurityRule().check(classes);
        applicationIsolationRule().check(classes);

        // 2. Module isolation & cycle prevention
        noTopLevelModuleCyclesRule(basePackage).check(classes);
        noSubpackageCyclesRule(basePackage).check(classes);
        noCrossModuleInternalAccessRule(basePackage).check(classes);

        // 3. Adapter conventions
        controllersMustResideInInboundAdapterRule().check(classes);

        // 4. General Java & Spring coding hygiene
        NO_CLASSES_SHOULD_USE_FIELD_INJECTION.check(classes);
        NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS.check(classes);
        NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS.check(classes);
        NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING.check(classes);
        NO_CLASSES_SHOULD_USE_JODATIME.check(classes);
    }

    public static ArchRule hexagonalArchitectureRule() {
        return onionArchitecture()
                .domainModels("..domain.model..", "..domain.vo..", "..domain.event..", "..domain.exception..")
                .domainServices("..domain.service..")
                .applicationServices("..application..")
                .adapter("inbound", "..adapter.in..")
                .adapter("outbound", "..adapter.out..")
                .withOptionalLayers(true)
                .because(
                        "Dependencies must point strictly inward: adapters -> application -> domain, with no cross-adapter calls.");
    }

    public static ArchRule domainPurityRule() {
        return noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..application..",
                        "..adapter..",
                        "..config..",
                        "org.springframework..",
                        "jakarta.persistence..",
                        "jakarta.servlet..",
                        "com.fasterxml.jackson..")
                .because("Domain classes must remain pure business logic with zero outward or framework dependencies.");
    }

    public static ArchRule applicationIsolationRule() {
        return noClasses()
                .that()
                .resideInAPackage("..application..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..adapter..",
                        "..config..",
                        "org.springframework.web..",
                        "jakarta.persistence..",
                        "jakarta.servlet..")
                .because(
                        "Application use cases and ports must not depend on adapters, web layers, or persistence frameworks.");
    }

    public static ArchRule noTopLevelModuleCyclesRule(String basePackage) {
        return slices().matching(basePackage + ".(*)..")
                .should()
                .beFreeOfCycles()
                .allowEmptyShould(true)
                .because("Top-level feature modules must not have cyclic dependencies.");
    }

    public static ArchRule noSubpackageCyclesRule(String basePackage) {
        return slices().matching(basePackage + ".(**)")
                .should()
                .beFreeOfCycles()
                .allowEmptyShould(true)
                .because("Packages within a module must be free of dependency cycles.");
    }

    public static ArchRule noCrossModuleInternalAccessRule(String basePackage) {
        return noClasses()
                .that()
                .resideInAPackage(basePackage + ".(*)..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        basePackage + "..domain..",
                        basePackage + "..adapter..",
                        basePackage + "..application.service..",
                        basePackage + "..application.port.out..")
                .because(
                        "Cross-module dependencies must go through inbound ports (..application.port.in..) or a shared kernel, never internal domain, services, or adapters.");
    }

    public static ArchRule controllersMustResideInInboundAdapterRule() {
        return classes()
                .that()
                .areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
                .or()
                .areAnnotatedWith("org.springframework.stereotype.Controller")
                .should()
                .resideInAPackage("..adapter.in..")
                .allowEmptyShould(true)
                .because("Web controllers are driving adapters and must reside in ..adapter.in..");
    }
}
