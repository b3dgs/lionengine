# Test strategy

**Status: VALIDATED**

## Levels

1. **Unit**: isolated, deterministic logic, no platform.
2. **Contract**: the same suite executed on every implementation of an abstraction.
3. **Integration**: interactions between modules and providers.
4. **Platform**: tests with a real frontend, OS, codec or hardware.
5. **Performance/stability**: reproducible measurements, stress, leaks and duration.
6. **Android/DEX compatibility**: DEX transformation of the relevant artifacts, verification of available APIs and tests on the targeted Android versions ([`android-compatibility.md`](android-compatibility.md)).

## Rules

- Every `REQ-*` requirement is linked to one or more tests, or explicitly declared as not automatically testable ([`traceability.md`](traceability.md)).
- A fixed bug receives a regression test.
- Tests are deterministic: no dependency on wall-clock time, real sleeping, execution order or a random seed that is not fixed. The game loop is tested on a simulated clock (REQ-TEST-001).
- Resource tests use temporary or fake resources.
- Errors and closing are tested, not only the nominal path.
- Headless tests are the reference for engine logic.
- The build and every test run on JDK 21, the minimum, and on any later JDK ([ADR-0393](decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md)). A change is checked locally on JDK 21; a change of the build, of a JVM option or of the LWJGL modules on JDK 25 too.
- From JDK 24 the profile `lwjgl-later-jdk` of the aggregator gives the test JVMs that load LWJGL the options `-Djdk.util.jar.version=21 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` (property `lwjgl.jvmArgs`, empty before JDK 24). The first keeps the JNI bindings of LWJGL, which allocate nothing.

### Tags and profiles

A test that needs a device, a display or the wall clock carries a JUnit tag. The default build leaves these tags out (`excludedGroups` of the aggregator `pom.xml`).

| Tag | What the test needs | Profile that runs it | In the CI |
|---|---|---|---|
| `platform` | a real display: windows, OpenGL, input | `platform-tests`: every default test too | jobs `linux` and `jdk25`, under Xvfb |
| `audio-device` (ADR-0070) | a sound device | `audio-device-tests`: every test but `gamepad-device` | never |
| `gamepad-device` (ADR-0121) | a physical gamepad | `gamepad-device-tests`: every test but `audio-device` | never |
| `benchmark` (ADR-0079) | the wall clock | `benchmark`: the benchmarks only, with their budgets | workflow `benchmark.yml`, not blocking |
| `website-screenshots` (ADR-0350) | a display; writes `website/src/public/shots/` | `website-screenshots`: `WebsiteScreenshotsTest` of `lionengine-examples` only | never |
| `lwjgl` (ADR-0164) | GLFW on the first thread of a Mac; added to `platform` | the profile of the other tag | as the other tag |

- **Display.** A platform test asks through `PlatformRequirement.require(available, reason)` of the `core` test JAR, never with an assumption of its own. Without a display or a window system it is skipped in a build that selects it by hand, and fails under `platform-tests`, which sets `lionengine.platform.required`: a job whose display is broken is red.
- **Device profiles.** `audio-device-tests` and `gamepad-device-tests` run on a desktop with a display and the device; they also run the platform tests and the benchmarks, whose budgets are then reported and not asserted, but not the website screenshots. Never combine the two: each sets `excludedGroups`, the one declared last in `pom.xml`, `gamepad-device-tests`, wins, and the sound tests are left out. Run one after the other.
- **Headless counterparts** run in every build: the suite of an audio backend on its mixer and its thread with a manual output, the gamepad adapter on a fake SDL and on the real SDL3 natives with virtual gamepads (`VirtualGamepad` of the `input-sdl` test JAR).
- **Screenshots of the website**: `xvfb-run -a mvn -B -pl lionengine-examples -am verify -Pwebsite-screenshots` ([`website/AGENTS.md`](../website/AGENTS.md), "Images").

### Tests of windows and pixels

- A test that drives a window with `java.awt.Robot` finds the canvas from what the canvas itself sees, not from `getLocationOnScreen()` alone: without a window manager, AWT may keep reporting `(0, 0)` for a centered window. It waits on what the game sees, each wait bounded, never on `Robot.waitForIdle()`, which may block for seconds in that state.
- A test that asks an open AWT window for another size waits for the surface of that size, the wait bounded, and never reads the surface after one turn of the AWT event thread: under X11 the window can step back to its earlier size for about a millisecond before it takes the new one.
- A frame compared pixel for pixel is read through `RenderBackend.capture` of its renderer, in the render callback after the present (`FrameSource.SURFACE`), never from the screen, from `glReadPixels` or from a recording buffer strategy of a test (ADR-0199). Only `render-awt` and `render-opengl` read pixels themselves; `AwtRenderBackendWindowTest.testCaptureIsShown` alone checks the capture against the frame handed to the buffer strategy, with `FrameRecorder`.
- The renderers are compared within 2 units per channel (`DesktopRendererParityTest`, `DepthRendererParityTest`). A pixel whose center falls on a texel boundary or an edge of an entry may show either side.
- An AWT test that asks for a window larger than the work area of the screen, decorations included, is skipped with both sizes in the reason (`AwtPlatformContractTest`).
- On macOS, AWT and GLFW cannot share a JVM: AWT deadlocks in a JVM started with `-XstartOnFirstThread`, and GLFW hangs once AWT has started there (ADR-0167). A test that compares them carries `@DisabledOnOs(OS.MAC)` with its reason; a test that drives a GLFW window with a robot starts it in its own JVM (`DisplayRobot`, in the test JAR of `platform-lwjgl`) and runs there too (ADR-0572).
- In `examples` and `showcase`, a test that opens a GLFW window also carries the tag `lwjgl`. On macOS the profile `macos-first-thread` of the aggregator runs those tests in a second Surefire execution, `lwjgl-first-thread` (reports in `target/surefire-reports-lwjgl`), whose JVM has `-XstartOnFirstThread`, and the default execution leaves them out; elsewhere that execution is skipped. A GLFW test left untagged is skipped on a Mac. `platform-lwjgl`, `input-glfw` and `launcher-lwjgl` pass the option to their only test JVM, from the same profile.

