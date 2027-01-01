# Implementation guide

**Status: VALIDATED — practical rules for writing engine code that passes the quality gates of the build: the `b3dgs-parent` checkstyle configuration, the compiler and Javadoc settings, the package and module rules, a Sonar analysis with the organization's `b3dgs` quality profile, and the Android/DEX and performance constraints. [`conventions.md`](conventions.md) stays the owner of the conventions; this page tells how to meet them in code.**

Read this page before writing Java in the engine. Every rule below is enforced by the build or by the Sonar analysis; a batch is not done until all of them pass on the whole reactor.

## 1. Before you write code

1. Read [`../AGENTS.md`](../AGENTS.md), your batch's page in [`features/`](features/README.md), and the row of your module in [`architecture/interfaces.md`](architecture/interfaces.md).
2. Find the contracts you implement or use: the types that cross modules are compiled in `core`, `runtime`, `resources`, `render-api` and `platform-api`. Implement them, do not redeclare them. A signature that must change is changed in your pull request, together with its users and the catalog (ADR-0049).
3. Reference files that pass every gate, to copy the style from:
   - interface with thread rules: `lionengine-core/src/main/java/com/b3dgs/lionengine/Inbox.java`;
   - role-named callback: `lionengine-runtime/src/main/java/com/b3dgs/lionengine/runtime/UpdateCallback.java`;
   - value type (record with validation): `lionengine-resources/src/main/java/com/b3dgs/lionengine/resources/ResourceKey.java`;
   - value type with an explicit canonical constructor (defensive copy): `lionengine-platform-api/src/main/java/com/b3dgs/lionengine/platform/DisplayRequest.java`;
   - final class with constants, private static helpers and getters: `lionengine-core/src/main/java/com/b3dgs/lionengine/DefinitionException.java`;
   - parameterized unit test: `lionengine-resources/src/test/java/com/b3dgs/lionengine/resources/ResourceKeyTest.java`;
   - allocation test with the per-thread counter: `testDisabledLevelAllocatesNothing` in `lionengine-core/src/test/java/com/b3dgs/lionengine/LogTest.java`;
   - factory reading a `Configuration`, with a factory check through `createError`: `lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/core/DefinitionExample.java`;
   - example with its test run by the build: `DefinitionExampleTest` next to it in `lionengine-examples/src/test/java`;
   - abstract contract suite in a test JAR, bound in another module: `LoopDriverContract` in `lionengine-core/src/test/java`, bound by `GameLoopContractTest` in `lionengine-runtime/src/test/java` (test-scope `test-jar` dependency in `lionengine-runtime/pom.xml`);
   - test fixture published in a test JAR: `ControllableClock`, `RecordingScene` (runtime), `FakeWorkerPool`, `InboxSpy`, `ManualLoopDriver` (core), `FakeResourceProvider` (resources);
   - contract suite taking the content to hold, bound by each implementation in its own module: `ResourceProviderContract` (resources test JAR), bound by `FileProviderTest` (`@TempDir`), and through `WritableProviderContract`, which extends it, by `MemoryProviderTest` and `FileStorageProviderTest`;
   - contract suite with hooks that inject events and run frames: `PlatformContract` (platform-api test JAR), bound by `HeadlessPlatformTest` in `test-support`; `RenderBackendContract` (render-api test JAR), bound by `RecordingBackendTest`;
   - hot-path data structure without allocation: `CommandBuffer` (parallel primitive arrays, chained setters on the last entry, sort into preallocated arrays) and its allocation test;
   - headless test of a game, the structure a game copies: `HeadlessGameTest` in `lionengine-examples/src/test/java`.

## 2. Commands

JDK 21 or later and Maven 3.9 (JDK 21 is the minimum and the runtime the 32-bit games ship with; the CI builds on it and runs the tests again on JDK 25, [ADR-0393](decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md)). From the repository root:

