# factory-standards

Shared build, code quality, architecture, and CI/CD standards for Java / Spring Boot services in the software factory.

## What This Repository Provides

This repository is a multi-module Maven reactor (`com.lcdev25.factory:factory-standards-reactor`) containing:

### 1. `archunit-rules` (`com.lcdev25.factory:archunit-rules`)

A reusable Java 25 library built on [ArchUnit](https://www.archunit.org/) (`archunit-junit5` 1.5.1) that provides `com.lcdev25.factory.archunit.BaselineArchitectureRules`. Calling `BaselineArchitectureRules.assertAll(basePackage, classes)` enforces:

- **Hexagonal (Onion) Architecture & Strict Inward Dependencies** (`hexagonalArchitectureRule`, `domainPurityRule`, `applicationIsolationRule`)
  - Layer mapping:
    - Domain models: `..domain.model..`, `..domain.vo..`, `..domain.event..`, `..domain.exception..`
    - Domain services: `..domain.service..`
    - Application services: `..application..`
    - Inbound adapters: `..adapter.in..`
    - Outbound adapters: `..adapter.out..`
  - `..domain..` classes must not depend on `..application..`, `..adapter..`, `..config..`, `org.springframework..`, `jakarta.persistence..`, `jakarta.servlet..`, or `com.fasterxml.jackson..`.
  - `..application..` classes must not depend on `..adapter..`, `..config..`, `org.springframework.web..`, `jakarta.persistence..`, or `jakarta.servlet..`.
- **Module Isolation & Cycle Prevention** (`noTopLevelModuleCyclesRule`, `noSubpackageCyclesRule`, `noCrossModuleInternalAccessRule`)
  - Prevents dependency cycles across top-level feature modules (`<basePackage>.(*)..`) and subpackages (`<basePackage>.(**)`).
  - Restricts cross-module access so modules communicate via inbound ports (`..application.port.in..`) or a shared kernel rather than internal `..domain..`, `..adapter..`, `..application.service..`, or `..application.port.out..` packages.
- **Adapter Conventions** (`controllersMustResideInInboundAdapterRule`)
  - Classes annotated with `@RestController` or `@Controller` must reside in `..adapter.in..`.
- **General Java & Spring Coding Hygiene**
  - Disallows field injection (`NO_CLASSES_SHOULD_USE_FIELD_INJECTION`), standard stream access (`NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS`), throwing generic exceptions (`NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS`), `java.util.logging` (`NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING`), and Joda-Time (`NO_CLASSES_SHOULD_USE_JODATIME`).

### 2. `factory-parent` (`com.lcdev25.factory:factory-parent`)

A shared Maven parent POM inheriting from `org.springframework.boot:spring-boot-starter-parent` (`4.2.0`) with Java 25 (`<java.version>25</java.version>`), providing:

- **Test Dependencies**: `com.lcdev25.factory:archunit-rules` and `org.springframework.boot:spring-boot-starter-test` in `test` scope.
- **Code Formatting (`spotless-maven-plugin` 3.12.0)**: Runs `spotless:check` during the build using `palantirJavaFormat`, `removeUnusedImports`, `trimTrailingWhitespace`, and `endWithNewline`.
- **Test Coverage Gate (`jacoco-maven-plugin` 0.8.15)**: Prepares the JaCoCo agent, generates the coverage report during `verify`, and enforces a minimum bundle instruction coverage ratio of `0.90` (`90%`, configurable via `<jacoco.minimum.coverage>`).

### 3. Reusable GitHub Actions Workflows (`.github/workflows/`)

- **`java-ci.yml`**: Reusable `workflow_call` workflow (optional `java-version` input, default `"25"`) that sets up Temurin JDK with Maven caching and runs `mvn --batch-mode verify`.
- **`publish-standards.yml`**: Runs on pushes of `v*` tags, sets the Maven project version and `archunit-rules.version` property to the tag name (without the `v` prefix), and deploys both artifacts to GitHub Packages (`https://maven.pkg.github.com/lcdev25/factory-standards`).

---

## Prerequisites

- **Java 25** (e.g., Eclipse Temurin 25)
- **Apache Maven**

---

## How to Build

Run the full verification lifecycle (compile, Spotless format check, test, package, and verify) from the repository root:

```bash
mvn --batch-mode verify
```

To build and install `archunit-rules` and `factory-parent` into your local Maven repository (`~/.m2`) for local testing in downstream services:

```bash
mvn install
```

### Formatting with Spotless

If `spotless:check` fails during a build, apply formatting automatically:

```bash
mvn spotless:apply
```

To format only the `archunit-rules` module (also configured as the default VS Code build task in `.vscode/tasks.json`):

```bash
mvn -pl archunit-rules spotless:apply
```

---

## Releasing

Publishing is automated via [`.github/workflows/publish-standards.yml`](.github/workflows/publish-standards.yml). Push a version tag prefixed with `v` to set the release version and deploy to GitHub Packages:

```bash
git tag v1.0.0
git push origin v1.0.0
```

---

## Using in a Downstream Service

1. Configure the GitHub Packages repository (`https://maven.pkg.github.com/lcdev25/factory-standards`) in your Maven configuration and inherit from `factory-parent`:

   ```xml
   <parent>
       <groupId>com.lcdev25.factory</groupId>
       <artifactId>factory-parent</artifactId>
       <version>1.0.0</version>
       <relativePath />
   </parent>
   ```

2. Add an ArchUnit test in your service invoking `BaselineArchitectureRules.assertAll`:

   ```java
   import com.lcdev25.factory.archunit.BaselineArchitectureRules;
   import com.tngtech.archunit.core.importer.ClassFileImporter;
   import org.junit.jupiter.api.Test;

   class ArchitectureTest {
       @Test
       void adheresToBaselineArchitecture() {
           var classes = new ClassFileImporter().importPackages("com.example.myservice");
           BaselineArchitectureRules.assertAll("com.example.myservice", classes);
       }
   }
   ```

3. Reference the reusable CI workflow in `.github/workflows/ci.yml`:

   ```yaml
   jobs:
     verify:
       uses: lcdev25/factory-standards/.github/workflows/java-ci.yml@v1.0.0
       permissions:
         contents: read
         packages: read
   ```

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
