# ADR-0393 — Java 21 for the whole engine, built and tested on JDK 21, and its desktop systems

- Status: ACCEPTED
- Date: 2026-12-13
- Decision makers: project owner (decision of 2026-12-13: the whole engine targets Java 21 and is built and tested on JDK 21; the target systems; any JDK vendor for 64-bit, the best available one for 32-bit); agent, for the details marked "(agent)", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-TECH-001`, `REQ-TECH-006`, `REQ-SUPPORT-001`
- Open questions resolved: none; opens `OQ-278`
- Supersedes / superseded by: supersedes [ADR-0001](0001-technical-baseline-and-conventions.md) (the Java 25 baseline), [ADR-0044](0044-java-21-shared-level-and-api-21-constraints.md) decision 1 in part (the desktop-only modules at Java 25, the build on JDK 25), [ADR-0012](0012-platform-and-build-baseline.md) and [ADR-0024](0024-determinism-performance-budgets-and-desktop-support.md) decision 3 in part (JDK 25 of the build and of the desktop platforms), [ADR-0121](0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md) decisions 1 and 2 in part and [ADR-0124](0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md) decisions 1, 4 and 13 in part (the systems of the natives, the Java 25 class files, the JVM options), [ADR-0164](0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md) decision 1 in part (the property `lwjgl.jvmArgs`), [ADR-0206](0206-sdl-gamepad-thread-calls-without-lwjgl-segment.md) decisions 1 to 3 and [ADR-0208](0208-lwjgl-frame-calls-without-binding-segment.md) decisions 1 to 3 (the downcall handles), [ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) decision 2 in part (JDK 25 and the JVM options of the packages); completes [ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md) (the runtime bundled is an OpenJDK 21 build)

## Context

The engine compiled its shared modules for Java 21, the level Android accepts ([ADR-0044](0044-java-21-shared-level-and-api-21-constraints.md)), and its 13 desktop-only modules for Java 25, on a JDK 25 that also ran every test and was linked into the desktop packages ([ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md)).

The owner wants the games to run on 32-bit Windows. OpenJDK deprecated the Windows 32-bit x86 port in JDK 21 (JEP 449) and removed it in JDK 24 (JEP 479), then removed the 32-bit x86 port of every system in JDK 25 (JEP 503). Java 21 is therefore the last long-term-support version with a 32-bit Windows runtime. A game compiled for Java 25 cannot start on it.

Facts checked on 2026-12-13 (the download services of the vendors and Maven Central):

- **BellSoft Liberica JDK 21** (21.0.13) is published for Windows x86 32-bit, Linux x86 32-bit and Linux ARM 32-bit (hard float), beside every 64-bit system (Linux x64 and ARM64, macOS x64 and ARM64, Windows x64 and ARM64). Liberica JDK 25 has no 32-bit x86 build. Its license is GPL-2.0-only with the Classpath Exception, as every OpenJDK build. The owner states that BellSoft supports version 21 until March 2032; this batch did not check that date again.
- **Eclipse Temurin 21** is published for Linux x64 and ARM64 (and ppc64le, riscv64, s390x), macOS x64 and ARM64, Windows x64 and ARM64. It has no 32-bit build.
- **Azul Zulu** could not be checked from the container of this batch (its download service is not reachable there). Whether it also offers 32-bit builds of JDK 21 is not known here.
- **LWJGL 3.4.3** publishes natives of `lwjgl`, `lwjgl-glfw`, `lwjgl-opengl` and `lwjgl-sdl` for Linux x64, ARM64 and ARM32, macOS x64 and ARM64, Windows x64, ARM64 and x86 (and FreeBSD, Linux ppc64le and riscv64). It publishes **none for Linux x86**.
- The native codecs of the engine (`com.b3dgs:sc68` 3.0.0-SNAPSHOT, `adplug` and `adlmidi` 2.0.0-SNAPSHOT) are Java 21 class files and publish, since 2026-12-13, the natives `natives-linux`, `natives-linux-arm64`, `natives-linux-arm32`, `natives-linux-x86`, `natives-macos`, `natives-windows`, `natives-windows-arm64` and `natives-windows-x86` (read in the metadata of the Sonatype Central snapshot repository).

What the move to Java 21 meets in the code, found by compiling and running every module on JDK 21:

- unnamed variables (`catch (final X _)`, Java 22) in 15 classes;
- statements before `super(...)` in three constructors (Java 25);
- `public static void main()` without a parameter in 46 examples: it compiles for Java 21, but the launcher of a JDK 21 refuses it ("Main method not found"), the launch without `String[]` being final only in Java 25;
- `java.lang.foreign` in `GlfwFrameCalls` and `LwjglSdl` ([ADR-0208](0208-lwjgl-frame-calls-without-binding-segment.md), [ADR-0206](0206-sdl-gamepad-thread-calls-without-lwjgl-segment.md)), a preview API in Java 21;
- `File.getCanonicalPath()` in the file providers of `resources-file` (`FileRoot.isUnderRoot`), which refuse a file that resolves outside their root through a symbolic link: on Windows the canonical path resolves no symbolic link before Java 24, so on a Java 21 runtime such a link was read as a file of the root (found by the Windows job of the pull request, the build on JDK 25 having hidden it);
- the JVM options `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` of the LWJGL tests and packages ([ADR-0164](0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md)): a JDK 21 does not know the second one and stops ("Unrecognized option", the JVM is not created).

The LWJGL JAR is a multi-release JAR: its classes of `META-INF/versions/25` (the foreign function backend that [ADR-0206](0206-sdl-gamepad-thread-calls-without-lwjgl-segment.md) and [ADR-0208](0208-lwjgl-frame-calls-without-binding-segment.md) worked around) are loaded only from a JDK 25. On a JDK 21 the base classes run: each binding call is a JNI method, which allocates nothing, and the memory backend needs no option.

## Decision

1. **Java 21 everywhere (owner).** Every module of the engine is compiled with `--release 21`: the shared modules as before, and the 13 desktop-only modules (`platform-awt`, `platform-lwjgl`, `render-awt`, `input-awt`, `input-glfw`, `input-sdl`, `graphics-imageio`, `audio-javasound`, `editor`, `editor-swing`, `examples`, `showcase`, `showcase-editor`), which lose their `jdk.version` 25. No Java 22 to 25 language feature, class file or API is used in any module. A game written with the engine targets Java 21 too.
2. **Built and tested on JDK 21 (owner; the exact range by the agent).** The enforcer rule of the aggregator accepts JDK 21 only (property `build-jdk.range`, `[21,22)`). The owner asked for a build on JDK 21; the agent closes the range above it, because a later JDK would run the tests on another runtime than the one of the packages (LWJGL would select its Java 25 backend, and the allocation tests would measure it). Opening the range again is a one-line change. `.github/actions/setup-build` installs Temurin 21 for every workflow.
3. **Desktop-only marker (agent).** The level no longer tells the desktop-only modules apart, so their POM sets the property `desktop.only` to `true`. `android/settings.gradle.kts` (the shared modules of the Android build) and `scripts/check-modules.py` (rule 7) read it where they read `jdk.version` before. The list of modules is unchanged, and so is the Android build ([ADR-0044](0044-java-21-shared-level-and-api-21-constraints.md) decisions 2 to 6 stay).
4. **The code (agent).** The catch parameters are named, `super(...)` is the first statement again, and every example has `public static void main(String[] args)`. `LwjglGlfw` and `LwjglSdl` call the LWJGL bindings directly: `GlfwFrameCalls` and the downcall handles of `LwjglSdl` are removed, with their 64-bit pointer checks. The file providers of `resources-file` compare real paths: the real path of the file, or of its nearest existing parent, read from the file system (`Path.toRealPath`, which follows the links of every system, Android API 26 included), must be under the real path of the root; a link without target is refused. No code of the engine decides a containment from a canonical path. The allocation tests (`LwjglFrameAllocationTest`, `SdlGamepadsNativeTest`) and the test JVM without escape analysis (`-XX:-DoEscapeAnalysis`) of `platform-lwjgl` and `input-sdl` are kept: they now prove that the bindings allocate nothing on the runtime of the engine.
5. **No JVM option for LWJGL (agent).** The property `lwjgl.jvmArgs` is removed, and neither the tests, the launch scripts nor the packages pass `--enable-native-access` or `--sun-misc-unsafe-memory-access`. The property `lwjgl.firstThread` and the profile `macos-first-thread` stay (`-XstartOnFirstThread`, [ADR-0164](0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md) decisions 2 and 3). A game run on a later JDK is outside what the engine tests: LWJGL then uses its foreign function backend, the JDK prints its warnings, and a binding call allocates where C2 does not remove it.
6. **Target systems (owner) and their JDK (owner for 64-bit, agent for 32-bit).**

   | System | JDK 21 | LWJGL platform and SDL gamepads | AWT platform | Native codecs | State after this ADR |
   |---|---|---|---|---|---|
   | Linux x64 | Temurin | yes | yes | yes | supported: CI job `linux`, headless and platform tests; packaged |
   | Windows x64 | Temurin | yes | yes | yes | supported: CI job `desktop (windows-latest)`; packaged |
   | macOS ARM64 | Temurin | natives present, unverified (`OQ-190`) | yes | yes | supported as before: CI job `desktop (macos-latest)`; packaged |
   | macOS x64 | Temurin | natives present, unverified | yes | yes | as before: no CI job |
   | Windows x86 (32-bit, required) | Liberica | natives added by this ADR | yes | yes | targeted: CI job and package in the follow-up |
   | Windows ARM64 (wanted) | Temurin | natives present | yes | yes | targeted: CI job and package in the follow-up |
   | Linux ARM64 (wanted) | Temurin | natives present | yes | yes | targeted: CI job and package in the follow-up |
   | Linux ARM32 (wanted) | Liberica | natives added by this ADR | yes | yes | targeted, no hosted runner (`OQ-278`) |
   | Linux x86 (32-bit, if possible) | Liberica | **no**: LWJGL has no natives | yes | yes | possible on the AWT platform only (`OQ-278`) |

   Liberica JDK 21 is the 32-bit JDK: it is the only vendor this batch could verify with builds for the three 32-bit systems, it is an unmodified OpenJDK build under the license [ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 2 already accepts for a bundled runtime, and `actions/setup-java` installs it (`distribution: liberica`, `architecture: x86`). Temurin stays the 64-bit JDK. A system is *supported* only once CI runs the headless tests on it ([ADR-0024](0024-determinism-performance-budgets-and-desktop-support.md) decision 3, `REQ-SUPPORT-001`); until then it is *targeted*.
7. **LWJGL natives (agent).** `platform-lwjgl` and `input-sdl` add the classifiers `natives-windows-x86` and `natives-linux-arm32` to the six they had, at runtime scope. A game on Linux x86 has the AWT platform (`platform-awt`, `render-awt`, `input-awt`, `audio-javasound`), without the OpenGL platform, its GPU filters and the SDL gamepads.
8. **Native codecs (agent).** The modules `audio-codec-sc68`, `audio-codec-adplug` and `audio-codec-adlmidi` (test scope) and `examples` (runtime scope) add the classifiers `natives-linux-arm32`, `natives-linux-x86`, `natives-windows-arm64` and `natives-windows-x86` of their codec to the four they had: the eight systems of the table, Linux x86 included, since the codecs need no LWJGL. The showcase games use the OGG decoder only (pure Java).
9. **Packages (agent).** `scripts/package-showcase.sh` links the runtime of the JDK 21 that runs it and makes the package of the architecture of that JDK: a 32-bit Liberica JDK on a 64-bit Windows runner makes the Windows x86 package. It keeps the LWJGL natives of that system and architecture only, and leaves the OpenGL launcher out where LWJGL has no natives. The launchers pass no JVM option but `-XstartOnFirstThread` on macOS. The systems `windows-x86`, `windows-arm64` and `linux-arm64` of the workflow `showcase-desktop.yml` are added in the follow-up, with their runners.
10. **CI (agent).** The jobs of `build.yml` keep their names and their systems and run on JDK 21 through `setup-build`. The jobs of Windows x86 (`windows-latest` with the 32-bit Liberica JDK), Windows ARM64 (`windows-11-arm`) and Linux ARM64 (`ubuntu-24.04-arm`) are a follow-up pull request: each new required check must be added to the merge workflows in the same change, and a first run on each system may find tests to adapt.
11. **Android (owner: unchanged).** The Android modules were at Java 21 already. The Gradle build of `android/` now runs on the JDK 21 of `setup-build`, the one that builds the Maven artifacts it reads.

## Options considered

### A: Java 21 for every module, built and tested on JDK 21 (chosen by the owner)

One level, one runtime, the one that exists for 32-bit Windows. The tests run on the runtime the packages carry. Cost: the Java 22 to 25 conveniences are given up (unnamed variables, flexible constructors, the short `main`), and the build JDK is older than the one installed by default on a recent machine.

### B: keep Java 25 for the desktop-only modules, and a Java 21 variant of them for 32-bit

Two builds of 13 modules, two sets of tests, two LWJGL backends. Refused: twice the verification for no feature a game needs.

### C: Java 21 class files, built and tested on JDK 25

Smallest change, but nothing would run the tests on the runtime of the packages, and a Java 25 launch convention or JVM option would pass the build and fail at the player's. Refused by the owner's decision to build and test on JDK 21.

### D: an own foreign function path kept behind a version check

`java.lang.foreign` is a preview API in Java 21: it cannot be compiled without `--enable-preview`, which ties the class files to one JDK version. Not needed either, the JNI bindings of LWJGL allocating nothing on JDK 21.

## Consequences

- Positive consequences: the games and the editor run on a 32-bit Windows runtime, and on every system a JDK 21 exists for; the tests run on the runtime the packages carry; the two foreign function work-arounds and their JVM options disappear; one Java level for shared and desktop code.
- Costs / constraints: no Java 22 to 25 construct in any module; a machine whose default JDK is later must select a JDK 21 for the build (the enforcer says so); a game launched on a later JDK is not what the engine tests; the measures of [`../testing.md`](../testing.md) dated before 2026-12-13 were taken on JDK 25 and are taken again when a batch touches them.
- Impact on modules and APIs: no public engine API changes. The examples change their `main` signature (compiled examples of the API index, `REQ-DOC-001`). `GlfwFrameCalls` (package-private) is removed. Build properties: `desktop.only` added, `build-jdk.minimum` replaced by `build-jdk.range`, `lwjgl.jvmArgs` removed.
- Impact on tests and documentation (including Android/DEX compatibility): every test runs on JDK 21; `REQ-TECH-001`, `REQ-TECH-006` and `REQ-SUPPORT-001`, their traceability rows, [`../dependencies.md`](../dependencies.md) (JDK rows, Liberica, natives), [`../android-compatibility.md`](../android-compatibility.md) (the marker of the shared modules, the commands on JDK 21), [`../testing.md`](../testing.md), the build table of `AGENTS.md`, the feature pages and the skills are updated; the tutorial website states JDK 21. The Android build and its lists are unchanged.
- Observed on a 32-bit JVM (the batch, 2026-12-13: Liberica JDK 21.0.13 for Linux x86 on the Linux x64 container, `mvn -B verify --fail-at-end`, not a CI job): 42 of the 50 modules pass with their tests, the allocation and memory tests included (`TraitMemoryTest`), and the three native codecs pass with their `natives-linux-x86`. `input-sdl` fails `SdlGamepadsNativeTest`, which loads the SDL natives LWJGL does not publish for Linux x86; `editor-swing` failed for a 32-bit font library missing in that container; `examples`, `showcase` and `showcase-editor` were not run, since they depend on those modules.
- Not proven by this ADR: the engine on Windows x86, Windows ARM64, Linux ARM64 and Linux ARM32 (no CI job yet); the LWJGL platform and the SDL gamepads on a 32-bit system; the packages of those systems; the LWJGL platform on macOS (`OQ-190`, as before); Azul Zulu as a 32-bit alternative.

## Validation

Owner decision of 2026-12-13, given to the agent with the request to implement it; ACCEPTED on that date. The details marked "(agent)" are reviewed in the pull request of this ADR. Checked on JDK 21 (OpenJDK 21, Linux x64) in the batch: the commands and their results are in the pull request.
