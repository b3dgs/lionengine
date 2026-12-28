# Roadmap

**Status: VALIDATED — what is left and what it waits for. Dates are not committed. What exists is in [`engine-features.md`](engine-features.md); this page changes when an item is added, settled or reordered ([`features/README.md`](features/README.md) says what remains on each feature page).**

## Where the plan stands

Every phase, 0 to 6, and every editor phase, E0 to E7, has its expected output: no phase is left. [`engine-features.md`](engine-features.md) says what exists. Every feature page is *Available*, and the section "Not done" of each says what it leaves out.

The column "Phase" of the state table of `engine-features.md` uses these numbers: 0, decisions and skeleton; 1, testable foundation; 2, 2D rendering and media; 3, game world; 4, platforms; 5, advanced extensibility; 6, first game.

What is left:

1. **What waits for a device, a game or an answer** ("Waiting" below).
2. **The conditions of a release** ("Release gate" below). They block the release they name, nothing else.

Work also comes from outside this page: the engine change requests of the games, and the requests of the owner.

## Phase 6 — first game

Its expected output, a playable game built only on the public engine API with the list of the gaps it revealed, is reached by two games, each in its own repository: Lionheart Remake (`b3dgs/lionheart-remake`) and Swell Window (`b3dgs/swell-window`). What they lack comes back as engine change requests. How a game repository starts and follows the engine is in [`game-development-guide.md`](game-development-guide.md), "Starting a game in its own repository" (ADR-0540).

## Waiting

| Item | Waits for |
|---|---|
| The measures on the reference Android phone ([`testing.md`](testing.md), "Measured budgets") | the owner, who runs them on the device |
| The images of the editor for Windows and macOS, never checked ([`features/editor-distribution.md`](features/editor-distribution.md), "Not done") | the owner, who runs the workflow `editor-desktop` and opens each image |
| Two costs: the allocations of the JDK for each datagram on an Android device, the images of `AwtTextures` on a desktop with a graphics card ([`features/review-follow-ups.md`](features/review-follow-ups.md), "Not done") | the owner, on these machines |
| The runs on a Mac (`OQ-174`, `OQ-189`, `OQ-190`) | a Mac: "Mac run checklist" below |
| Linux ARM32 (its check and its claim) and the package of Linux x86 (`OQ-278`) | an answer of the owner, before a game is distributed there |
| The choice of a monitor: the default one is used (ADR-0043, `REQ-DISPLAY-010`) | a game that needs it, and a new decision |
| The further standard traits, in the order `REQ-STD-009` gives | a batch and a requirement for each |

## Editor phases E0 to E7

The engine editor (ADR-0330): done. Its parts, its rules and its compatibility checks are in [`features/editor.md`](features/editor.md), its modules in [`architecture/modules.md`](architecture/modules.md), "Modules of the editor". The numbers name: E0, the decisions; E1, the parameter schemas and the command `validate`; E2, the in-game editor; E3, the desktop window and the particle editor; E4, objects and sprite sheets; E5, the level format and the level editor; E6, the attachment to a running game; E7, the player editor, `render`, the agent server and the distribution.

## Release gate

What must be settled before a release. Each question is answered, or its assumption accepted by the owner, before the release it names. The state of each is in [`open-questions.md`](open-questions.md), "Open now".

| Release | Open item | What is needed |
|---|---|---|
| Any release of the engine or of a game | the full build of its commit (ADR-0395) | a green gate of `build.yml` on that commit of `main` (its run named `full build gate`), the issue `Full build gate failed on main` closed |
| The first release of the engine | `b3dgs-parent`, `sc68`, `adplug` and `adlmidi` are snapshots ([`dependencies.md`](dependencies.md)) | a released version of each |
| A macOS game using display modes | `OQ-174`: the unit of the display modes on a Retina screen is not verified | a run on a Retina Mac |
| A macOS game on the LWJGL platform | `OQ-190`: verified with the software OpenGL renderer of macOS only, its window tests on Intel only (ADR-0552) | the window tests on Apple silicon (`mac-run`), a run on a Mac with a graphics card of `platform-lwjgl` and `input-glfw`, and a person for the input |
| A macOS game played with gamepads | `OQ-189`: physical gamepads are not verified on macOS | a run on a Mac with a gamepad |