| Goal | Command |
|---|---|
| Local verification and structural checks | `mvn -B verify`, then `python3 -I scripts/check-modules.py`, `python3 -I scripts/check-api-index.py`, `python3 -I scripts/check-provenance.py`, `python3 -I scripts/check-docs.py`, `python3 -I scripts/check-website.py` |
| One module and what it needs | `mvn -B -pl lionengine-<module> -am verify` |
| With the platform tests (tag `platform`: real windows, need a display), as the Linux CI jobs run them | `mvn -B verify -Pplatform-tests`; on Linux without a display, `xvfb-run -a mvn -B verify -Pplatform-tests` |
| With the tests that need a sound device too (tag `audio-device`, ADR-0070): a desktop with a display and a sound device, never CI | `mvn -B verify -Paudio-device-tests` |
| With the tests that need a physical gamepad too (tag `gamepad-device`, ADR-0121): a desktop with a display and a gamepad plugged in, never CI | `mvn -B verify -Pgamepad-device-tests` |
| The benchmarks only (tag `benchmark`) with their time budgets asserted, as the non-blocking trend job runs them (ADR-0079) | `mvn -B -pl lionengine-traits,lionengine-tilemap,lionengine-dynamics,lionengine-multiplayer,lionengine-scenery -am verify -Pbenchmark` |
| Tests of one module | `mvn -B -pl lionengine-<module> -am test` |
| Checkstyle only (fast) | `mvn -B validate` |
| Android/DEX: lint `NewApi` on the shared sources, JVM tests of the Android modules, D8 and R8 builds of the installed modules, the test APKs, the Android examples and the Android showcase (Android SDK needed, `ANDROID_HOME` set) | `mvn -B install`, then the Gradle tasks and the API index check of [`android-compatibility.md`](android-compatibility.md), "Android verification job", line "Commands" (the one place that lists them) |
| CI scope and timings ([ADR-0397](decisions/0397-ci-test-selection-and-build-timings.md)) | `python3 -I scripts/build-tier.py --check` and `python3 -I scripts/test-ci.py` on Linux with Bash and jq. See [testing.md](testing.md#test-selection-and-ci-timings) for the rollout and rollback. |
| Android/DEX: the device tests and Java feature probes on an API 26 emulator or device (CI job `android`) | in `android/`: `./gradlew :verification:connectedDebugAndroidTest :showcase:connectedDebugAndroidTest` |
| Sonar analysis (needs the owner's token in the environment variable `SONAR_TOKEN`, which the scanner reads; never `-Dsonar.token`, which the process list shows) | `mvn -B verify -Psonar -Dsonar.host.url=https://sonarcloud.io -Dsonar.organization=b3dgs -Dsonar.projectKey=b3dgs_lionengine` |
| Sonar check before the first push (token from `SONAR_TOKEN`, or injected by the agent proxy of a cloud session) | `python3 -I scripts/check-sonar.py` (`--keep` leaves its SonarCloud analysis branch): runs `mvn -B verify` with the analysis of the current commit on the branch `precheck/<git branch>` and refuses to start while git reports an uncommitted file, prints the open issues that `main` does not have (same rule, file and message) as `rule file:line message` and exits `1` if any remain |
| Coverage of a module as HTML and CSV, after its tests ran (`mvn -B verify` writes `target/site/jacoco/jacoco.xml` only) | `mvn -B org.jacoco:jacoco-maven-plugin:report -pl lionengine-<module>`: `lionengine-<module>/target/site/jacoco/index.html` and `jacoco.csv` |
| Sonar results of a pull request (no token) | `curl -s "https://sonarcloud.io/api/issues/search?componentKeys=b3dgs_lionengine&pullRequest=<number>&resolved=false"`; quality gate: `api/qualitygates/project_status?projectKey=b3dgs_lionengine&pullRequest=<number>` |

Never pass `-Dcheckstyle.skip`, `-DskipTests`, `-Dmaven.javadoc.skip` or `-o` to make a change pass. (The `android` job of the CI installs the modules with `-DskipTests -Dcheckstyle.skip=true -Dmaven.javadoc.skip=true` only because the `linux` job of the same run runs the tests, checkstyle and the Javadoc on the same commit.) The only allowed `maven.javadoc.skip` is the property of a module that has no public type yet; the batch that adds its first public type removes it.

## 3. Checkstyle (b3dgs-buildtools 3.0.0-SNAPSHOT, checkstyle 14.1.0)

Runs at `validate` on `src/main/java` and fails on the first error. Tests are not checked by checkstyle, but follow the same style. The rules that matter in practice:

- **Header.** Every Java file starts with the exact GPL header of `checkstyle-header.txt` (years `2013-2026`, three ` * ` lines with a trailing space). Copy it from an existing file.
- **Braces.** `{` on its own line for every block, including classes, methods, `if`, loops, `switch`, lambdas and records; `}` alone on its line, so `else`, `catch` and `finally` start a new line.
- **Layout.** At most 120 columns; 4 spaces, no tab; a wrapped line starts with the operator (`+`, `&&`) and ends with the comma; one blank line between members (fields may stay grouped); no trailing comment after code on the same line.
- **Javadoc layout.** `/**` stands alone on its line and the text starts on the next one; every line starts with an aligned `*` followed by a space; block tags (`@param`, ...) start their line and are preceded by an empty ` *` line; Javadoc only where it documents a declaration (never inside a method body).
- **Javadoc style.** The first sentence (the summary) ends with a period. Paragraphs are a blank ` *` line, then `<p>` alone on its line, the text, `</p>`. Every `@param`, `@return` and `@throws` has a description. Tag order is `@param`, `@return`, `@see`, `@since`, `@throws`. A wrapped tag description is indented by at least four spaces. Checkstyle validates Javadoc that exists; missing Javadoc on public and protected members is caught by doclint (section 4). Private members are documented too, as in every reference file.
- **Numbers and strings.** Only `-255`, `-1`, `0`, `1`, `2`, `100`, `255` may appear as literals; any other number is a named constant, which is also required for every default value (`conventions.md`). A string literal may appear only once per file: use a constant for a repeated message. Character literals are not counted.
- **Size and complexity.** Per method: at most 2 `return` statements (1 for `void`), cyclomatic complexity 10, NPath 200, 30 statements, 50 NCSS, 150 lines, at most 3 boolean operators in one expression, at most one nested `if`, one nested loop and one nested `try`. Per class: at most 7 instantiated types (data abstraction coupling), 25 referenced types (fan-out), 100 methods, 2000 lines; anonymous classes at most 20 lines. Split into private methods or small package-private classes before reaching a limit.
- **Declarations.** Every class declares a constructor. A class with only private constructors is `final`, and a utility class hides its constructor. Fields are private (package and protected are allowed) and never initialized to their default value (`= 0`, `= null`, `= false`). A local variable that is not reassigned is `final`, and a `catch` parameter is `final`. Parameters are never reassigned. Nested types come after the methods. One top-level type per file.
- **Types and imports.** Declare `Map`, `Set` and `List`, not `HashMap`, `HashSet` or `TreeMap` (illegal in declarations). No static import in main code, no star import. Import groups `java`, `javax`, `org`, `android`, `com`, separated by a blank line and sorted.
- **Forbidden constructs.** Catching `Exception`, `RuntimeException`, `Throwable` or `Error`; declaring `throws RuntimeException`; `System.out.print`; `TODO:` comments (open an issue instead); `clone`; finalizers; mutable exceptions (exception fields are `final`); escaped Unicode characters; abbreviations of more than four capitals in a name (`readPng`, not `readPNG`); a `main` method (examples suppress it with the comment below); a `switch` without `default`, or with fall-through.
- **Suppression** is exceptional and always justified in the pull request: `// CHECKSTYLE IGNORE LINE: CheckName` on its own line affects that line and the next; `// CHECKSTYLE OFF: CheckName` and `// CHECKSTYLE ON: CheckName` frame a block. Never suppress a complexity limit: split the code.

## 4. Compiler, Javadoc, package rule and modules

- **Compiler:** `-Xlint:all -Werror`, so every warning fails the build. In practice:
  - exceptions declare no `serialVersionUID` (Sonar S4926) and are annotated `@SuppressWarnings("serial")` for the `serial` lint; their fields stay serializable (see `ResourceException`, which keeps the key path as a string);
  - no raw types or unchecked casts;
  - constructors never call an overridable method and never leak `this` (`this-escape`): prefer `final` classes;
  - no deprecated API.
- **Release level:** every module compiles with `--release 21` (ADR-0044 for the shared modules, [ADR-0393](decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) for the desktop-only ones): no unnamed variable `_`, no statement before `super(...)`, no `main` without `String[]`, no `java.lang.foreign`. The desktop-only modules (`platform-awt`, `platform-lwjgl`, `render-awt`, `input-awt`, `input-glfw`, `input-sdl`, `audio-javasound`, `graphics-imageio`, `launcher-awt`, `launcher-lwjgl`, `launcher-desktop`, `editor`, `editor-swing`, `showcase-editor`, and `examples` and `showcase`) set the property `desktop.only` to `true` in their POM (so does `bom`, which holds no code), which keeps them out of the Android build and keeps shared code from depending on them (`audio-codec-ogg` is shared, ADR-0126).
- **Javadoc:** doclint `all`, failing on any warning, on public and protected members. Every public type, method, constructor, field, enum constant and record component (`@param` in the record comment) is documented; explicit record constructors too. `@since 11.0.0` goes on each public type.
- **Package rule** (`radial-encapsulation-maven-plugin`, ADR-0015, ADR-0037): inside a module a package may use itself and its ancestors only. A type used by several sub-packages lives in their common ancestor, usually the module's root package. Package names must not be string prefixes of each other (`load` next to `loader`). No module creates a sub-package named like another module's root. One exemption, in `lionengine-showcase`: the classes that wire a game whose application is split into packages by subject (those of `fell.app`) are left out of the rule by the `excludes` of the plugin, its subject packages still checked ([ADR-0504](decisions/0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md)).
- **Module rows:** `scripts/check-modules.py` enforces [`architecture/modules.md`](architecture/modules.md): main dependencies within the row; the same for the `build.gradle.kts` of the Android modules under `android/` (read as text); no shared module on a desktop-only one (a POM that sets `desktop.only`); test scope only on the test JARs of modules already depended on, and on `test-support` when it does not depend on you (ADR-0045); no dependency of the group `org.lwjgl` in `launcher-awt` nor in what it reaches without `input-sdl`, so that a game in the AWT window may leave LWJGL out (ADR-0542); and, on the sources, no `StrictMath.sin`, `cos`, `tan` or `pow` in the main code of an engine module (section 7, ADR-0294). The fakes and abstract contract suites of your module's contracts go in its `src/test/java`, published as its test JAR.

## 5. Sonar (`b3dgs` quality profile, SonarCloud project `b3dgs_lionengine`)

The CI runs the analysis in the build of the `linux` job of `build.yml` when the `SONAR_TOKEN` secret is available (profile `sonar`, whose scanner runs in the `verify` phase), and a quality gate that fails is a warning of that job, never its failure. The `b3dgs` profile of the organization is stricter than "Sonar way". A pull request of the standard or full tier is analyzed on its changed files, compared with `main`; the fast one of an agent is not ([ADR-0602](decisions/0602-a-fast-check-before-the-merge-and-a-gate-after-it.md)), so the local check below is its only analysis before the merge, and what it leaves is reported by the gate of `main` in the issue `Sonar quality gate failed on main`, to fix in the next pull request. `main`, the main branch of the SonarCloud project (ADR-0398), is analyzed by each gate, which follows the merges; any other branch built by hand is short-lived: SonarCloud reports its issues only on the lines its commits changed since their merge base with `main`, never on an uncommitted line. Target for every batch:
- the default quality gate on new code: coverage of at least 80 %, duplicated lines at most 3 %, no new bug or vulnerability, maintainability, reliability and security ratings A, hotspots reviewed;
- no new issue of any severity.

Before the first push of a pull request, commit, run the structural checks, then `python3 -I scripts/check-sonar.py`, whose build runs every gate and test of `mvn -B verify` (do not run both; without a token, run `mvn -B verify`). Fix every issue it prints in the commit (amend it: nothing is pushed yet) and run it again until it prints none: every push of the pull request starts the CI again, and Sonar fixes should never need a second push. SonarCloud computes "new code only" for real pull requests, so the script runs a branch analysis of the current commit (branch `precheck/<git branch>`, the scanner on the JDK of `JAVA_HOME`, no JRE provisioning) and compares its open issues with those of `main`, the line ignored; then it deletes its analysis branch (unless `--keep`; a token that may not delete leaves it, SonarCloud purges inactive branches). It refuses to start while git reports an uncommitted file, staged or not: SonarCloud reports the issues of that short-lived branch only on the lines of its commits, so an uncommitted change would pass unchecked. It needs the hosts `api.sonarcloud.io` and `scanner.sonarcloud.io` and a token: `SONAR_TOKEN`, or in a cloud session the network secret of the environment, injected by the proxy. The script gives the token to the scanner in the environment variable `SONAR_TOKEN`, never on the command line, so neither the process list nor the message of a failed build shows it. It does not replace the quality gate of the CI `linux` job, which also checks the coverage of new code: check that in `target/site/jacoco` (at least 80 % on the new classes; the report command is in section 2).

Rules that most often fire on engine code:

| Rule | What to do |
|---|---|
| S1192 duplicated literals, S1214 constants in interfaces | Constants in the implementing class or a final holder class, never in an interface |
| S3776 cognitive complexity above 15, S107 more than 7 parameters | Split the method; group parameters in a value type (outside hot paths) |
| S1609 single-method interface | Annotate role-named callbacks with `@FunctionalInterface` |
| S112, S1166, S2139, S108 | Throw specific exceptions, never swallow one, keep the cause, never leave a `catch` empty |
| S2142 | On `InterruptedException`, restore the interrupt flag (`Thread.currentThread().interrupt()`) before leaving |
| S2095, S2093 | Close streams with try-with-resources; the owner of a stream is documented (`conventions.md`) |
| S2384, S2386 | Copy mutable collections and arrays given or returned, or document the sharing explicitly when it is the contract (`TextureStore`, ADR-0047) and justify it in the pull request |
| S9395 implicit `long` to `double` conversion | Cast explicitly, arguments of `assertEquals(double, double, double)` included |
| S6213 restricted identifier, S7158 `length() > 0` | Never name a method `record`, `var` or `yield`; test emptiness with `isEmpty()` where the API level allows it, otherwise avoid the check (a separator field) |
| S2972 inner class over 40 lines of code | Split it (one role per class) or make it a top-level class |
| S1948, S2057, S4926 | Exceptions: serializable fields, no `serialVersionUID`, `@SuppressWarnings("serial")` (S2057 does not apply to exceptions) |
| S1711 standard functional interface redefined | Ignored for the whole project in `pom.xml`: shared modules declare their own callback interfaces because `java.util.function` is banned from shared public APIs (ADR-0037) |
| S1312 logger not `private static final LOG` | Ignored for the whole project in `pom.xml`: a `Log` is an instance passed explicitly or held by the platform object, never static (ADR-0031) |
| S4032 package holding only `package-info.java` | Ignored for the whole project in `pom.xml`: every module declares its root package before it has types ([`features/build-skeleton.md`](features/build-skeleton.md)) |
| S3423 POM element order, S103 lines over 120 characters | Keep the order of the aggregator `pom.xml`: `modules`, `scm`, `properties`, `dependencies`, `repositories`, `build`; wrap long lines in POMs too |
| S7637 action not pinned (workflows) | Pin every third-party action to a full commit SHA, with the version in a comment |
| S3077, S2886 | Shared mutable state: atomics or immutable values; only the documented thread-safe entry points (inbox, loop control) are concurrent |
| S1172, S1068, S1144, S1854 | No unused parameters, fields, private methods or dead stores. A callback parameter an implementation does not need is documented as such |
| S1186 | An intentionally empty method contains a comment saying why |
| Tests: S2699, S5778, S5785, S5786, S5976, S3415, S2187 | Every test asserts; one call inside `assertThrows`; `assertTrue`/`assertFalse` for booleans; test classes and methods package-private; parameterized tests instead of copies; expected value first; no test class without tests |

## 6. Android/DEX constraints (shared modules)

Shared code is everything except the desktop-only modules of section 4 (their POM sets `desktop.only`). It must dex and run on API 26, the Android minimum (ADR-0162, ADR-0044, [`android-compatibility.md`](android-compatibility.md)):
- **Forbidden** (failure observed in the build or on the emulator of the minimum API; alternatives in [`android-compatibility.md`](android-compatibility.md)):
  - qualified enum constants in a pattern `switch` over a sealed interface, virtual threads (the build fails);
  - `String.lines()`, `HexFormat`, sequenced-collection methods (`getFirst`, `addFirst`, `reversed`, ... on a `List` or a `LinkedHashSet`), `CharSequence.isEmpty()` (also on a `StringBuilder`), `String.formatted`, `InputStream.readAllBytes`, `Collectors.teeing`;
  - `Cleaner`.
- **Not verified, so not used:** `VarHandle`, and anything newer than API 26 that is not in the verified list. When a task needs one, use the basic alternative (a hand-written loop, `java.io`) and say so in the pull request; the Android job then shows whether it works (lint `NewApi`, emulator tests), and a new probe in `android/verification` records it.
- **Verified:** lambdas, `var`, switch expressions, text blocks, records, sealed classes, pattern matching for `switch` and `instanceof`, default, static and private interface methods, `List.of`, `Map.of`, `Set.of`, `List.copyOf`, `Set.copyOf`, `Map.copyOf`, `String.isBlank`, `strip`, `repeat`, `Math.clamp`, `java.util.zip`, `java.nio.file` and `SplittableRandom`.
- **Never** in shared public APIs or hot paths: `java.util.function`, `Optional`, streams, `java.time` (ADR-0037). No reflection, `ServiceLoader` or class scanning (ADR-0020). No `java.desktop` type outside the desktop-only modules.

## 7. Performance (per-step and per-frame paths)

Android's runtime has no escape analysis and a stop-the-world collector on old devices, so these rules are strict (ADR-0019, ADR-0030):
- No allocation in steady state: preallocate in constructors or at load time, reuse instances (inbox events, command entries, query buffers), grow capacity only at documented points (flush, between frames).
- Indexed loops over arrays or `List` with `get(i)`; no enhanced `for` over collections (it allocates an iterator), no streams.
- No boxing: primitive fields, arrays and own primitive collections; no `Map<Long, ...>` on a hot path. No varargs (they allocate an array). No capturing lambda created per call: keep callbacks in fields.
- No `Arrays.copyOf` nor `copyOfRange` of an array of an interface in engine code: it fails in the WebAssembly of a game that implements the interface nowhere ([`features/web-frontend.md`](features/web-frontend.md)). Create the array, then `System.arraycopy`; `scripts/check-modules.py` checks it.
- No `StrictMath.sin`, `cos` or `tan` in engine code, even on a small angle: on the JDK each may allocate 32 bytes per call, depending on what the process computed before (ADR-0292), and no allocation test catches it in every order of the build. No `StrictMath.pow` either: it allocates 96 bytes per call there, but for a few special exponents. `scripts/check-modules.py` refuses the call, the method reference and the static import of the four in the main sources of every module but `examples` and `showcase` (ADR-0294); the other methods of `StrictMath` allocate nothing. Call `Angles.sin` or `cos` (`core`) with the angle in degrees, or `EighthTurn` with an angle in radians already within an eighth of a turn: the bits of `StrictMath` on that range, no array. `Math.sin` is not an alternative where the result must be the same on every platform (`REQ-DET-003`); it allocates nothing on the JVM of the build, which replaces it by an intrinsic, and as `StrictMath` does without it (ADR-0294).
- No allocation left to the C2 compiler: an object that only escape analysis removes is an allocation, on Android and on the 32-bit Windows runtime, whose JVM is the client VM (C1 only). Known case: `StringBuilder.appendCodePoint` makes a `char[2]` for a code point outside the Basic Multilingual Plane; append its two surrogates instead ([ADR-0394](decisions/0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)). The job `architectures (windows-x86)` runs every allocation test on that JVM, in the full tier of the build only ([ADR-0395](decisions/0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md)): a pull request that changes a per-step or per-frame path outside the listed modules carries the label `full-build`, or the daily gate finds the allocation after the merge; locally, `JAVA_TOOL_OPTIONS=-XX:TieredStopAtLevel=1 mvn -B -pl lionengine-<module> -am verify` runs them on a 64-bit JDK that compiles with C1 only.
- `enum.values()` clones its array: cache it in a static final field.
- No string building, formatting or concatenation on a hot path; logging is guarded by `isEnabled` with constant messages (ADR-0031).
- Exceptions only for contract violations, never for control flow.
- `double` for world quantities and `float` only at the render boundary (ADR-0014). Integer arithmetic where results must be identical on every platform (random source, shake noise).
- No `HashMap` iteration or identity hash where the order is observable (ADR-0030).
- Prove it: allocation tests with the JVM per-thread allocation counter (test code only), and the benchmark harness of `testing.md`; a hot-path change without a measurement is not accepted.
- Threads: everything runs on the runtime thread unless its Javadoc says otherwise. Only the inbox (`post`), the loop control requests and worker tasks cross threads; no `synchronized` on a per-step path.

## 8. Maintainability

- One responsibility per class, package-private by default, `final` unless designed for extension. Interfaces only for contracts with several implementations; no `I` prefix and no `Impl` suffix.
- Value types are records or final immutable classes, validated at construction (`IllegalArgumentException`, also for a `null` argument, with a message naming the value; `Checks` of `core` for the usual ones, ADR-0482). Wrong-state calls throw `IllegalStateException`.
- `null` only where the Javadoc says so (expected absence plus a `has...` check); never `Optional`.
- No static mutable state and no singleton; everything is wired explicitly by the application or `composition`.
- Units in names when the type does not carry them (`stepSeconds`, `widthPixels`); defaults as named constants with their unit in the Javadoc.
- Every class has its unit test in the same package under `src/test/java`; a contract has an abstract suite in its module's test JAR, bound by each implementation.
- No code without a requirement: a behavior not written in the feature page is an engine change request, not a guess (`AGENTS.md`, section 2).

## 9. Definition of done for a code batch

- [ ] `mvn -B verify`, run by `scripts/check-sonar.py` or alone without a token, and the five structural checks pass on the whole reactor; no skip flag.
- [ ] No new Sonar issue; coverage of new code at least 80 % (JaCoCo report in `target/site/jacoco`).
- [ ] Complete Javadoc; `maven.javadoc.skip` removed from the module if it now has a public type.
- [ ] Allocation test for every per-step or per-frame path the batch adds.
- [ ] Android constraints of section 6 respected; anything unverified reported in the pull request.
- [ ] Example and API-index entry when the batch makes a contract usable; `interfaces.md` updated when a seam changes; traceability test column filled; [`engine-features.md`](engine-features.md) updated when a capability changes; the rules, the state and the "Not done" section of the feature page updated in the present tense, without a dated entry ([`documentation.md`](documentation.md), "The end of a task"), and `python3 -I scripts/generate-docs.py` run.
