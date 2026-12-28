# Build skeleton

The multi-module Maven build, its Android companion in Gradle, and the structural checks that every module passes.

- State: Available
- Modules: all, `android/`
- Requirements: `REQ-TECH-001`, `REQ-TECH-002`, `REQ-TECH-006`, `REQ-TECH-007`, `REQ-CORE-003`, `REQ-CORE-005`, `REQ-DOC-001`, `REQ-DOC-004` to `REQ-DOC-007`, `REQ-SUPPORT-001`
- Decision records (the reasons, opened by number): ADR-0012, ADR-0015, ADR-0032, ADR-0037, ADR-0042, ADR-0044, ADR-0045, ADR-0048, ADR-0050, ADR-0051, ADR-0162, ADR-0234, ADR-0393, ADR-0394, ADR-0395, ADR-0399

## What it does

- Builds, tests and documents every module with one version and one command.
- Refuses a dependency, a package or an API that breaks a rule of the architecture, before any review.
- Proves that the shared modules run on Android.

The commands are in [`AGENTS.md`](../../AGENTS.md), section 7; those of Android in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Rules

### A module

- The folder `lionengine-<module>`, listed in the aggregator `pom.xml`: group `com.b3dgs.lionengine`, one version for all.
- Its dependencies are within its row of [`modules.md`](../architecture/modules.md). Its root package is that of ADR-0037, with a `package-info.java`, and `radial.base-package` names it: a package never uses a sibling.
- Every module publishes a test JAR (ADR-0045). A test-scope dependency targets a module it already depends on, or `test-support` when `test-support` does not depend on it.
- A module whose POM sets `desktop.only` to `true` stays out of the Android build; a shared module never depends on it.

### The Maven build

- Parent `b3dgs-parent` 3.0.0-SNAPSHOT, from the snapshot repository of Sonatype Central (ADR-0051, ADR-0234). JDK 21 or later is enforced; every module compiles for Java 21.
- `-Xlint:all -Werror`; Javadoc with doclint `all`, a warning failing the build; Checkstyle; JaCoCo.
- JUnit 6, pinned in the aggregator. The tests tagged `platform`, `audio-device`, `gamepad-device`, `benchmark` and `website-screenshots` run with their profile only.

### The Android build

- `android/` reads the shared modules from the aggregator: every one that is not `desktop.only`, but `test-support`.
- The core library desugaring is on; what it does not cover above API 26 is an error, never suppressed.
- `api-lint` compiles their sources for the lint, `NewApi` being an error; `verification` runs D8 and R8 on the Maven artifacts, checks the content of its APKs and holds the device tests, JUnit 4 on an API 26 emulator.

### The checks

- `scripts/check-modules.py`: the rows of `modules.md`, the direction of the test dependencies, shared against desktop only, the list of versions of `bom`, LWJGL brought to `launcher-awt` by `input-sdl` alone, and no `StrictMath.sin`, `cos`, `tan` or `pow` in an engine module.
- `scripts/check-api-index.py`, `scripts/check-provenance.py`, `scripts/check-docs.py`, `scripts/check-website.py`.
- The jobs of the CI and what blocks a merge: [`AGENTS.md`](../../AGENTS.md), section 6.

## Editor impact

None: the build has no data file. `mvn -B verify` builds and tests the editor modules with the others.

## Tests

The build is its own test: a module that breaks a rule fails `mvn -B verify` or the check that owns the rule.

## Not done

- A release on Maven Central: the parent and the bindings `com.b3dgs:sc68`, `adplug` and `adlmidi` are snapshots ([`dependencies.md`](../dependencies.md)).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 10
-->