## Mac run checklist

This section is one list for the questions that only a Mac answers: `OQ-174`, `OQ-189` and `OQ-190`, all three postponed by the owner until a Mac is at hand, plus the check on macOS of the LWJGL test settings (ADR-0164). Each step says what to run, what to record and which decision follows. The whole run is recorded in one ADR, which resolves what it settles; a step that cannot be run is reported as not run.

How to run it (ADR-0166):

- On a Mac, `scripts/mac-run.sh` runs every automated step and records the results in `target/mac-run/<date>/`: `summary.md`, `report.md`, the logs, the probes, the screenshots and the test reports. Add `--interactive` for the questions that need a person, and `--gamepad` for the physical gamepad steps, with a gamepad plugged in. `--opengl` runs the OpenGL steps alone, after a change of `platform-lwjgl` or `input-glfw`.
- On GitHub, the workflow `mac-run` runs the automated steps on a macOS runner. Start it from Actions, "Run workflow"; its input `runner` takes `macos-latest` or `macos-26` (Apple silicon), `macos-15-intel`, or the label of a self-hosted Mac, and its input `opengl` the option of that name. A push that changes the script starts the OpenGL steps on both architectures. The results are the artifact `mac-run-<runner>`, and the job log prints `report.md`.
- A GitHub-hosted runner is a virtual Mac. It has a display at the scale 1, no USB device and no graphics card, but the software OpenGL renderer of macOS, which GLFW never asks for. When the probe finds no OpenGL context, the script loads the agent `scripts/mac-software-gl/software-gl.m` in every JVM of the next steps, and the windows open with that renderer ([ADR-0552](decisions/0552-macos-x64-in-the-gate-and-opengl-windows-on-hosted-macs.md)). Such a Mac gives the build, both platforms and the hangs. It cannot answer `OQ-174`, `OQ-189` or what is left of `OQ-190`. A Mac with a GPU and a Retina display answers the rest: the owner's, a contributor's, or a cloud Mac registered as a self-hosted runner. The gamepad steps need a person.

### 0. Machine and preparation

- Hardware:
  - a Mac with a built-in Retina display (`OQ-174`, `OQ-190`);
  - at least one gamepad (`OQ-189`), ideally two: one wired over USB and one over Bluetooth;
  - optional: an external monitor at another scale (step 3f).
- Record:
  - `sw_vers`, `uname -m`, `java -version`, `mvn -v`;
  - `java -XshowSettings:properties -version 2>&1 | grep -E "os.arch|os.version"` (an x64 JDK on Apple silicon loads the `natives-macos` libraries, not `natives-macos-arm64`);
  - `system_profiler SPDisplaysDataType` (the panel resolution and "UI Looks like");
  - each gamepad: its model and its connection.
- Give the terminal that runs Maven the Accessibility permission (System Settings, Privacy & Security, Accessibility). The robot tests post keys and mouse moves through `java.awt.Robot`: `AwtInputWindowTest`, `LwjglInputWindowTest`, `GlfwInputWindowTest`, `InputDesktopTest`, `InputLwjglTest` and `TouchTargetsDesktopTest`. Record any other permission prompt, such as Input Monitoring.
- Launch the AWT games as the [README](../README.md) says (`exec:java`). `exec:java` cannot give a game the first thread of the process, so launch an example or a game on the LWJGL platform with `java` instead. The commands below are helpers to confirm on the run:
  - `mvn -B install`;
  - `mvn -B -q -pl lionengine-examples dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile=/tmp/examples-cp.txt`, and the same for `lionengine-showcase` into `/tmp/showcase-cp.txt`;
  - `java -XstartOnFirstThread -cp "lionengine-examples/target/classes:$(cat /tmp/examples-cp.txt)" com.b3dgs.lionengine.examples.render.MovingRectangleLwjgl`.

