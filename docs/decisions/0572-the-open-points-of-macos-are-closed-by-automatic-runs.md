# ADR-0572 — The open points of macOS are closed by automatic runs

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: project owner (asked on 2026-12-28 to close as many points as possible without manual tests, at least those of macOS), project coordinator for the two accepted limits (the recommended option, which the owner can change), agent for the implementation
- Related requirements: `REQ-DISPLAY-003`, `REQ-DISPLAY-009`, `REQ-DISPLAY-010`, `REQ-IN-002`, `REQ-SUPPORT-001`
- Open questions resolved: `OQ-174`, `OQ-190`; `OQ-189` closed as an accepted limit
- Supersedes / superseded by: in part, [ADR-0167](0167-macos-test-skips-awt-and-glfw-and-screen-size.md) decision 1 (the robot tests), [ADR-0061](0061-display-mode-list-nearest-selection-awt-full-screen-only.md) (the modes AWT offers on a Retina display) and [ADR-0552](0552-macos-x64-in-the-gate-and-opengl-windows-on-hosted-macs.md) decision 4

## Context

Three questions waited for a person with a Mac: the unit of the display modes on a Retina screen, physical gamepads, and the LWJGL platform on a graphics card, with a keyboard of another layout and a Retina screen. The owner has no Mac. The Macs of GitHub are virtual, but macOS lets a program add a virtual display and choose a keyboard layout.

Measured on a virtual display of 1440 x 900 points and 2880 x 1800 pixels:

- AWT and GLFW give the mode of the desktop in points. Any other mode that is set has the scale 1: its size already is in device pixels. Multiplying every mode by the scale, as `OQ-174` proposed, would be wrong.
- A mode set by AWT ends the scale of the display, and setting the mode of the desktop back does not restore it until the process ends. GLFW restores it.

## Decision

1. **Display modes are device pixels on a Retina display too.** The mode of the desktop is given at its size times the scale, by both platforms. LWJGL offers every mode, sets it, and gives the desktop its mode and scale back. AWT offers the mode of the desktop only on such a display, and never changes it.
2. **The robot of a window test runs in its own JVM.** `DisplayRobot`, in the test JAR of `platform-lwjgl`, starts it, so the tests of the keys and of the pointer of a GLFW window run on macOS. The comparisons of the two renderers, which need both toolkits in one JVM, stay disabled there.
3. **`scripts/mac-run.sh --simulate`** runs the window tests on a virtual Retina display, changes its modes, and runs the keyboard test on a French layout. The workflow `mac-run` does it on both architectures, at each change of the script and every week. It blocks nothing: GitHub often has no runner.
4. **The macOS packages are started.** `showcase-desktop` packages macOS x64 too, as `editor-desktop`. Each launcher of a game on macOS must run 30 seconds and show a window (`scripts/mac-windows.js`): a game that hangs at its start still runs.
5. **Two accepted limits: a physical gamepad and a real graphics card were never tried on a Mac.** Neither can be simulated: macOS refuses a virtual gamepad to a program without an entitlement of Apple, and stops one that claims it. No release waits for them. A report of a player on one of them reopens the point.

## Options considered

### Wait for a Mac

The three questions would stay open without a date, although a simulation answers most of them.

### A change of display mode by AWT on a Retina display

The desktop would stay at another scale until the game closes, windows of the other applications included. The full screen at the mode of the desktop needs no change.

## Consequences

- Positive consequences: every point a program can check on macOS is checked by one, on both architectures. The checks found defects: the unit of the display modes, the size of a second window on a Retina display, and in a game an AWT call before the window, after which GLFW hung.
- Costs / constraints: a virtual display and a software renderer say nothing of a real panel, of a driver nor of its speed. The simulation uses a private class of macOS (`CGVirtualDisplay`), in a tool of the tests only.
- Impact on modules and APIs: no signature changes. `platform-awt` and `platform-lwjgl` convert the modes.
- Impact on tests and documentation (including Android/DEX compatibility): [`../roadmap.md`](../roadmap.md), "Mac run checklist"; [`../testing.md`](../testing.md); [`../features/display-modes.md`](../features/display-modes.md), [`../features/platform-lwjgl.md`](../features/platform-lwjgl.md), [`../features/input.md`](../features/input.md); the guide says that a game on the LWJGL platform never calls AWT on macOS. No effect on Android.

## Validation

Asked by the project owner on 2026-12-28. The runs of `mac-run` on that day:

| Step | macOS x64 (`macos-15-intel`) | macOS ARM64 (`macos-26`, two runs) |
|---|---|---|
| `platform-lwjgl` with the platform tests | 289 tests, 0 failures, 2 skipped | 289 tests, 0 failures, 7 skipped: 2 lost by the software renderer, below, and 3 whose window is larger than the screen of 1024 x 768 |
| `input-glfw`, the robot of the keys and the pointer included | 174 tests, 0 failures, 7 skipped | the same |
| the two launchers | 10 tests, 0 failures | the same |
| the OpenGL tests of `examples` and `showcase` | 0 failures, 8 skipped | the same |
| `platform-awt` on the virtual Retina display | 86 tests, 0 failures, 1 skipped | the same |
| `platform-lwjgl` on the virtual Retina display, its display modes changed | 289 tests, 0 failures, 1 skipped | 289 tests, 0 failures, 3 skipped, the 2 of the software renderer among them |
| `input-glfw` on the virtual Retina display | 174 tests, 0 failures, 7 skipped | the same |
| the keyboard test on the French layout | passed | passed |
| a package started by its two launchers, a window on the screen | Sample, Swell Window (AWT only) and Lionheart Remake | Sample and Swell Window; Lionheart Remake got no runner |

The window check of `showcase-desktop` got no runner on that day: the check of the same kind of the game repositories is the one of the last row.

A defect found on the Retina display: macOS gives the second window of a process a scale of 1 while it is hidden, and the scale of the display once it is shown, so the window opened twice too large. `LwjglWindow` measures the scale again once the window is shown.

**The software renderer of macOS loses draws on Apple silicon.** `testEffectViewport` and `testLightingViewport` failed 115 to 120 times out of 120 on `macos-15`, 0 times out of 360 on `macos-15-intel`. A program of plain OpenGL calls, without the engine, loses the same draw on `macos-15` and on `macos-26`, up to 60 times out of 60, and never on Intel nor on Mesa: a quad over the whole target, clipped by a scissor rectangle of 16 x 16 pixels at its left edge. The calls are valid and give no OpenGL error. The two tests are skipped with that renderer on Apple silicon only. It is the renderer of a Mac without graphics card; how the graphics processor of a physical Mac draws them was not tried (decision 5).
