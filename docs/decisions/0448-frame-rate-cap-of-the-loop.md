# ADR-0448 — Frame rate cap of the loop, honored by the desktop platforms

- Status: ACCEPTED
- Date: 2026-12-19
- Decision makers: agent, under the engine change request [#1391](https://github.com/b3dgs/lionengine/issues/1391) of a game (Lionheart Remake), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-LOOP-007`; kept: `REQ-LOOP-005`, `REQ-LOOP-011`, `REQ-LOOP-012`, `REQ-DISPLAY-005`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0017](0017-fixed-step-game-loop.md) and [ADR-0031](0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) (the loop configuration), [ADR-0018](0018-runtime-thread-events-and-cache-thread-safety.md) and [ADR-0040](0040-thread-hand-off-contracts-in-core-and-loop-wiring.md) (the platform paces the iterations), [ADR-0052](0052-background-frame-rate-and-disposal-after-a-failed-scene-call.md) (the background rate)

## Context

A game shown as on a 50 Hz PAL display (Lionheart Remake, `--original`: a 280 by 208 frame in a window, 50 steps per second) wants one presented frame per update step. The desktop platforms pace their frames at the refresh rate of the display (AWT parks to it, LWJGL swaps with vertical synchronization), often 60 Hz, so one step in five is shown twice and scrolling judders. `DisplayMode.refreshRate` changes the display only in `FULL_SCREEN`, and the game wants a window. The engine starts no thread: the platform runs the loop and paces it (ADR-0018), so the loop must tell its platform how fast it wants its frames.

## Decision

1. **The cap is a value of the loop.** `LoopConfig` gains a sixth component, `maxFrameRate`: the highest number of frames per second, in `[1, 1000]` Hz, or `LoopDriver.UNCAPPED` (`0`, the default of `LoopConfig.DEFAULT`) to present at the refresh rate; `withMaxFrameRate(rate)` returns the configuration with another cap. A loop of 50 steps per second presents one frame per step with `maxFrameRate` 50.
2. **The platform reads it from the driver.** `LoopDriver` (`core`) gains `int getMaxFrameRate()`, a default method returning `UNCAPPED`, so every driver but `GameLoop` keeps its behavior; `GameLoop` returns the cap of its configuration. The platform reads it at each frame, so a driver may change it.
3. **The desktop platforms honor it.** `platform-awt` paces its frames at the slower of the refresh rate of the display mode in effect and the cap (then at most 10 Hz in the background, ADR-0052). `platform-lwjgl` waits the same period after each frame and, while the cap is below the refresh rate, turns the vertical synchronization off (`glfwSwapInterval(0)`, through the `Glfw` seam), so that the frames follow the cap rather than the next refresh; it turns it on again when the cap is gone or reaches the refresh rate. A cap at or above the refresh rate changes nothing.
4. **Android is not changed.** `platform-android` keeps following the display (`GLSurfaceView`, continuous rendering), the cap ignored; its `getMaxFrameRate` contract says "a desktop platform". A cap there needs a wait on the GL thread or a frame rate hint of the surface, verified on the emulator: a later change if a game asks for it.
5. **A cap below the refresh rate without synchronization may tear** on a window: the frames are presented every `1 / cap` seconds, not on a refresh. That is the price of one frame per step on a display of another rate; a game that prefers no tearing leaves the cap unset.

## Options considered

- **A pacing member of the display request** (`DisplayRequest.withFramePacing(...)`, the issue's first idea). Rejected: the display request describes the screen, the window and the filters, applied at a frame boundary; the frame rate a game wants is a property of its loop (its update rate), known when the loop is created, and the platform already holds the loop.
- **The loop skipping iterations.** Rejected: the platform presents after each iteration (LWJGL swaps its buffers), so a skipped iteration would show an undefined back buffer; pacing belongs to the platform (ADR-0018).
- **Keeping the five-value constructor of `LoopConfig`.** Rejected: no backward compatibility without a requirement (AGENTS.md); the callers give the sixth value or use `DEFAULT.withMaxFrameRate`.

## Consequences

- **Positive consequences:** a window shows one frame per update step at the game's rate on any monitor; nothing changes for a game that gives no cap.
- **Costs / constraints:** every `new LoopConfig(...)` takes a sixth value; Android ignores the cap.
- **Impact on modules and APIs:** `core`: `LoopDriver.UNCAPPED`, `LoopDriver.getMaxFrameRate()` (default); `runtime`: `LoopConfig.maxFrameRate`, `LoopConfig.withMaxFrameRate`, `GameLoop.getMaxFrameRate`; `platform-awt`: the pacing; `platform-lwjgl`: the pacing, `Glfw.swapInterval` (package-private seam); test fixture `ManualLoopDriver.setMaxFrameRate`; `examples`: `GameLoopExample.runPaced`, `PAL_RATE`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `LoopConfigTest.testMaxFrameRate`, `AwtPlatformTest.testFrameRate`, `LwjglPlatformTest.testFrameRateCap` and `testPacing`, `GameLoopExampleTest.testRunPaced`; the device test `RuntimeTest` builds its configuration with the sixth value. `core` and `runtime` stay in the Android build: a default method of an interface and an `int` component, Java 8 language features already used on the Android minimum (API 26), built and run by the Android verification job.

## Validation

Accepted by the agent on 2026-12-19 under the engine change request #1391, the detail of every point above left to the request; reviewed in its pull request.