### Android tests

- A successful Java build does not validate Android compatibility: the `android` job runs lint `NewApi`, D8 and R8 and checks the DEX content. An API that needs core library desugaring is covered by that build and by a test on the minimum Android version.
- The device tests of the shared modules (`android/verification/src/androidTest`) take their cases and expected values from the JVM tests of each module, so a shared behavior is tested on both sides with the same values. Their harness is AndroidX Test with JUnit 4 (ADR-0050).
- The plain-Java parts of `platform-android`, `input-android` and `audio-android` are tested on the JVM by their Gradle unit tests, with JUnit 6 at the version of the aggregator and the contract suites of the test JARs.
- A measure that needs a physical device runs only with an instrumentation argument that no CI build passes, and is skipped otherwise: `-Pandroid.testInstrumentationRunnerArguments.audioLatency=true` for `AndroidAudioLatencyTest` (ADR-0126), `...benchmark=true` for `AndroidStepBenchmarkTest` and `ShowcaseActivityTest.testFrameBenchmark` (ADR-0145).

Tasks, tests and commands: [`android-compatibility.md`](android-compatibility.md), "Android verification job".

## Desktop systems and what the CI runs on each

A desktop system is *supported* when a blocking job of `build.yml` runs the headless build and its tests on it (`REQ-SUPPORT-001`): every one in the gate of `main`, the *full* tier, which follows the merges and runs each day (ADR-0395, [ADR-0602](decisions/0602-a-fast-check-before-the-merge-and-a-gate-after-it.md)); Linux x64 at each change; and before the merge, for a pull request that has not the *fast* tier, the systems of its tier, Windows ARM64, Linux ARM64, Linux x86 and macOS x64 excepted, which run in the gate and in a build started by hand only ([ADR-0530](decisions/0530-one-architecture-in-a-pull-request-and-no-build-made-twice.md), [ADR-0552](decisions/0552-macos-x64-in-the-gate-and-opengl-windows-on-hosted-macs.md)). It is *targeted* while the engine carries what it needs (a JDK 21, the natives) and no job runs there ([ADR-0393](decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md), [ADR-0394](decisions/0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)).

| System | Check of `build.yml` (runner) | Tier | JDK of the job | What the job runs | Platforms a game has | Package (`showcase-desktop.yml`) | State |
|---|---|---|---|---|---|---|---|
| Linux x64 | `linux` (`ubuntu-latest`) | standard | Temurin 21 | `mvn -B verify -Pplatform-tests,ci-editor` under Xvfb with the planned suites, platform tests, Sonar and structural checks | AWT, LWJGL (OpenGL, GPU filters, SDL gamepads) | `linux` | supported, blocking |
| Linux x64 on JDK 25 | `jdk25` (`ubuntu-latest`) | full | Temurin 25 | `mvn -B verify -Pplatform-tests` under Xvfb | as Linux x64 | none | supported, blocking |
| Windows x64 | `desktop (windows-latest)` | standard | Temurin 21 | `mvn -B verify` | AWT, LWJGL | `windows` | supported, blocking |
| Android | `android` (`ubuntu-latest`) | conditional in standard, complete in full | Temurin 21 | compatibility and, for complete, API 26 instrumentation ([`android-compatibility.md`](android-compatibility.md)) | Android | `showcase-android.yml` | supported, blocking |
| iOS | `android` (`ubuntu-latest`) for what needs no Mac; the simulator in `ios.yml` (`macos-26` and `macos-15-intel`), beside `build.yml` | as `android`; `ios.yml` on a branch that changes `ios/`, or by hand | Temurin 21; BellSoft Liberica 21 | the JVM tests of the iOS modules and the check against the class library of RoboVM; the verification application and the examples in the simulator ([`features/ios-frontend.md`](features/ios-frontend.md)) | iOS | none | verified in the simulator, not blocking there |
| Web | `android` (`ubuntu-latest`) | as `android` | Temurin 21 | the JVM tests of the web modules; the verification page in Chrome and Firefox, in WebAssembly and in JavaScript; the showcase games compiled, and started in Chromium by `website.yml` ([`features/web-frontend.md`](features/web-frontend.md)) | browsers | none | supported, blocking |
| macOS ARM64 | `desktop (macos-latest)` | full | BellSoft Liberica 21 (ADR-0513) | `mvn -B verify` | AWT, LWJGL (`mac-run`) | `macos` | supported, blocking; optional when GitHub gives no runner (ADR-0399) |
| Windows x86 (32-bit) | `architectures (windows-x86)` (`windows-latest`, x64) | full | BellSoft Liberica 21, 32-bit, client VM (C1 compiler only) | `mvn -B verify` in 32-bit JVMs with the 32-bit natives | AWT, LWJGL | `windows-x86` | supported, blocking |
| Windows ARM64 | `architectures (windows-arm64)` (`windows-11-arm`) | full, outside pull requests | Temurin 21 | `mvn -B verify` | AWT, LWJGL | `windows-arm64` | supported, blocking; optional when GitHub gives no runner (ADR-0399) |
| Linux ARM64 | `architectures (linux-arm64)` (`ubuntu-24.04-arm`) | full, outside pull requests | BellSoft Liberica 21 (ADR-0513) | `mvn -B verify` | AWT, LWJGL | `linux-arm64` | supported, blocking |
| Linux x86 (32-bit) | `architectures (linux-x86)` (`ubuntu-latest`, x64, with the 32-bit `libc6`, `zlib1g`, `libfontconfig1` and `libfreetype6`) | full, outside pull requests | BellSoft Liberica 21, 32-bit, server VM | `mvn -B verify` in 32-bit JVMs; the tests of the SDL natives skipped by `LwjglNatives.assume()` | AWT only: LWJGL publishes no natives, so no OpenGL platform, no GPU filter and no SDL gamepad | none (`OQ-278`) | supported for the AWT platform, blocking |
| macOS x64 | `architectures (macos-x64)` (`macos-15-intel`) | full, outside pull requests | BellSoft Liberica 21 | `mvn -B verify` | AWT, LWJGL (`mac-run`) | `macos-x64` | supported, blocking; optional when GitHub gives no runner (ADR-0552) |
| Linux ARM32 | none: GitHub hosts no 32-bit ARM runner | none | BellSoft Liberica 21 exists | nothing | AWT, LWJGL (natives present, never run) | none | targeted, not tested (`OQ-278`) |

