# ADR-0167 — macOS test skips: AWT and GLFW in one JVM, and windows larger than the screen

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (answer of 2026-12-03: the recommended option of each point of `OQ-202`); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-SUPPORT-001`, `REQ-IN-002`, `REQ-FE-002`
- Open questions resolved: `OQ-202`
- Supersedes / superseded by: supersedes, in part, [ADR-0164](0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md) decision 3: `DesktopRendererParityTest` running in the first-thread JVM on macOS

## Context

The runs of the Mac checklist on a GitHub-hosted macOS runner ([ADR-0166](0166-mac-run-script-and-hosted-macos-workflow.md), 2026-12-03) left three findings, recorded as `OQ-202`. In a JVM started with `-XstartOnFirstThread`, AWT and GLFW cannot work together, in either direction:

- **AWT deadlocks.** `AwtWindow.open` waits in `EventQueue.invokeAndWait`, while the AWT event thread waits in `LWCToolkit.getScreenInsets` for the AppKit thread, which is that same waiting first thread.
- **GLFW hangs once AWT has started.** `glfwCreateWindow` hung after `new Robot()` (`GlfwInputWindowTest`) and in `InputLwjglTest`.

So a test that needs both cannot run on macOS:

- `DesktopRendererParityTest` renders the same frames with `render-awt` in an AWT window and with `render-opengl` in a GLFW window.
- `LwjglInputWindowTest`, `GlfwInputWindowTest` and `InputLwjglTest.testWindow` drive a GLFW window with `java.awt.Robot`.

Separately, three AWT contract tests (`testResize`, `testIntegerFallback`, `testApplyAtFrameBoundary` of `AwtPlatformContractTest`) ask for windows of 1280x720 and 1000x800. On the runner's 1024x768 screen macOS keeps the window inside the screen, and the tests failed.

## Decision

1. **AWT and GLFW in one test: disabled on macOS (owner: option A of points 1 and 3).** `DesktopRendererParityTest`, `LwjglInputWindowTest`, `GlfwInputWindowTest` and `InputLwjglTest.testWindow` carry `@DisabledOnOs(OS.MAC)`, its reason naming this ADR (agent: a declarative condition, so a macOS run lists each one as disabled with its reason, never hangs, and runs the test unchanged elsewhere). The pixel parity of the two renderers stays checked on Linux, where both run in one JVM. On macOS, the GLFW input is checked by hand: step 3d of the Mac run checklist.
2. **A window larger than the screen: skipped (owner: option A of point 2).** Before it asks for a size, the resize helper of `AwtPlatformContractTest` compares the window that size needs, decorations included, with the work area of the screen (`GraphicsEnvironment.getMaximumWindowBounds()`). If it does not fit, the test is skipped with both sizes in the reason (agent). Under Xvfb on Linux (a screen of 1280x1024, no decorations) every size fits and the tests run as before.
3. **One launch command per platform on macOS (from point 1).** A game on the AWT platform must not be started with `-XstartOnFirstThread`: AWT deadlocks. A game offering both platforms, such as the showcase, is launched with the option for LWJGL only. The game development guide says so.
4. **The checklist follows (agent).** Steps 3a and 5 of the Mac run checklist no longer ask whether the robot or AWT works in the first-thread JVM, since this ADR answers it, and `scripts/mac-run.sh` no longer launches the AWT game with `-XstartOnFirstThread`.

## Options considered

- AWT and GLFW in one test:
  - (A, chosen) disabled on macOS;
  - (B) the AWT reference drawn off screen, which changes what the parity checks (the Java2D pipeline of a window);
  - (C) two runs exchanging the frames through a file, which needs a second JVM and file plumbing for one test.
- Robot tests:
  - (A, chosen) disabled on macOS, the input checked by hand;
  - (B) events posted without AWT, which needs native code in the tests.
- Windows larger than the screen:
  - (A, chosen) skipped when the window does not fit;
  - (B) sizes chosen from the screen, which changes the contract suite of every platform;
  - (C) the tests kept for large screens only, failing elsewhere.

## Consequences

- Positive consequences: a macOS run of the platform tests no longer hangs or fails for a reason of the test setup; each test that cannot run there says why.
- Costs / constraints: on macOS the pixel parity of the renderers and the robot input of a GLFW window are not checked automatically; the input stays a manual step of the checklist. On a screen smaller than 1280x720 (plus decorations) three AWT contract tests are skipped.
- Impact on modules and APIs: tests of `platform-awt`, `platform-lwjgl`, `input-glfw` and `examples`; `scripts/mac-run.sh`. No public API change.
- Impact on tests and documentation (including Android/DEX compatibility): `testing.md`, `game-development-guide.md`, `roadmap.md` (the checklist), `open-questions.md` (`OQ-202` resolved), `decisions/README.md`. Android/DEX: none.

## Validation

Approved by the project owner on 2026-12-03 ("Apply the recommended options of OQ-202"); the agent details are reviewed in the pull request.
