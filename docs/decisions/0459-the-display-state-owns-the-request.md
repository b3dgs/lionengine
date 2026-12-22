# ADR-0459 — The display state owns the request; the surface known before the first scene

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-DISPLAY-005`, `REQ-DISPLAY-008`, `REQ-DISPLAY-012`, `REQ-PLATFORM-002`, `REQ-TEST-001`; kept: `REQ-DISPLAY-001` to `REQ-DISPLAY-004`, `REQ-DISPLAY-007`, `REQ-DISPLAY-011`, `REQ-FE-001`, `REQ-FILTER-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0006](0006-display-scaling-effective-result-and-fallback-orders.md) decision 4 (a request returned by its application), [ADR-0060](0060-screen-mode-capability-fallback-display-listener-awt-modes.md) decisions 2 (the shape of `DisplayState`) and 3 (which changes are announced), [ADR-0061](0061-display-mode-list-nearest-selection-awt-full-screen-only.md) decision 2 and [ADR-0102](0102-window-size-of-the-windowed-screen-mode.md) decision 5 (the selection methods of `DisplayState`), [ADR-0154](0154-shared-platform-support-types-in-platform-api.md) decision 2 (the events of the headless platform), and [ADR-0451](0451-logical-frame-size-switched-between-scenes.md) decision 8 (the display classes of each platform), and [ADR-0046](0046-display-state-owned-by-the-platform-and-presentation-geometry.md) decision 4 (the scaling function in `render-api`; the rest of ADR-0046 is unchanged and completed here)

## Context

