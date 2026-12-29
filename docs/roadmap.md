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
| Linux ARM32 (its check and its claim) and the package of Linux x86 (`OQ-278`) | an answer of the owner, before a game is distributed there |
| The choice of a monitor: the default one is used (ADR-0043, `REQ-DISPLAY-010`) | a game that needs it, and a new decision |
| The further standard traits, in the order `REQ-STD-009` gives | a batch and a requirement for each |

## Editor phases E0 to E7

The engine editor (ADR-0330): done. Its parts, its rules and its compatibility checks are in [`features/editor.md`](features/editor.md), its modules in [`architecture/modules.md`](architecture/modules.md), "Modules of the editor". The numbers name: E0, the decisions; E1, the parameter schemas and the command `validate`; E2, the in-game editor; E3, the desktop window and the particle editor; E4, objects and sprite sheets; E5, the level format and the level editor; E6, the attachment to a running game; E7, the player editor, `render`, the agent server and the distribution.

## Release gate

What must be settled before a release. Each question is answered, or its assumption accepted by the owner, before the release it names. The state of each is in [`open-questions.md`](open-questions.md), "Open now".

| Release | Open item | What is needed |
|---|---|---|
| Any release of the engine or of a game | the full build of its commit (ADR-0395) | a green gate of `build.yml` on that commit of `main` (its run named `full build gate`), the issues `Full build gate failed on main` and `Sonar quality gate failed on main` closed |
| The first release of the engine | `b3dgs-parent`, `sc68`, `adplug` and `adlmidi` are snapshots ([`dependencies.md`](dependencies.md)) | a released version of each |

## Mac run checklist

The checks of the engine on a real macOS, automated (ADR-0164, ADR-0166, [ADR-0572](decisions/0572-the-open-points-of-macos-are-closed-by-automatic-runs.md)). No owner of a Mac is needed, and no release waits for it: a run finds a defect, which is fixed as any other.

- On a Mac, `scripts/mac-run.sh` runs every automated step and records the results in `target/mac-run/<date>/`: `summary.md`, `report.md`, the logs, the probes, the screenshots and the test reports. `--opengl` runs the OpenGL steps alone, after a change of `platform-lwjgl` or `input-glfw`; `--simulate` adds step 6, on a hosted Mac only; `--interactive` asks the questions that need a person; `--gamepad` adds the steps of a physical gamepad, plugged in.
- On GitHub, the workflow `mac-run` runs the automated steps on a macOS runner, with `--simulate`. Start it from Actions, "Run workflow"; its input `runner` takes `macos-latest` or `macos-26` (Apple silicon), `macos-15-intel`, or the label of a self-hosted Mac, and its input `opengl` the option of that name. The OpenGL steps also run on both architectures every week, and on a push of a branch that changes the script or its tools. The results are the artifact `mac-run-<runner>`, and the job log prints `report.md`. The job fails when a step fails; its table of steps tells which.
- A GitHub-hosted runner is a virtual Mac, with a display at the scale 1, no USB device and no graphics card, but the software OpenGL renderer of macOS, which GLFW never asks for. When the probe finds no OpenGL context, the script loads the agent `scripts/mac-software-gl/software-gl.m` in every JVM of the next steps, and the windows open with that renderer ([ADR-0552](decisions/0552-macos-x64-in-the-gate-and-opengl-windows-on-hosted-macs.md)).
- Give the terminal of a Mac that runs Maven the Accessibility permission (System Settings, Privacy & Security, Accessibility): the robot tests post keys and mouse moves through `java.awt.Robot`.

| Step | What it runs | What it checks |
|---|---|---|
| 0, 1 | the machine recorded, then `mvn -B install` | the versions, the build and its tests |
| 2 | a probe of the AWT display modes, the platform tests of `platform-awt` | the unit of the modes, the AWT windows |
| 3a to 3c | a probe of GLFW, the platform tests of `platform-lwjgl` and `input-glfw` | the window on the first thread, the OpenGL 2.1 context, the shaders read back, the full screen, the title, the keys and the pointer of a robot in its own JVM |
| 3d, 3e | `MovingRectangleLwjgl`, `CrtLwjgl`, `InputLwjgl`, `NeonRally --lwjgl`, `MovingRectangleDesktop`; a start without `-XstartOnFirstThread` | each runs and is pictured; the message that asks for the option |
| 4 | with `--gamepad` only: `SdlGamepadsDeviceTest`, `GamepadDesktop`, `GamepadLwjgl`, `NeonRally` | a physical gamepad, beside AWT and beside GLFW |
| 5 | the platform tests of the launchers, of `examples` and of `showcase` | the settings of the LWJGL tests (ADR-0164): those tagged `lwjgl` in the JVM of the first thread |
| 6 | with `--simulate` only: a virtual display of 1440 x 900 points and 2880 x 1800 pixels, then a French keyboard layout | the display modes, the sizes, the pointer and a change of display mode at the scale 2; the keys by their place on another layout |

Accepted limits, documented and never tried on a Mac: a physical gamepad and a real graphics card. Neither can be simulated: macOS refuses a virtual gamepad to a program without an entitlement of Apple, and a hosted Mac has no graphics card. A report of a player on one of them reopens the point: its run is `scripts/mac-run.sh --interactive --gamepad` on a Mac that has the device. If a gamepad is seen by `SdlGamepadsDeviceTest` but not beside AWT, the owner chooses between SDL pumped on the AppKit thread, a new capability of `platform-awt`, and gamepads beside AWT documented as unsupported on macOS.

## Progression rule

Each phase is split into small, verifiable batches. A batch defines its scope, requirements, APIs, tests, dependencies and acceptance results before implementation, the rules in the feature page ([`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md)) and the rest in its prompt ([`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md)). The open questions needed by a phase are resolved before that phase starts (the questions still open are listed in [`open-questions.md`](open-questions.md), "Open now"). A batch that adds or changes a public API is not complete without its example and its API-index entry.
