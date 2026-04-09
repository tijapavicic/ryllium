# AGENTS.md — Ryllium

## Project Overview

`ryllium` is a Java 17 Maven project (`com.example:ryllium:1.0-SNAPSHOT`). The codebase is at an early scaffold stage with no source files yet committed.

## Build System

**Maven** is the sole build tool. There is no Maven wrapper jar in `.mvn/` — use the system `mvn` binary directly.

```bash
mvn compile          # compile src/main/java
mvn test             # compile and run tests in src/test/java
mvn package          # produce target/ryllium-1.0-SNAPSHOT.jar
mvn clean            # wipe target/
```

## Source Layout

```
src/
  main/
    java/            # production code — root package: com.example.ryllium
    resources/       # non-Java assets (configs, static files, etc.)
  test/
    java/            # test code mirrors main package structure
```

All new production classes must live under `com.example.ryllium` (matching `groupId` + `artifactId`).

## Key Configuration

- **Java version**: 17 (JDK: Temurin 17, as declared in `.idea/misc.xml` and `pom.xml` `<maven.compiler.source/target>`)
- **pom.xml** is the single source of truth for dependencies and plugins — no multi-module setup exists yet.
- Encoding: UTF-8 (`project.build.sourceEncoding`)

## IDE & Tooling

- Primary IDE: **IntelliJ IDEA** (`.idea/` tracked for `misc.xml`, `vcs.xml`; `*.iml`, `libraries/`, `modules.xml` are gitignored).
- VCS: **Git** (single `master` branch; no commits yet).
- `.gitignore` excludes `target/`, `.idea/libraries/`, `*.iml`, `.kotlin`, and standard Eclipse/NetBeans/VS Code artefacts.

## Adding Dependencies

Add `<dependency>` blocks inside a `<dependencies>` section in `pom.xml`. There are no dependencies declared yet — the project has a bare `<properties>` block only.

## Conventions to Follow

- Match test class names to their production counterpart with a `Test` suffix (e.g., `FooService` → `FooServiceTest`).
- Keep test sources under the mirrored package path in `src/test/java/com/example/ryllium/`.
- Do not commit IDE-generated files beyond those already tracked (`.idea/misc.xml`, `.idea/vcs.xml`).