- The tier of a build is chosen by the job `changes` and told by the name of its check `required (fast)`, `required (standard)` or `required (full)`, which passes only when every job of the tier passed ([ADR-0395](decisions/0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md)), but for `desktop (macos-latest)`, `architectures (windows-arm64)` and `architectures (macos-x64)` when GitHub gives them no runner ([ADR-0399](decisions/0399-a-full-build-job-without-a-runner-is-optional.md), ADR-0552). The [plan](#test-selection-and-ci-timings) applies the full rules of [`../.github/full-build-paths.txt`](../.github/full-build-paths.txt); `python3 -I scripts/build-tier.py < files` tells the tier of a list of changed files, with `--fast` the plan of the pull request of an agent, and `--check` that every pattern still matches a file. A defect that only a system the pull request did not build shows is found by the gate of `main` ([`change-process.md`](change-process.md)).
- Linux x86 is claimed for the AWT platform only. A test that loads the real natives of LWJGL calls `LwjglNatives.assume()` (test JAR of `input-sdl`) first: it is skipped where LWJGL ships no natives for the system, which is Linux x86 alone, read from the class path and checked by `LwjglNativesTest` on every system (`SdlGamepadsNativeTest`, and `testHeadless` of `GamepadDesktopTest` and `GamepadLwjglTest`). Its job runs a 32-bit JVM on 64-bit Linux: a 32-bit Linux installation is not tested. That JVM is the server VM (C2 compiler), unlike the 32-bit Windows one.
- The platform tests (tag `platform`: windows, OpenGL, input) run on Linux x64 only. On the other systems the claim covers the headless build: every module compiles and the full tier runs all default tests, including the native codecs and SDL natives.
- BellSoft Liberica is the JDK of the 32-bit systems because no other distribution has a 32-bit JDK 21, and none has a later one for Windows x86 ([ADR-0393](decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md)). The Windows x86 job runs it on 64-bit Windows: a 32-bit Windows installation is not tested.
- The 32-bit Windows JVM is the client VM, which compiles with C1 only and removes no allocation by escape analysis: its job is where an allocation test fails for an object the C2 compiler hides on the other systems ([ADR-0394](decisions/0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)). The same shows locally on a 64-bit JDK with `JAVA_TOOL_OPTIONS=-XX:TieredStopAtLevel=1`. Its heap is 256 MB by default, and no test JVM sets another size. A test keeps no memory per round of a measure, whose number of rounds depends on the machine. `RecordingBackend` keeps every frame for its life, so a test that plays minutes of a game bounds them with `RecordingBackend.keepLastFrames(1)` ([ADR-0396](decisions/0396-bounded-frame-history-of-the-recording-backend.md)). `JAVA_TOOL_OPTIONS=-Xmx256m` shows such a test on any JDK, as `NoClassDefFoundError: ... ExceptionUtils` or `OutOfMemoryError` in the test JVM. It has no option of the C2 compiler: the modules that turn escape analysis off (`platform-lwjgl`, `input-sdl`, `render-awt`) put `-XX:+IgnoreUnrecognizedVMOptions` before `-XX:-DoEscapeAnalysis`.

## Test selection and CI timings

The plan of a build ([ADR-0397](decisions/0397-ci-test-selection-and-build-timings.md)) says how much work a standard build does; the required checks stay the same. The `changes` job compares immutable commits, including deletions and both sides of renames. A pull request uses the merge base. A branch push uses the full pushed range. The highest applicable level wins. A missing range or unknown path selects full. A failed planner blocks the build. A build of `main` is the gate, with every suite.

The pull request of an agent has the plan of the *fast* tier ([ADR-0602](decisions/0602-a-fast-check-before-the-merge-and-a-gate-after-it.md)), whatever the rollout stage below: on Linux, the suites of the changed modules and of their transitive consumers, the suites every plan keeps, and the suites of the games it touches; Android `compile` (lint, D8, R8, the iOS checks and the web pages, without a browser and an emulator) when it touches `android/`, `ios/` or `web/`, omitted otherwise. The table is the plan of the standard tier.

| Change | Standard desktop tests | Android |
|---|---|---|
| Private test, or a check, a generator, a tool, a workflow other than `build.yml` or an issue template ([ADR-0526](decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) | Owning suite, test JAR consumers and integration checks | Omit if unused by Android |
| JVM test inputs such as `test-support` | Affected modules and consumers | Compatibility |
| One or more isolated games | Changed games, shared checks, all launcher smoke tests and editor round trips | Complete for shipped code and assets |
| Common game data or uncertain isolation | Every game | Complete for shipped inputs |
| Engine sources | Changed modules and transitive consumers, including contracts and affected games | Complete for shared production code |
| Android instrumentation tests alone as a full trigger | Standard tests for the rest of the change | Complete |

The plan reads the Maven graph and Gradle copy rules. Gradle copies some example and game sources and assets even though Maven marks those projects desktop-only. Device test inputs need complete verification. [Compatibility](android-compatibility.md) includes lint, JVM tests, D8, R8, APK assembly and the Android API index. Complete adds the API 26 emulator. Every planned job and Android step is blocking.

Both standard desktop jobs compile all sources, including tests. Keep examples, editing and editor suites, the AWT renderer (ADR-0253), shared game checks and platform probes in their existing profiles. Linux keeps the structural checks, all data validation and the Sonar gate when available. `scripts/ci-maven.py` supplies exact Surefire exclusions for ordinary suites and checks fresh reports against the plan. Empty modules, missing expected test classes or ignored exclusions fail the job. A class can still use JUnit assumptions. New game folders or detected cross-game references restore all game tests.

### Rollout and rollback

The repository variable `CI_SCOPE` sets the stage. An unset variable means `observe`. Unknown values select full. The plan summary shows both active work and any narrower candidate. Each Maven report compares the candidate exclusions with fresh Surefire results and lists failures the candidate would have missed. A partial build can only report on classes that ran.

| Stage | Change from the previous stage |
|---|---|
| `observe` | Measure with all current jobs and tests |
| `games` | Select isolated game tests |
| `android` | Allow Android omission or compatibility alone |
| `modules` | Select affected module suites |
| `all` | Permit only `android/{verification,showcase}/src/androidTest/` to relax its own full trigger |

Reproduce the candidate on the checked-out revision with the same base and head. These commands need Bash, jq and Python 3 on Linux. For a push, append `--push` to the plan command.

```bash
python3 -I scripts/build-tier.py --check
python3 -I scripts/test-ci.py
export CI_PLAN="$(CI_SCOPE=all python3 -I scripts/build-tier.py --plan "$(git rev-parse origin/main)" "$(git rev-parse HEAD)")"
export RUNNER_TEMP="$(mktemp -d)"
xvfb-run -a -s "-screen 0 1280x1024x24 -noreset" python3 -I scripts/ci-maven.py -B -ntp verify -Pplatform-tests,ci-editor
```

Compare complete and selected runs of the same commit on comparable runners and caches, alternating the order. Include Windows. Check failures, new-code coverage, elapsed time to the required result and total runner minutes. Advance one stage after repeatable improvement in one time measure without material regression in the other, successful planned coverage and no known missed failure. Ten minutes for the standard median is a target. If a failure escapes, return to the last safe stage or `observe`, add `full-build` to the affected pull request and add a regression test before restoring the rule. A manual full run, the daily gate, the gate after the merges and the release gate stay independent of these settings.

### Reading a report

- Each Maven job writes a step summary and a `ci-timings-*` artifact. `ci-maven.json` gives the plan, exclusions, runner, Java version, cache hit, Maven reactor times, test counts and slowest classes. Serial goal durations are estimates between log events. The final Sonar scan is separate from the last module. The dependency goal in the three launcher projects includes classpath preparation. Parallel Android install times overlap. Failed builds can leave partial data.
- After `required`, the advisory `timing` job writes `ci-trend.json` with job and step times, including data validation, Gradle and the emulator. Queue time runs to the first job start. Elapsed time runs to the required result. Runner time sums the build jobs through that result, excluding reporting and merging. The comparison samples up to 30 recent successful runs of the same event, keeping first attempts of the same tier and scope. The p90 needs ten samples. Reruns have no comparison. Engine performance trends stay in `benchmark.yml`.

## Where a feature is tested

The section "Tests" of each [feature page](features/README.md) names the test classes of the feature, and the matrix of [`traceability.md`](traceability.md) those of each requirement. A new test is told there, not here.

What every area does:

- **Unit tests** in the module cover the rules, the limits and each refusal with its message; a definition file, its reference file and each refusal with its file, line and field.
- **Allocation**: every per-step or per-frame path has a test of zero allocation in steady state ("Test tooling" below).
- **Integration**: the headless examples of `lionengine-examples`, run by the game loop on a controllable clock, checked from their render commands on the recording backend of `test-support`; their windows under the tag `platform`.
- **Rates**: movement, camera, collision and input are tested at several step durations, and a seeded algorithm against reference values.
- **Android**: the device tests of `android/verification` with the values of the JVM tests.

### Contract suites

An implementation of one of these contracts binds the suite of the test JAR of the module that owns it (ADR-0045).

| Test JAR | Suites | What binds them |
|---|---|---|
| `core` | `LoopDriverContract`, `SchemaContract` | the game loop and the manual loop of `test-support`; the schema of every definition file |
| `platform-api` | `PlatformContract`, `PointerCaptureContract`, `SystemCursorContract`, `WindowAppearanceContract`, `TextEntryContract`, `ClipboardContract`, `HardwareKeyboardContract`, `SafeAreaContract`, `MulticastLockContract` | the headless, AWT and LWJGL platforms and their fakes, `TextEntryContract` on Android and the web too, `ClipboardContract` on the web too; the last three: the fakes and Android (the multicast lock by a device test that repeats the cases) |
| `render-api` | `RenderBackendContract`, `ZoomBackendContract`, `RotationBackendContract`, `RasterBackendContract`, `LineBackendContract`, `MaterialBackendContract` | `render-awt`, the recording backend (the zoom, the rotation and the materials excepted), `render-opengl` over a fake OpenGL and, as platform tests, on desktop OpenGL |
| `input-api` | `InputDeviceContract`, `WheelDeviceContract` | the device adapters; the wheel by AWT and GLFW |
| `audio-api` | `AudioBackendContract`, `AudioBackendRefusalContract`, `AudioDecoderContract` | every backend and every decoder |
| `resources` | `ResourceProviderContract`, `WritableProviderContract`, `CacheConventionContract` | every provider; the image cache and the short sound cache |
| `graphics` | `ImageDecoderContract` | the PNG, GIF and ImageIO decoders |
| `physics` | `ShapeQueryContract`, `SlopeQueryContract`, `SideQueryContract`, `MarkQueryContract` | the queries of `tilemap` and those of the tests |
| `ecs` | `TraitFactoryContract`, `TraitSchemaContract` | every trait factory |
| `network` | `TransportContract` | the loopback, UDP, stream and conditioned transports |
| `multiplayer` | `TraitCodecContract` | every trait codec |

- **Schema completeness** (REQ-EDIT-002): `SchemaContract` and `TraitSchemaContract` fail when a factory or a reader reads an undeclared parameter, declares one it does not read, or gives a range that does not hold its default.
- **Fake OpenGL**: a suite that needs pixels is reported skipped over the fake binding, which draws none; its rules of the resources still run.
- **Raster on a GPU**: a pixel center exactly between two texels takes either texel; the suite compares the placements at a half pixel only where `isExactBetweenTexels()` holds, and checks that such a pixel shows one texel whole where `isWholeBetweenTexels()` holds.

### Checks across modules

- **Structure** (REQ-CORE-005): the forbidden dependencies and cycles, by `scripts/check-modules.py` and the package rule of the build.
- **Editor**: every definition file and level of `examples` and `showcase` is loaded as an edit document, saved and loaded again by the engine with the same result (REQ-EDIT-003); an editor view and the game scene give the same commands for the same level (REQ-EDIT-006); `editor-swing` runs with `java.awt.headless` in the default build, its windows under the tag `platform` (ADR-0363).

### Running the editor commands (REQ-EDIT-001, REQ-EDIT-010)

The editor commands `schema`, `validate` and `apply` ([`features/editor-command-line.md`](features/editor-command-line.md)) run headless, from a class path that Maven writes during `package` with `-Pci-editor`. The `linux` job of `build.yml` runs `validate` in its step "Data files of examples and showcase", and fails on exit code `1` (an invalid data file) or `2` (a usage or read error). `com.b3dgs.lionengine.examples.ecs.BombEditor` checks `examples`. The engine launcher `com.b3dgs.lionengine.editor.EditorLauncher` checks the showcase folders without a game launcher (`common`, `colonnade`); each showcase game launcher of `showcase-editor` checks its folder (`rally`, `reef`, `meadow`, `nebula`, `hollow`, `bog`, `coast`, `fell`, `ridge`: `NeonRallyEditor`, `PearlPuffEditor`, `FoxHopEditor`, `StarMothEditor`, `GrimHollowEditor`, `BogAndBoneEditor`, `CopperCoastEditor`, `CrimsonFellEditor`, `WindfallRidgeEditor`), one game per launcher run. A folder is walked for `*.json` only: the `*.autotile` rules files are named on the command line (ADR-0341). Example, from the root of the repository:

```bash
mvn -B verify -Pci-editor
examples="lionengine-examples/target/classes:$(cat lionengine-examples/target/classpath.txt)"
engine="lionengine-editor/target/classes:$(cat lionengine-editor/target/classpath.txt)"
games="lionengine-showcase-editor/target/classes:$(cat lionengine-showcase-editor/target/classpath.txt)"
data=lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase
java -cp "$engine" com.b3dgs.lionengine.editor.EditorLauncher schema target/schemas
java -cp "$examples" com.b3dgs.lionengine.examples.ecs.BombEditor validate lionengine-examples/src
java -cp "$engine" com.b3dgs.lionengine.editor.EditorLauncher validate "$data/common" "$data/colonnade"
java -cp "$games" com.b3dgs.lionengine.showcase.editor.GrimHollowEditor validate "$data/hollow" "$data/hollow/levels/hollow.autotile"
java -cp "$games" com.b3dgs.lionengine.showcase.editor.BogAndBoneEditor validate "$data/bog" "$data"/bog/levels/*.autotile
```

`apply <journal> <folder>...` applies an operation journal to the data files under the folders, with the launcher of the game for its own files, as `validate` does; the CI does not run it. Its output and exit codes: [`features/edit-documents.md`](features/edit-documents.md), "Command `apply`" (ADR-0348).

```bash
java -cp "$engine" com.b3dgs.lionengine.editor.EditorLauncher apply changes.journal.json lionengine-showcase/src/main/resources
```

## Feature acceptance criteria

- requirements covered;
- relevant automated tests added;
- existing tests still green;
- no forbidden coupling introduced;
- public API documented;
- errors and limits described;
- minimal example or demonstrator where it helps validation;
- traceability matrix updated (in its sources, `traceability/NNN-<AREA>.txt`).

## Test tooling

- **Fixtures** (ADR-0045): the fakes and abstract contract suites of a module's contracts are in that module's test sources, published as its test JAR. A module depends in test scope only on the test JARs of modules it already depends on, and on `test-support` when `test-support` does not depend on it. The fixture placement table is in ADR-0045.
- **`test-support`** is built on `core`, `runtime`, `platform-api` and `render-api`: the headless platform, the recording render backend, the manually driven loop, and `HeadlessGame`, which wires them for a test of a whole game, `run(n)` giving exactly `n` updates (ADR-0459). A game written for the launchers is tested whole, its options and its factory included, with a `GameLaunch` of `composition` on the headless platform, as `LaunchExampleTest` does (ADR-0487).
- **Frameworks**: JUnit 6 (Jupiter) at the version pinned in the aggregator `pom.xml`, AndroidX Test with JUnit 4 on a device, JaCoCo for the coverage, analyzed by SonarCloud ([`dependencies.md`](dependencies.md)). The coverage target of new code is 80 %.
- **Commands**: [`AGENTS.md`](../AGENTS.md) section 7 and [`implementation-guide.md`](implementation-guide.md).
- **Determinism tests** run the same scenario twice and compare states and iteration orders.

### Allocation tests

They read the per-thread allocation counter of the JVM (`com.sun.management.ThreadMXBean`), in JVM-only test code, and assert zero bytes over many steady-state steps after warm-up (ADR-0030), within a tolerance, usually 1 KiB a round.

- **The measure** is `AllocationMeasure.steadyState(round, tolerance)` of the `core` test JAR, which every module may use in test scope. A test calls it and writes no warm-up of its own: the JVM allocates a little while it compiles the measured code, at a moment that depends on the compilation and on the test order. `CameraAllocationTest` keeps its own copy, and `SdlGamepadsNativeTest` its own rounds, since it reads the counter of the gamepad thread.
- **How it measures**: it warms up until three rounds in a row allocate nothing (at most 20 rounds), because an interpreted round allocates nothing and the compilation that follows may; then it keeps the smallest of up to three measured rounds, stopping at the first under the tolerance. A result at or over the tolerance is not final while the JIT compiler works (ADR-0181): it runs unmeasured rounds until the compilation time of the JVM has not moved for 200 ms, then measures again, for 30 s at most over the call. Code that allocates in each step allocates in every round and still fails.
- **The round is repeatable**, and the number of rounds varies. A check of a state at the end of a round is made on values recorded at each step of the round, never on the last step alone. A round measured against a baseline round keeps the objects of the baseline alive (an array), or the compiler removes them and the baseline falls to 0.
- **Escape analysis is no guarantee**: an object that only the C2 compiler removes is an allocation. The test JVMs of `input-sdl`, `platform-lwjgl` and `render-awt` run with `-XX:-DoEscapeAnalysis` (ADR-0206, ADR-0208, ADR-0300); the `benchmark` profile of `render-awt` keeps it, to time Java2D as a game runs it. A test that measures such a path is seen failing on the faulty code before it is trusted.
- **Sines** (ADR-0292): on the JDK `StrictMath.sin` and `cos` may allocate 32 bytes per call, depending on what the process computed before the caller was compiled. The engine calls `EighthTurn` or `Angles`. A test that proves that code computing a sine allocates nothing calls `LargeAngles.compute()` of the `core` test JAR first, and holds that single test in its class. It proves nothing in another order; the rule of `scripts/check-modules.py` that refuses `StrictMath.sin`, `cos`, `tan` and `pow` in engine code holds in any order (ADR-0294).
- **Not a steady state**: the bytes per instance, the bytes to build a world, the bounded memory of a whole stream and the decoding of a sound keep a method of their own.
- **The JDK's own allocation**: from two or three senders in turn, a `DatagramChannel` of the desktop JDK creates one address per datagram. `TransportAllocationTest` allows 256 bytes per datagram there, and 1 KiB a round from one sender.

### Benchmarks

- They use the harness of the project, `StepHarness` of the `ecs` test JAR: warm-up, then the median, 90th and 99th percentiles, maximum and mean of the measured steps. No timing library is a dependency (ADR-0030, ADR-0079).
- A blocking build asserts the allocation and the operation counts (`BenchmarkAllocationTest`, `BenchmarkScalingTest`, `TileMapRenderTest`), never a time. Only the `benchmark` profile asserts a time budget: it sets `lionengine.benchmark.budget`.
- `mvn -B -pl lionengine-traits,lionengine-tilemap,lionengine-dynamics,lionengine-multiplayer,lionengine-scenery -am verify -Pbenchmark` runs those of the shared modules.
- `mvn -B -pl lionengine-render-awt -am verify -Pbenchmark -Djacoco.skip=true` runs those of the AWT renderer, whose budgets compare a Java loop with the loops of Java2D: they are asserted only without the probes of the coverage agent (ADR-0247).
- The workflow `benchmark.yml` (ADR-0269) runs both on the desktop reference, the standard Linux runner (ADR-0034), after a merge that changes a module it measures or one of its dependencies (`python3 -I scripts/build-tier.py --benchmark BASE HEAD` tells, ADR-0530), and by hand, never on a pull request. It blocks nothing. The reports are in its job summary and its artifact `benchmark-reports`.
- `LevelStreamingBenchmarkTest` (`examples`) and `StepBenchmarkTest` of the game `bog` (`showcase`) are run by hand, with the same profile on their module.

## Looking at a game

For a visual change to a showcase game, inspect the result in addition to running tests. Record a baseline before editing. Repeat the same sequence after rebuilding, using a separate output directory. For example, from the repository root with a desktop JDK, Xvfb, xdotool and ImageMagick:

```bash
mvn -B -pl lionengine-showcase -am verify
shots=$(mktemp -d)
scripts/screenshot-game.sh meadow "$shots/play.png" shot:"$shots/menu.png" key:Return wait:4 down:Right wait:1 up:Right
```

Open both images and check `$shots/play.png.log`. In Fox Hop the first image should show the menu and the second the game with the fox, terrain and HUD. Report what you saw. For another game, use its alias or fully qualified main class and its controls. The [script](../scripts/screenshot-game.sh) accepts `wait:`, `key:`, `down:`, `up:`, `click:X,Y` and `shot:FILE.png`. It focuses the window on a 1280 by 800 display and clicks its bottom-right pixel so it receives keys without a window manager.

The script uses the current modules' `target/classes` and the external dependencies in `lionengine-showcase/target/classpath.txt`. It writes this list with Maven when it is missing, and again when a `pom.xml` of the repository is newer than it; the variable `MVN` names another Maven command. On a fresh checkout, install the reactor with `mvn -B install` first so Maven can resolve sibling modules. The script fails when the game ends before its window or before the first screenshot, and when a screenshot cannot be written. Set `JAVA_HOME` to the desktop JDK if the system Java is headless.

This sequence exercises OpenGL, or AWT where the game log says OpenGL is not available. For AWT use the [desktop launch instructions](../README.md) with `-Dexec.args=--awt` on a display. For automated comparisons after installing the reactor, run the window and example suites on Linux:

```bash
xvfb-run -a -s '-screen 0 1280x1024x24 -noreset' mvn -B -pl lionengine-platform-awt,lionengine-platform-lwjgl,lionengine-examples -Pplatform-tests -Dgroups=platform test
```

`-noreset` keeps the display available between GLFW windows. Confirm that `LwjglRenderWindowTest` and `DesktopRendererParityTest` ran. Screenshots taken at different times can differ even with the same keys. For motion, inspect several frames or record with `ffmpeg -f x11grab`. Software rendering and silent playback do not measure physical GPU performance or sound quality. Android needs its own device checks.

## Measured budgets

A budget is set per platform tier and measured, not guessed (REQ-PERF-001). A value of this section is an order of magnitude: the speed of a machine varies between runs, so values are compared within one run, and the trend job gives those of the present code. "Runner" is the standard Linux runner of the trend job, "container" a cloud container of 4 processors.

### Tiers

| Tier | Reference | Budget | Measured |
|---|---|---|---|
| Desktop | the trend-job runner (standard Linux) | median step at most 1 ms for 1,000 objects × 4 traits (REQ-ECS-009), asserted by `StepBenchmarkTest` | median 29 µs; 10,000 objects: 354 µs. On a PC of the owner (Windows 11), from the request of a sound to its first sample (`JavaSoundLatencyTest`, target 50 ms): median 43 ms, 42 to 44 ms |
| Android | a physical mid-range phone of about 2017 to 2018, API 26 to 28, ARM64, 3 GB of RAM, run by the owner (ADR-0117, ADR-0162) | frame at most 16.6 ms (REQ-PERF-002), asserted by `AndroidStepBenchmarkTest` (`android/verification`) and `ShowcaseActivityTest.testFrameBenchmark` (`android/showcase`) with `-Pandroid.testInstrumentationRunnerArguments.benchmark=true` | not measured on this phone: the owner copies the log report (tag `lionengine`) here (ADR-0145). On a newer one (Galaxy S20 FE of 2021, API 33, screen at 120 Hz): step of 1,000 objects × 4 traits median 322 µs, 10,000 objects 3.3 ms; the frames of the nine showcase games median 7.7 to 10.2 ms, p99 at most 12.2 ms, single frames up to 28 ms; audio, from the request to the speaker, median 60 ms, 55 to 62 ms |

### Memory

- Bytes per instance on HotSpot with its default layout, asserted as upper bounds by `TraitMemoryTest` and `DepthTest`: `Transformable` 64, `Movable` 40, `Gravity` 32, `Lifetime` 24, `Collidable` 72, `Jumpable` 72, `Depth` 48.
- A world of 1,000 objects × 4 traits with its five systems allocates about 680 kB to build and populate (tables, storages, pools, queries and their growth), reported by `StepBenchmarkTest`.
- Not checked by a test: a connection of the network preallocates about 42 KB, a session about 79 KB; a depth layer holds about 94 bytes per object of capacity, 13 more for an object fed from a world.

### Benchmarks with a budget

Asserted by the `benchmark` profile. The figures of the AWT renderer are the medians of the best round, on the container but where the runner is named.

| Benchmark | Scene | Budget | Measured |
|---|---|---|---|
| `DepthLayerBenchmarkTest` (REQ-DEPTH-002) | a depth layer of 2,000 objects, all drawn | median at most 0.5 ms | 0.08 to 0.36 ms, the most when every depth changes at each frame (container) |
| `AwtScaledBenchmarkTest` (REQ-DEPTH-005) | 200 sprites of 48 × 96 pixels scaled in depth, frame of 640 × 360 | at most 2 ms by the loop | 1.1 ms against 2.0 ms through Java2D (runner) |
| `AwtUnscaledBenchmarkTest` (ADR-0300) | the same sprites at their own size | no slower than Java2D, untinted | 0.8 ms against 0.9 ms; 1.3 ms against 2.2 ms with half of them tinted and faded (container) |
| `AwtRotatedBenchmarkTest` (ADR-0302) | the same sprites, each turned by its own angle | no slower than Java2D, untinted | 3.7 to 4.0 ms against 4.4 ms; 4.4 ms against 5.3 ms with half of them tinted and faded (container) |
| `AwtRasterBenchmarkTest` (REQ-RASTER-005) | a layer of 16-pixel tiles with a raster, at 320 × 256 and 640 × 360 | the cost of the layer without raster, a miss beyond 20 % | 0.15 ms and 0.4 ms, a ratio of about 1 |
| `AwtLinesBenchmarkTest` (REQ-FLOOR-003) | a plane of 96 rows at 640 × 360 pixels | at most 0.2 ms, and the cost of the image drawn unscaled by Java2D, a miss beyond 20 % | 0.06 to 0.09 ms |
| the same class (REQ-RASTER-005, ADR-0280) | a line scroll over the frame | one row move and one edge fill per shifted line, plus one copy of the viewport when lines show other lines, a miss beyond 20 % | 0.02 ms; 0.05 to 0.07 ms with source rows |

The budgets of the OpenGL renderer are counts, asserted in every build by `GlLineCallsTest` and `GlLinesTest`: one draw call for a plane whose strips fit a batch, at most 440 strips for the plane of the budget, no texture uploaded after the first frame. No time is measured on a GPU.

### Benchmarks without a budget

No document states a budget for these: they are reported only.

| Benchmark | Scene | Median measured |
|---|---|---|
| `StepBenchmarkTest`, collision scene | bouncing squares of 0.5 m, 4 m² per object, cells of 2 m | 1,000 objects: 63 µs; 10,000: 845 µs (runner) |
| `StepBenchmarkTest`, tile scene | squares walking and hopping on tiles under gravity, with the push-out and the object detection | 1,000 objects: 0.18 ms; 10,000: 2.4 ms (runner) |
| `FlockBenchmarkTest` | a flock steered by its neighbours, moved and collided | through a `NeighbourGrid` of 2.5 m cells: 0.3 ms for 200 objects, 2 ms for 1,000; over a grid of one cell, 6 to 7 ms for 1,000 (container) |
| `DynamicsBenchmarkTest` | a pile of 1,000 rigid bodies at rest | 2.2 ms with the sleeping off, 1.1 ms with it on (runner) |
| `TileMapRenderBenchmarkTest` | 320 × 240 pixels of 16-pixel tiles | 4 µs on a map of 100 × 100, 5 µs on 1,000 × 1,000 (container) |
| `TileMapAutoTileBenchmarkTest`, `TileMapOverviewBenchmarkTest` | a whole map of 256 × 256 cells auto-tiled; the update of its overview | see the report of the trend job |
| `ClientStepBenchmarkTest` (ADR-0474) | the step of a client world of 50, 200 and 500 objects that all move | see the report of the trend job, `client-step.md` |

### Times that the build does not measure

Taken by a probe on the container, without a budget:

- **Paths** (REQ-PATH-002 to REQ-PATH-005), on a grid of 256 × 256 cells with costs from 1 to 4 and a fifth of walls: a search from corner to corner about 15 ms, over an open grid about 0.1 ms; a search toward the cells beside a building at the opposite corner about 10 ms, the same in all when it is done in parts, with calls of about 0.2 ms for a budget of 1,000 cells; a cost field from four buildings about 10 ms with four moves and 14 ms with eight; the 40 destinations nearest a cell 2 to 3.5 µs.
- **Capture** (REQ-FE-004): a capture of a surface of 1920 × 1080 pixels on desktop OpenGL, software rendering, about 8 ms, 10 ms with the CRT.
- **AWT CRT** at 1920 × 1080 pixels: about 24 ms a frame.
