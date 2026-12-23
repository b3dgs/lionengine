# Feature: screen and display modes

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 2 (after the first rendering backend), see `roadmap.md`
- Affected modules: `platform-api`, `platform-awt`, `platform-lwjgl`, `render-api`, `render-awt`, `render-opengl`, `platform-android`, `test-support`, `examples`
- Requirements: `REQ-DISPLAY-001` to `REQ-DISPLAY-009`, `REQ-DISPLAY-011`, `REQ-DISPLAY-012`, `REQ-PLATFORM-001`, `REQ-PLATFORM-002`
- Applicable ADRs: [`ADR-0451`](../decisions/0451-logical-frame-size-switched-between-scenes.md) (logical frame switched between scenes), [`ADR-0144`](../decisions/0144-android-screen-modes-display-modes-and-gpu-scale2x.md) (Android), [`ADR-0002`](../decisions/0002-display-modes-resolution-and-output-filtering.md), [`ADR-0006`](../decisions/0006-display-scaling-effective-result-and-fallback-orders.md), [`ADR-0008`](../decisions/0008-awt-desktop-implementer-of-platform-api.md), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0022`](../decisions/0022-optional-multiplayer-audio-backends-reference-frontend-and-surface-hand-off.md), [`ADR-0025`](../decisions/0025-filter-implementation-shaders-and-display-settings.md), [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md), [`ADR-0046`](../decisions/0046-display-state-owned-by-the-platform-and-presentation-geometry.md), [`ADR-0049`](../decisions/0049-interface-catalog-and-contract-skeleton.md), [`ADR-0060`](../decisions/0060-screen-mode-capability-fallback-display-listener-awt-modes.md), [`ADR-0061`](../decisions/0061-display-mode-list-nearest-selection-awt-full-screen-only.md), [`ADR-0165`](../decisions/0165-gdi-pipeline-of-java2d-on-windows-for-the-awt-platform.md) (Java2D pipeline on Windows), [`ADR-0459`](../decisions/0459-the-display-state-owns-the-request.md) (the display state owns the request)
- Open questions involved: none (multi-monitor and HiDPI scope of version 11: [`ADR-0043`](../decisions/0043-display-v11-scope-default-monitor-device-pixels.md))

## Objective

Let a game request a screen mode, a display mode and a logical resolution through one platform-independent API, and read what the platform actually applied.

## Out of scope

Output filtering (see [`output-filtering.md`](output-filtering.md)); monitor selection (not in version 11: default monitor, device pixels, ADR-0043, `REQ-DISPLAY-010`); persistence of user settings (game responsibility, ADR-0025); a "required" request flag (ADR-0002, decision 2A).

## Expected behavior

- Capability query for `WINDOWED`, `FULL_WINDOW`, `FULL_SCREEN`.
- Unsupported screen mode: fallback `FULL_SCREEN` → `FULL_WINDOW` → `WINDOWED`, `WINDOWED` → `FULL_WINDOW` → `FULL_SCREEN`, `FULL_WINDOW` → `WINDOWED` → `FULL_SCREEN`; effective mode and reason reported; never an exception.
- Enumerate and select display modes (width, height in pixels; refresh rate in Hz; color depth in bits). An unknown or multiple rate or depth is `0`; `isRefreshRateKnown()` and `isBitDepthKnown()` tell it; `platform-awt` maps AWT's `0` and `-1` to `0`. Selection falls back to the exact mode, then the nearest size, then rate, then depth.
- Logical resolution independent of the display mode; scaling policy `FIT` (default), `INTEGER` (opt-in, falls back to `FIT` when the surface is smaller than the logical frame) or `STRETCH`.
- The platform owns these settings (ADR-0046): its configuration and `DisplayRequest` carry the screen mode, display mode, scaling policy and filter chain, and `EffectiveResult` reports them all. The presentation geometry (the surface rectangle, in device pixels, where the logical frame is presented, and the scale on each axis) is recomputed at the frame boundary of every change and read by render backends and input adapters.
- Apply never blocks and returns nothing, `Platform.getDisplayRequest()` giving the last request (ADR-0459); the effective result (requested vs effective per field, `degraded` flag, reason) is delivered through the inbox at the frame boundary where it is applied, and stays readable as the current state.
- A surface resize is a platform event: the logical frame never changes, the scaling is recomputed at the next frame boundary (ADR-0031). The game alone switches the logical frame, between two scenes (ADR-0451).
- Simulation state is never touched.

## Envisaged APIs / contracts

Responsibilities in [`../architecture/contracts.md`](../architecture/contracts.md) (Display modes); Canonical type names in [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md); Java signatures are written by the batch under `conventions.md`: screen-mode enum, display-mode value type, capability query, request and effective-result value types, scaling-policy enum (in `render-api`). Declared by the contract skeleton (ADR-0049, [`contract-skeleton.md`](contract-skeleton.md)): `ScreenMode`, `DisplayMode`, `DisplayRequest`, `EffectiveResult`, the presentation geometry and `ScalingPolicy`; the batches below implement the behavior, including the scaling function `PresentationGeometry.of` of `platform-api` (batch 3, ADR-0459).

## Batches (order)

1. Value types, capability query, screen modes with fallback and effective result through the inbox (`REQ-DISPLAY-001`, `REQ-DISPLAY-002`, `REQ-DISPLAY-005`, `REQ-DISPLAY-006`, `REQ-DISPLAY-008`).
2. Display-mode enumeration and selection on `platform-awt` (`REQ-DISPLAY-003`).
3. Scaling policies and resize handling (`REQ-DISPLAY-004`, `REQ-DISPLAY-007`, `REQ-PLATFORM-002`). The scaling function (`PresentationGeometry.of` of `platform-api` since ADR-0459) and the resize of the headless platform were brought forward by [`platform-and-rendering.md`](platform-and-rendering.md) batch 1 (2026-11-24); this batch keeps the resize handling of `platform-awt`.
4. Review of the settings and HiDPI constraints (`REQ-DISPLAY-009`).
5. Window size of the windowed screen mode (`REQ-DISPLAY-011`, [ADR-0102](../decisions/0102-window-size-of-the-windowed-screen-mode.md)), asked by the owner before the first showcase game.
6. Logical frame size switched between two scenes (`REQ-DISPLAY-012`, [ADR-0451](../decisions/0451-logical-frame-size-switched-between-scenes.md)), the engine change request #1399 of Lionheart Remake.

## State (2026-12-23)

**Names since 2026-12-22**: the notes of the batches below keep the test names of their date; `DisplayState` resolves by itself at each change ([ADR-0459](../decisions/0459-the-display-state-owns-the-request.md)).

Batch 1 (2026-11-26), screen modes and the display event, with the example `ScreenModeExample` and its API-index row. The details this page leaves open follow ADR-0060 (owner delegation), within this page, ADR-0006 and ADR-0046:
- Capability query: `Platform.isSupported(ScreenMode)`, fixed while the platform lives, at least one mode supported, `null` refused.
- Fallback: in the shared `DisplayState` (`setSupported(modes)`, all by default; `isSupported`; `getScreenMode()`, the mode to realize), so every platform falls back the same way, in the orders of ADR-0006. `apply(request)` selects the screen mode itself and puts the fallback first among the reasons: `"FULL_SCREEN not supported, FULL_WINDOW used"`; the platform realizes the effective mode it reads from the result. A request is never refused.
- Display event: `DisplayListener.onDisplayChanged(EffectiveResult)`, added and removed with `Platform.addDisplayListener` and `removeDisplayListener`. The platform posts one inbox event each time it applies a request at a frame boundary, and each time the surface size, the presentation geometry or the effective result changes (ADR-0459); at delivery the listeners are called in order over a snapshot (`DisplayState.addListener`, `removeListener`, `post(inbox)`). Nothing is posted before the start; the result stays readable with `getEffectiveResult()`.
- Headless platform: every mode supported by default; `HeadlessPlatform.setScreenModeSupported(mode, supported)` sets a fake capability (refusing the last mode).
- `platform-awt`: `WINDOWED` and `FULL_WINDOW` always, `FULL_SCREEN` when the default monitor's `GraphicsDevice.isFullScreenSupported()`, otherwise it falls back to `FULL_WINDOW`. The mode is realized on the AWT event thread at the frame boundary, when it changes: a decorated window of the logical size, centered; an undecorated window over the monitor bounds; an undecorated full-screen window. The window is hidden and shown again, the canvas gets a new buffer strategy, and its new size arrives as a resize event. The display mode stayed the monitor's until batch 2.
- Tests: `DisplayStateTest` (`testPlatformModes`, `testFallbackOrders`, `testListeners`); `PlatformContract` (`testScreenModeCapability`, `testScreenModeFallback`, `testDisplayListener`, `testDisplayListenerOnResize`) bound on the headless platform and, under a display, on `AwtPlatform`; `HeadlessPlatformTest.testFakeScreenModes`; `AwtDisplayTest` (`testFallbackAndDisplayMode`, `testFullScreenSupported`, resize reporting a change); window test `AwtPlatformWindowTest.testScreenModes` (an undecorated window over the monitor bounds, then decorated again, then full screen or its fallback); `ScreenModeExampleTest`; device test `PlatformTest.testScreenModesAndListener` on API 21.

Batch 2 (2026-11-26), display-mode list and selection, with the example `DisplayModeExample` and its API-index row. The details this page leaves open follow ADR-0061 (owner delegation), within this page, ADR-0006, ADR-0022 and ADR-0046:
- List: `Platform.getDisplayModes()`, the modes of the default monitor, unmodifiable, in the system's order, without duplicate, never empty, fixed while the platform lives.
- Selection: in the shared `DisplayState` (`setDisplayModes`, `getDisplayModes`, `getTarget()`, the mode to realize under the `DisplayModePolicy` of the platform): the smallest size distance (sum of the width and height differences), then refresh-rate difference, then depth difference, then the first listed; an unknown requested rate or depth is compared to the current mode's; a `null` request keeps the current mode. An unknown requested value matches any; the state reports a mode that does not match as `"Display mode 800x600 75Hz 32bits not available, 800x600 60Hz 32bits used"`, after the screen-mode fallback and before the platform's reasons.
- Headless platform: one fake mode of the logical size, unknown rate and depth; `HeadlessPlatform.setDisplayModes(modes)` sets others (the current mode kept if listed, otherwise the first); a requested mode is selected among them. A requested mode is no longer accepted as is.
- `platform-awt`: the list of `GraphicsDevice.getDisplayModes()`, or the current mode if none. The display mode changes only in `FULL_SCREEN`, when `isDisplayChangeSupported()`, to the selected mode, on the AWT event thread at the frame boundary; otherwise the desktop mode is kept ("Display mode change needs FULL_SCREEN, the desktop mode is kept"), and a refusal keeps the current mode ("Display mode change refused by the system, the current mode is kept"). The result reports the mode in effect, read after each realization. The desktop mode is set back before the window leaves full screen and when it is disposed; the loop is paced at the refresh rate of the mode in effect.
- Tests: `DisplayStateTest` (`testMatches`, `testDisplayModes`, `testSelectDisplayMode`, `testDisplayModeReason`); `PlatformContract` (`testDisplayModes`, `testDisplayModeNotListed`) on the headless platform and, under a display, on `AwtPlatform`; `HeadlessPlatformTest.testFakeDisplayModes`; `AwtDisplayTest.testFullScreenDisplayMode`; window test `AwtPlatformWindowTest.testDisplayModes` (the desktop mode kept in a window, then the desktop size requested in full screen, so the monitor of the machine is not changed); `DisplayModeExampleTest`; device test `PlatformTest.testDisplayModes` on API 21. The real change of a monitor's mode is not tested automatically.

Batch 3 (2026-11-26), scaling policies and resize handling: no new code, every part was delivered by earlier batches; this batch checks the coverage and records it.
- Scaling: `PresentationGeometry.of(policy, logical size, surface size)` computes `FIT`, `INTEGER` and `STRETCH`, and the `INTEGER` fallback to `FIT` on a surface smaller than the logical frame; the shared `DisplayState` resolves the effective policy, reports the fallback as `"INTEGER scaling falls back to FIT: the surface is smaller than the logical frame"` and recomputes the presentation geometry, so every platform scales the same way. World units are never touched.
- Resize on `platform-awt`: a resize of the canvas posts `SURFACE_RESIZED` with the new size in device pixels (ADR-0043); at its delivery on the runtime thread the platform sets the surface, resolves the request again and recomputes the geometry, and posts the result to the display listeners (ADR-0060, ADR-0459). The logical frame never changes. The render backend reads the geometry at each present.
- Tests: `PresentationGeometryTest` (each policy, the fallback, an empty surface); `DisplayStateTest.testIntegerFallback`; `PlatformContract` (`testResize`, `testIntegerFallback`, `testDisplayListenerOnResize`) bound on the headless platform and, under a display, on `AwtPlatform`, whose binding resizes the real window; `AwtWindowEventsTest` (resize in device pixels); `AwtRenderBackendWindowTest` (a presented frame captured on screen).
- `REQ-PLATFORM-002` stayed partial: rendering-context loss and recovery have no AWT source; they came with `render-opengl` and the Android platform ([`android-frontend.md`](android-frontend.md) batch 1, ADR-0114). The Android screen and display modes are [`android-frontend.md`](android-frontend.md) batch 5 (done, below), those of the LWJGL platform [`platform-lwjgl.md`](platform-lwjgl.md) batch 2.

Batch 4 (2026-11-26), review of the display settings and the HiDPI constraints (`REQ-DISPLAY-009`, ADR-0025 decisions 3 and 4, ADR-0043). No code change; findings:
- Settings persistence is the game's: the engine exposes only immutable values (`DisplayRequest` and `EffectiveResult` are records, the filter chain an unmodifiable copy) and has no storage code. No main source of `platform-*`, `render-*` or `test-support` writes a file or uses `java.util.prefs` or `Properties`. A game saves the `requested()` value it chose and applies it again at the next start.
- No single-monitor assumption: `Platform`, `DisplayState`, `DisplayRequest`, `EffectiveResult` and `PresentationGeometry` neither name nor count monitors. The words "default monitor" in their documentation state the version 11 scope of ADR-0043, so a monitor choice can be added later by a new ADR without breaking them. On `platform-awt` the window opens, fills and goes full screen on the default monitor; its events convert sizes with the scale of the canvas' own graphics configuration, so a window moved to another monitor still reports device pixels.
- No scale-1.0 assumption: surface sizes, display modes and the presentation geometry are in device pixels. `AwtWindowEventsTest` converts at the scales 1.0, 1.25, 1.5 and 2.0; `render-awt` draws with an identity transform, at device-pixel resolution; no density value is exposed (ADR-0043, decision 3).
- Gap found: the unit of the AWT display modes on a scaled macOS display is not verified, recorded as `OQ-174` with a check and a proposal. Postponed by the owner on 2026-12-03 (unverified on a Retina Mac). Until it is answered, sizes are taken as AWT reports them, which is right on Windows and Linux.

Batch 5 (2026-11-30), window size of the windowed screen mode, with the example `WindowSizeExample` and its API-index row. Owner decisions and details in ADR-0102:
- Request: `DisplayRequest(screenMode, displayMode, windowSize, scalingPolicy, filters)`; `WindowSize(width, height)` is the size of the window content in device pixels, `null` the logical frame size (the behavior before the batch). Applied in `WINDOWED` only, kept by `FULL_WINDOW` and `FULL_SCREEN` for the return to a window.
- Effective value: always known; the requested size with each side reduced to the window bounds, reported as `"Window size 4000x3000 larger than the screen, 1920x1040 used"` after the display-mode reason. `DisplayState.setWindowBounds(width, height)` (not bounded by default) and `getWindowSize()`, the size to realize.
- The window is resized at the frame boundary only when the effective size changes in `WINDOWED` or when it comes back to `WINDOWED`; a window the player resized stays as it is otherwise. The new surface arrives as a resize.
- `platform-awt`: the canvas gets the size as its preferred size, the window is packed and centered; bounds are the usable area of the default monitor less the decorations, measured when the window opens.
- Headless platform: the surface starts at the window size of a `WINDOWED` initial request; a change is posted as a resize at the frame boundary; `HeadlessPlatform.setWindowBounds(width, height)` sets fake bounds.
- Tests: `DisplayStateTest` (`testWindowSize`, `testInvalidWindowSize`), `HeadlessPlatformTest.testWindowSize`, `AwtDisplayTest` (`testWindowSize`, `testMaxContent`), platform test `AwtPlatformWindowTest.testWindowSize`, `WindowSizeExampleTest`.

Batch 6 (2026-12-20), logical frame size switched between two scenes, with the example `LogicalSizeExample` and its API-index row. Decisions and details in ADR-0451:
- Call: `LogicalSize applied = platform.setLogicalSize(new LogicalSize(width, height))`, applied at once on the runtime thread, between two frames; `getLogicalWidth()` and `getLogicalHeight()` give the current size. A size is accepted when each side fits in the larger of the surface and the logical frame given at creation, refused otherwise, the current size returned. The display listeners get the current result when the size changes.
- What follows: the geometry (scaling, `INTEGER` fallback, pointer and touch mapping) at once; at the next present, the frame of `render-awt` and `render-opengl`, their filter buffers and the rows of the CRT, the registered filters and the values of their parameters kept; a `LOGICAL` capture has the size of the frame presented last. The window, the screen mode, the display mode and the request do not change: a `WINDOWED` request without window size keeps the window of the creation size.
- Command buffer: `CommandBuffer.resize(width, height)` sets its default viewport and the height of its line tables, and clears it; `GameWiring` resizes its buffer before the render that follows a switch. The view of the editor refuses any switch.
- Tests: `PlatformContract` (`testLogicalSizeSwitch`, `testLogicalSizeRefused`) on the headless, AWT and LWJGL platforms; `DisplayStateTest.testLogicalSize`; `CommandBufferTest.testResize`; `AwtRenderBackendTest.testLogicalSizeSwitch`; `GlRenderBackendTest.testLogicalSizeSwitch`; `GameWiringTest.testLogicalSizeSwitch`; `ViewPlatformTest.testLogicalSize`; `LogicalSizeExampleTest`.

Java2D pipeline of `platform-awt` on Windows (2026-12-03, [ADR-0165](../decisions/0165-gdi-pipeline-of-java2d-on-windows-for-the-awt-platform.md), `OQ-182`): `AwtPlatform` sets `sun.java2d.d3d=false` when its class initializes, unless the application set a value, so that Java2D presents with its GDI pipeline; with the Direct3D pipeline the window stayed black after `FULL_SCREEN` → `WINDOWED`. The rule is `AwtPlatform.isDirect3dTurnedOff`, tested by `AwtPlatformTest` (`testDirect3dTurnedOff`, and `testDirect3dPropertyApplied`, which the Windows job of the CI also runs). An application that starts AWT before it creates the platform sets the property itself. Checked by the owner on Windows with every showcase game, CRT included; the Direct3D pipeline itself is not tested.

Android platform (2026-12-01, [`android-frontend.md`](android-frontend.md) batch 5, ADR-0144): every screen mode is supported; `WINDOWED` shows the system bars, `FULL_WINDOW` and `FULL_SCREEN` hide them, and the surface stays clear of the display cutout; the system sizes the window, so the window size of `WINDOWED` is the one it gives, through the new `DisplayState.setFixedWindowSize(width, height)`, and a different requested size is reported as `"Window size 640x480 not available, 2274x1080 used"`; the display modes are those of the device (from API 23 the modes of the system, the size in the orientation of the display at the creation; below, the real size at each supported refresh rate); in `FULL_SCREEN` the window asks the system for the selected mode, which may keep another one: the result reports the mode in effect, read again at each change of the display, with `"Display mode ... not applied by the system, ... in effect"` while it differs. The display examples are headless or desktop; `DisplayModesAndroid` shows the full screen at the fastest refresh rate on a device.

LWJGL platform (2026-12-01, [`platform-lwjgl.md`](platform-lwjgl.md) batches 1 and 2, ADR-0124 and ADR-0127): every screen mode is supported; `FULL_SCREEN` is exclusive, through `glfwSetWindowMonitor` on the primary monitor at the selected mode, GLFW giving the desktop mode back when the window leaves full screen, is iconified or closes; the display modes are the video modes GLFW lists for the primary monitor, in its order (sizes in the screen coordinates of GLFW, `OQ-174` on a scaled macOS screen); the mode changes only in `FULL_SCREEN`, is read back after each realization and is reported with the reasons of ADR-0061, as on `platform-awt`. `ScreenModeExample`, `DisplayModeExample` and `WindowSizeExample` run on it unchanged (`DisplayExamplesLwjglTest`).

2026-12-22, review ([ADR-0459](../decisions/0459-the-display-state-owns-the-request.md)): the surface of the opened window is known before the first iteration on AWT and LWJGL, in every screen mode, so a first scene that calls `Platform.setLogicalSize` gets the answer of the real window ([issue 1408](https://github.com/b3dgs/lionengine/issues/1408)); the display listeners are also told a change of the surface size or of the geometry with an equal result; `DisplayRequest.of(mode)` and its `with` methods, `Platform.getDisplayRequest()` for a menu that changes one setting. Tests: `PlatformContract.testSurfaceOfFirstIteration`, `testLogicalSizeInFirstUpdate`, `testTwoRequestsInOneFrame`; `DisplayStateTest`; `AwtPlatformWindowTest.testLogicalSizeInFirstUpdateOfFullWindow`.

## Lifecycle and concurrency

Requests may come from the runtime thread at any time; they apply at the next frame boundary. The platform posts the effective result to the inbox; it is delivered on the runtime thread (ADR-0018). Native windows belong to the platform implementation.

## Units and Android/DEX compatibility

Pixels, Hz, bits; world units unchanged. Own value types with `int` fields only. Android specifics are isolated in `platform-android`; refresh-rate and depth selection may be unavailable there and are then reported in the effective result. Check per `android-compatibility.md` in the batch.

## Dependencies

`platform-api` on `core` and `render-api` (ADR-0046); the scaling policy is in `render-api`, the scaling function in `platform-api` (ADR-0459). Forbidden: AWT, OpenGL or Android types in `core`, `platform-api` or `render-api`.

## Tests

- Unit tests: value types and the `0` convention, fallback orders, scaling math for each policy including the `INTEGER` fallback.
- Contract tests (`platform-api` test JAR, ADR-0045, run on the headless platform of `test-support` and on each platform): effective result and reason, no exception on a missing capability, frame-boundary application through the inbox, resize.
- Integration tests: headless, fake capabilities.
- Platform tests: real window per frontend, identified separately.

## Acceptance criteria

- [x] Requirements covered (`REQ-DISPLAY-001` to `REQ-DISPLAY-009`, `REQ-DISPLAY-011`, `REQ-DISPLAY-012`; `REQ-PLATFORM-002`, its context loss with `render-opengl`, ADR-0114; not run: the hardware tests of `REQ-DISPLAY-010` and `OQ-174`).
- [x] API proposed in the pull requests of the batches (#938, #939) and merged under the owner's delegation (ADR-0060, ADR-0061); window size approved by the owner (ADR-0102); logical frame switch shaped by ADR-0451 under the change request #1399.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example (list capabilities, request a mode, print the effective result), API-index entry, traceability updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 110
phase: 2
modules: `platform-api`, `platform-awt`, `render-api`, `render-awt`, `render-opengl`
requirements: REQ-DISPLAY-*
batches: 6
done: 1 (2026-11-26, #938), 2 (2026-11-26, #939), 3 (2026-11-26, #940), 4 (2026-11-26, #941), 5 (2026-11-30, ADR-0102), 6 (2026-12-20, ADR-0451); Java2D pipeline on Windows (2026-12-03, ADR-0165)
remaining: none
-->