### 1. Baseline

- `mvn -B verify` is green, as on the macOS CI job.

### 2. `OQ-174` on AWT: the unit of the display modes

- In `jshell`, print the following for the default monitor:
  - `getDisplayMode()`;
  - `getDefaultConfiguration().getBounds()`;
  - the scale `getDefaultConfiguration().getDefaultTransform().getScaleX()`;
  - each mode of `getDisplayModes()`: width, height, refresh rate, depth;
  - `isFullScreenSupported()` and `isDisplayChangeSupported()`.

  Do it at the default display setting, then at another scaled setting ("Larger Text" or "More Space").
- Run `mvn -B -pl lionengine-platform-awt -am verify -Pplatform-tests`.
- Decision:
  - The current mode equals the bounds (points) at a scale of 2: AWT reports points, and the proposal of `OQ-174` applies. Multiply by the scale in `AwtDisplay.convert`, which converts the list, the desktop mode and the effective mode; matching a mode to set converts both sides, so it follows. The contract does not change: ADR-0043 already says device pixels.
  - The current mode equals the bounds times the scale: the AWT part closes with no code change.
  - The units are mixed, or change with the setting: TO BE DEFINED. Open a new question with the recorded list.

### 3. `OQ-190`: `LwjglPlatform` and `input-glfw`

- 3a. `mvn -B -pl lionengine-platform-lwjgl -am verify -Pplatform-tests`. Record the result of each window test:
  - `LwjglPlatformWindowTest`: the first thread, the close and the resize;
  - `LwjglRenderWindowTest`: the legacy OpenGL 2.1 context, the framebuffer objects and the `#version 120` shaders, read back pixel by pixel;
  - `LwjglFullScreenWindowTest`: `glfwSetWindowMonitor`, and the desktop mode back;
  - `LwjglAppearanceWindowTest`: the title and the icon;
  - `LwjglInputWindowTest` is disabled on macOS: the AWT robot and a GLFW window cannot share a JVM there (ADR-0167); the input is checked by hand in 3d.

  The `AwtInputWindowTest` and `AwtPlatformWindowTest` of `-am` run too.
- 3b. GLFW video modes, for `OQ-174`. This is a throwaway single-file program, never committed. Run it with `java -XstartOnFirstThread`, the `lwjgl` and `lwjgl-glfw` JARs and their macOS natives on the class path. Between `glfwInit` and `glfwTerminate`, it prints:
  - `glfwGetVideoMode` and every `glfwGetVideoModes` of the primary monitor;
  - `glfwGetMonitorContentScale`;
  - the window size and the framebuffer size of a hidden 320 by 240 window.

  If the modes are in screen coordinates, the GLFW proposal of `OQ-174` applies:
  - the conversion of the modes changes in `LwjglGlfw`;
  - the full screen must give GLFW screen coordinates back;
  - the `FULL_WINDOW` bounds of `LwjglWindow` use the monitor mode as screen coordinates;
  - `LwjglFullScreenWindowTest` derives its scale from the listed size.

  The modes are read in the constructor, before any window exists. Where the scale comes from there is TO BE DEFINED.
- 3c. `mvn -B -pl lionengine-input-glfw -am verify -Pplatform-tests`. Its robot test `GlfwInputWindowTest` is disabled on macOS (ADR-0167); the module's other tests run.
- 3d. By hand, launched with `java -XstartOnFirstThread`. Record yes or no, with a note, for each item:
  - `MovingRectangleLwjgl`:
    - the frame sharp and scaled with `FIT`;
    - a resize rescaling it;
    - iconify (Cmd+M) pausing the game;
    - the close button stopping it;
    - what Cmd+Q does.
  - `CrtLwjgl`: the CRT shader compiles and looks as on Linux.
  - `InputLwjgl`:
    - the engine key that each physical key gives, on a US layout and on a non-US one (AZERTY, for example);
    - the cursor;
    - the keys released after Cmd+Tab.
  - `com.b3dgs.lionengine.showcase.rally.app.NeonRally --lwjgl`:
    - `FULL_SCREEN` and back to a window;
    - the desktop mode back at the close;
    - the display modes offered by the settings.
  - The window and Dock icon of `MovingRectangleDesktop` and of `MovingRectangleLwjgl`: [`features/platform-and-rendering.md`](features/platform-and-rendering.md) says that GLFW ignores the icon on macOS.