On AWT, the first iteration of the loop ran before the platform knew the size of the window it had opened, so a first scene that asked for a larger logical frame was refused ([issue 1408](https://github.com/b3dgs/lionengine/issues/1408), PLAT-1). The review of 2026-12-22 found the cause beside it: `DisplayState` did not hold the request, each platform resolved it again after every change, and the same 140 lines were copied in the AWT, LWJGL, Android and headless platforms (PLAT-4). It also found that:

- a listener was not told of a resize that kept an equal effective result, although the geometry it reads had changed (PLAT-3);
- `apply` returned its own argument, and two requests in one frame silently lost the first (PLAT-6);
- the five positional values of `DisplayRequest`, two of them `null`, had already made four examples lose a setting (PLAT-2);
- a failed start of AWT left its window open (PLAT-11), an interrupted AWT thread ran without pacing (PLAT-12), and an event refused by a full inbox left a wrong geometry or a paused loop (PLAT-13);
- `FrameScaling` and `PresentationGeometry` were one value twice (PLAT-14), and input hooks could not be removed (PLAT-18).

## Decision

### The display state

1. **`DisplayState` holds the request and the display mode in effect, and resolves by itself.** `apply(DisplayRequest)`, `setCurrent(DisplayMode)`, `resize(width, height)`, `setWindowBounds`, `setFixedWindowSize`, `setBackend` and `setLogicalSize` each resolve the request again; `getResult()` and `getGeometry()` are always up to date. What the platform must realize on its window is `getScreenMode()`, `getTarget()` and `getWindowSize()`. The selection methods and `resolve` leave its public API.
2. **`DisplayModePolicy`**, given at the creation of the state, is the one difference between the platforms: `DESKTOP` (the platform sets the mode and restores that of the desktop: AWT, LWJGL), `SYSTEM` (the system decides, at once or later: Android), `VIRTUAL` (an imaginary monitor: headless, the view of the editor). The texts of the reasons are unchanged.
3. **The surface is known before the first iteration.** AWT and LWJGL read the size of the opened window, in device pixels, and give it to the state before the loop runs, and again after each applied request, in every screen mode. `Platform.setLogicalSize` called when the first scene is entered is then answered for the real window.
4. **One rule of announcement.** The display listeners are called for each applied request and for each change of the surface size, of the presentation geometry or of the effective result.

### The platform contract

5. **`void Platform.apply(DisplayRequest)`.** A second request before the frame boundary replaces the first. `Platform.getDisplayRequest()` gives the last request, applied or not: a settings menu copies it with one value changed.
6. **`DisplayRequest.of(ScreenMode)` and its `with` methods** (`withScreenMode`, `withDisplayMode`, `withWindowSize`, `withScalingPolicy`, `withFilters`) are the way to write a request: the current display mode, a window of the logical frame size, `FIT` and no filter until told otherwise. The constructor stays.
7. **`hasCapability` has a default body, `getLogSink()` leaves the interface**: the application gave the sink itself.
8. **`PresentationGeometry.of(policy, logicalWidth, logicalHeight, surfaceWidth, surfaceHeight)`** computes the geometry, in `platform-api`, which alone needs it; the render backends read the geometry of the platform. `FrameScaling` is deleted. The effective policy is in the effective result.
9. **Input hooks are removable**: `LwjglPlatform.removeInputListener` and `AndroidPlatform.removeInputListener`.

### For the authors of a platform, in `platform-api`

10. **`AbstractPlatform`** implements the part of the contract that no window toolkit changes: arguments, listeners, the pending request, the delivery of the events, the display questions. The AWT, LWJGL, Android and headless platforms and the view platform of the editor extend it. A game sees `Platform` only.
11. **`PlatformEvents`** keeps the newest resize and the newest background or foreground event that a full inbox refuses, and posts them again after the iteration that emptied it, in inbox order; a kept event and its opposite annul each other. The other events are lost, as the inbox reports.
12. **`FramePacer`** holds the duration of a frame and the wait for its end, for AWT and LWJGL.
13. **A failed AWT start closes its window and its worker pool; an interruption of the AWT runtime thread stops the loop**, as on LWJGL.

### Tests of a game

14. **`HeadlessGame`** (`test-support`) wires a headless platform, a recording backend and a loop on a controllable clock. `start()` runs the first frame, which updates nothing; `run(n)` then runs exactly `n` updates and `n` renders. `HeadlessPlatform(width, height)` takes the usual request.

## Options considered

- **Correct AWT alone for issue 1408.** Rejected: the same ordering rule stayed to be respected in four copies.
- **Split a `Display` out of `Platform`.** Rejected for now: about 400 call sites for no new capability; `AbstractPlatform` gives the platforms the same simplification without a change for the games.
- **A second listener for the surface size.** Rejected: a game that lays its screen out wants both changes, and would register the same code twice.
- **`apply` merging two requests of one frame.** Rejected: the platform cannot tell a value the caller copied from one it chose; `getDisplayRequest()` lets the caller do it exactly.
- **The refused events applied directly at the frame boundary.** Rejected: an older event still in the inbox would then have the last word.

## Consequences

- **Positive consequences:** one place resolves the display; a first scene chooses its frame with an exact answer; Lionheart Remake can drop the frame it waited for before asking.
- **Costs / constraints:** `Platform` implementations outside the engine extend `AbstractPlatform` or follow the new methods. A display listener is called more often: at each resize step. An event refused by a full inbox is applied one frame later. The `logSink` argument of `AwtPlatform`, `LwjglPlatform`, `HeadlessPlatform` and `ViewPlatform` is kept, although only `AndroidPlatform` writes to it.
- **Impact on modules and APIs:** `platform-api` gains `AbstractPlatform`, `DisplayModePolicy`, `FramePacer` and `PlatformEvents`, and opens `PlatformListeners.added` and `removed`; `render-api` loses `FrameScaling`; `platform-awt`, `platform-lwjgl`, `platform-android`, `test-support`, `editor` and `examples` follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PlatformContract` gains `testSurfaceOfFirstIteration`, `testLogicalSizeInFirstUpdate` and `testTwoRequestsInOneFrame`, run on the headless, AWT and LWJGL platforms and on `AbstractPlatformTest`; `AwtPlatformWindowTest` (`testLogicalSizeInFirstUpdateOfFullWindow`, the reproducer of issue 1408, `testFailedStartClosesWindow`, `testInterruptedRuntimeThread`, `testEventsRefusedByFullInbox`), `DisplayStateTest`, `DisplayModesTest`, `FramePacerTest`, `PlatformEventsTest`, `HeadlessGameLoopTest`. `java.util.StringJoiner` (API 24, below the minimum API 26) is used in `platform-api` ([`android-compatibility.md`](../android-compatibility.md)).

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. Left to the owner: the removal of the `logSink` argument that four platforms no longer use, which touches every game. Not checked in this batch: an exclusive `FULL_SCREEN` with a real change of mode, Windows, macOS and a physical device.
