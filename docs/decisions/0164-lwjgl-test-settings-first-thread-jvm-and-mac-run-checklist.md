# ADR-0164 — LWJGL test settings in the aggregator, a first-thread JVM for the LWJGL tests of `examples` and `showcase`, and the Mac run checklist

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (answer of 2026-12-03, "do all recommended", to the review of the open questions that need a Mac: the Mac run checklist in `roadmap.md`, the robot tests at the scale of the window, point 2 of `OQ-198` prepared before the run); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-SUPPORT-001`, `REQ-IN-002`, `REQ-DISPLAY-009`
- Open questions resolved: `OQ-198` (point 2; point 1 was resolved by [ADR-0163](0163-whole-file-reads-bindings-loader-and-review-dependency-answers.md))
- Supersedes / superseded by: supersedes, in part, [ADR-0163](0163-whole-file-reads-bindings-loader-and-review-dependency-answers.md) decision 2 (its last paragraph: point 2 of `OQ-198` done in the pull request of the Mac run, the native list in the aggregator) and [ADR-0124](0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md) decision 13 (its last sentence: the LWJGL tests of `examples` skipped where GLFW cannot start)

## Context

Four open questions wait for a Mac: `OQ-174` (the unit of the AWT and GLFW display modes on a scaled screen), `OQ-189` (physical gamepads beside AWT), `OQ-190` (`LwjglPlatform` and `input-glfw`) and point 2 of `OQ-198` (the LWJGL test settings, done with the run on a Mac by ADR-0163). A review of these questions against the code (2026-12-03) found:

- The LWJGL JVM options were copied in five POMs (`platform-lwjgl`, `input-glfw`, `input-sdl`, `examples`, `showcase`) and the profile that adds `-XstartOnFirstThread` on macOS in two (`platform-lwjgl`, `input-glfw`).
- `examples` and `showcase` open GLFW windows in their platform tests but never pass `-XstartOnFirstThread`: on a Mac those tests abort ("GLFW cannot start here", for example `MovingRectangleLwjglTest`), so they are skipped, not failed as finding A5 of the review said. They share their JVM with AWT tests, and whether AWT works in a JVM started with `-XstartOnFirstThread` on macOS is not known.
- The native lists cannot move to the aggregator as written in ADR-0163: a dependency declared in the parent is inherited by every module, `dependencyManagement` shares versions only (already the property `lwjgl.version`), and a shared list needs an artifact of its own.
- Two robot tests assume a window at the scale 1: `LwjglInputWindowTest` expected the cursor at as many device pixels as the robot moved screen coordinates, and `GlfwInputWindowTest` a pointer move of as many logical pixels. On a Retina screen both would fail for a reason of the test, not of the engine.
- The runs on a Mac were described row by row, with no single list of what to run, what to record and what follows.

## Decision

1. **One place for the LWJGL test options (`OQ-198` point 2, agent).** The aggregator `pom.xml` holds the property `lwjgl.jvmArgs` (`--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow`, ADR-0121), the property `lwjgl.firstThread` (empty) and the profile `macos-first-thread`, active on the OS family `mac`, which sets it to `-XstartOnFirstThread` (ADR-0124). `platform-lwjgl` and `input-glfw`, whose tests share one JVM with the GLFW window tests, pass both; `input-sdl` passes `lwjgl.jvmArgs` only (SDL needs no first thread).
2. **The native lists stay in `input-sdl` and `platform-lwjgl` (agent).** Moving them would need a new artifact of `pom` packaging for the six classifiers of `lwjgl` that the two modules share; the versions are already shared through `lwjgl.version`. A third module needing the natives reopens the question.
3. **A first-thread JVM for the LWJGL tests of `examples` and `showcase` (agent).** Their tests that open a GLFW window carry the JUnit tag `lwjgl` beside `platform`: the classes `DisplayExamplesLwjglTest`, `MovingRectangleLwjglTest`, `LibretroLwjglTest`, `CrtLwjglTest` and `DesktopRendererParityTest`, the methods `InputLwjglTest.testWindow`, `GamepadLwjglTest.testWindow` and `testLwjgl` of the two `LaunchTest` classes of `showcase`. The surefire configuration of both modules has a second execution, `lwjgl-first-thread`, which runs the tests of the tag `lwjgl` with `lwjgl.jvmArgs` and `lwjgl.firstThread`, its reports in `target/surefire-reports-lwjgl`. The profile `macos-first-thread` turns it on (`lwjgl.firstThreadSkip` false) and makes the default execution leave the tag out (`lwjgl.firstThreadExcluded` `,lwjgl`, appended to `excludedGroups`); on the other systems the execution is skipped and the default one runs every test, as before. The AWT tests therefore never get `-XstartOnFirstThread`. `DesktopRendererParityTest` opens an AWT window and a GLFW window in one test and runs in the first-thread JVM: whether its AWT part works there is observed on the Mac.
4. **Robot tests at the scale of the window (agent).** `LwjglInputWindowTest` expects the cursor at the robot move times the ratio of the framebuffer to the window size, the scale the platform measures. `GlfwInputWindowTest` measures, at the first step on the loop thread, the logical pixels per screen coordinate (that ratio over the `FIT` scale of the logical frame in the framebuffer) and expects the pointer to move by the robot move times it, within `1.0E-6` logical pixel. Under Xvfb the ratio is 1 and the expectations are the previous ones.
5. **The Mac run checklist (owner).** [`../roadmap.md`](../roadmap.md), section "Mac run checklist", lists the machine to record, the commands, the probes, the observations and the decision each outcome leads to, for `OQ-174`, `OQ-189` and `OQ-190`, and the check of decisions 1 and 3 on macOS. It answers none of the questions. The run is recorded in one ADR, which resolves what it settles.

## Options considered

- Options of the LWJGL tests of `examples` and `showcase` on macOS:
  - A first-thread JVM for the tests of a tag (chosen): right whatever the run finds about AWT under `-XstartOnFirstThread`, at the cost of a second JVM on macOS only.
  - `-XstartOnFirstThread` for the whole module: one JVM, but every AWT test of the module depends on that unknown.
  - Nothing (the state before): the LWJGL tests stay skipped on a Mac.
- Native lists: kept in the two modules (chosen); a `pom` artifact of natives imported by both (a new module in `modules.md` for six entries); `dependencyManagement` entries (versions only, the lists still in each module).
- Robot tests: measured scale (chosen); skipped on a scale other than 1 (no coverage of the scaled cursor on a Mac).

## Consequences

- Positive consequences:
  - The LWJGL options are written once.
  - On a Mac, the LWJGL tests of `examples` and `showcase` run instead of being skipped.
  - The robot tests check the scaled cursor on a Retina screen.
  - The Mac run is one list for the owner.
- Costs / constraints:
  - On macOS, `examples` and `showcase` start a second test JVM.
  - A new test that opens a GLFW window in these two modules must carry the tag `lwjgl`, or it is skipped on a Mac as before (a review point).
  - Nothing of decisions 1 and 3 is exercised by the CI on macOS beyond the default build, whose `lwjgl` tests are all `platform` tests: the Mac run (checklist step 5) checks them.
- Impact on modules and APIs: POMs of the aggregator, `platform-lwjgl`, `input-glfw`, `input-sdl`, `examples` and `showcase`; tests only. No public API change.
- Impact on tests and documentation (including Android/DEX compatibility):
  - `testing.md` (the tag `lwjgl`);
  - `features/platform-lwjgl.md`;
  - `features/review-follow-ups.md`;
  - `roadmap.md` (the checklist);
  - `open-questions.md` (`OQ-198` resolved; `OQ-174`, `OQ-189` and `OQ-190` pointing to the checklist);
  - `decisions/README.md`;
  - the desktop pitfalls of the engine-batch skill.

  Android/DEX: none (desktop modules and test settings only).

## Validation

Approved by the project owner on 2026-12-03 ("do all recommended", the recommendations of the review of the open questions that need a Mac); the agent details are reviewed in the pull request.