- 3e. Launch `MovingRectangleLwjgl` without `-XstartOnFirstThread` and record the message. LWJGL throws from `glfwInit`, asking for `-XstartOnFirstThread`, and the platform passes it on.
- 3f. Optional: drag the `MovingRectangleLwjgl` window to a monitor at another scale, and watch the frame and the cursor. The window measures its scale once, when it opens.
- Decision:
  - Everything works: `OQ-190` is resolved, with the versions recorded.
  - A failure inside `platform-lwjgl` or `input-glfw` is fixed there, without changing the contract.
  - A failure that needs a contract change is TO BE DEFINED, for the owner.

### 4. `OQ-189`: physical gamepads

Plug a gamepad in before each step.

- 4a. `mvn -B -pl lionengine-input-sdl -am verify -Pgamepad-device-tests`.
  - `SdlGamepadsDeviceTest` reads SDL on its gamepad thread without AWT. It shows whether SDL sees a physical gamepad off the main thread, not whether it does so beside AWT.
  - The profile leaves out only the sound-device tests, so the platform tests of the `-am` modules run too.
- 4b. `GamepadDesktop` (AWT) by hand: the case that `OQ-189` asks about. Check:
  - the mark of the connected slot;
  - the square moved by the left stick;
  - unplugging and plugging again;
  - the focus given to another application, then back.

  Record any SDL message.
- 4c. The same checks with `GamepadLwjgl`, launched with `-XstartOnFirstThread`: SDL beside GLFW, part of `OQ-190`.
- 4d. `NeonRally` with `--awt` and with `--lwjgl`, played with the gamepad.
- Decision:
  - The gamepad is seen and hot-plugged in 4b and 4c: `OQ-189` is resolved with no code change.
  - It is seen in 4a but not in 4b: the owner chooses between two options. The first pumps SDL on the AppKit thread through the platform: a capability of `platform-awt`, so a new public API and an ADR. The second documents desktop gamepads beside AWT as unsupported on macOS.
  - It is not seen in 4a, or over one connection only: TO BE DEFINED. Open a new question with the results.

### 5. The LWJGL test settings on macOS (ADR-0164)

- Run `mvn -B -pl lionengine-examples,lionengine-showcase -am verify -Pplatform-tests`, and record:
  - The tests tagged `lwjgl` run in the execution `lwjgl-first-thread` (reports in `target/surefire-reports-lwjgl`), the others in the default execution.
  - `DesktopRendererParityTest`, `DepthRendererParityTest` and `InputLwjglTest.testWindow` are disabled on macOS: AWT and GLFW cannot share a JVM there (ADR-0167). An AWT game is never launched with `-XstartOnFirstThread`, where AWT deadlocks.
- Decision:
  - The tagged tests pass: the settings stand.
  - A test opening GLFW that is not tagged `lwjgl` is skipped: tag it.
  - A new test that needs both AWT and GLFW: disable it on macOS, as ADR-0167 does.

### 6. Record of the run

The ADR of the run holds:

- the machine of step 0;
- each command with its result: passed, failed with the message, skipped with the reason, or not run;
- the output of steps 2 and 3b;
- the yes-or-no tables of steps 3d and 4b to 4d;
- the decision taken for each question.

## Progression rule

Each phase is split into small, verifiable batches. A batch defines its scope, requirements, APIs, tests, dependencies and acceptance results before implementation, the rules in the feature page ([`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md)) and the rest in its prompt ([`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md)). The open questions needed by a phase are resolved before that phase starts (the questions still open are listed in [`open-questions.md`](open-questions.md), "Open now"). A batch that adds or changes a public API is not complete without its example and its API-index entry.
