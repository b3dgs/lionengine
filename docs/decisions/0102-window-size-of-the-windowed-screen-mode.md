# ADR-0102 — Window size of the windowed screen mode

- Status: ACCEPTED
- Date: 2026-11-30
- Decision makers: project owner (an engine change before the first showcase game, the shape "a fifth component `WindowSize windowSize` of `DisplayRequest`, `null` for the logical frame size, reduced to the screen and reported", two pull requests in sequence; answered on 2026-11-30); agent, under the delegation of the batch for the rest ("record the answers and every detail left to the batch in the batch's new ADR"), reversible by a superseding ADR
- Related requirements: `REQ-DISPLAY-011` (new), `REQ-DISPLAY-004`, `REQ-DISPLAY-005`, `REQ-DISPLAY-008`, `REQ-DISPLAY-010`, `REQ-DOC-001`, `REQ-DOC-002`
- Open questions resolved: none (the gap "no initial window size other than the logical frame" was recorded by batch 3 of [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md); the owner asked for it while planning the first showcase game)
- Supersedes / superseded by: none; completes decision 5 of [ADR-0060](0060-screen-mode-capability-fallback-display-listener-awt-modes.md) ("`WINDOWED`: a decorated window, sized to the logical frame") and [ADR-0046](0046-display-state-owned-by-the-platform-and-presentation-geometry.md), both unchanged otherwise

## Context

The `WINDOWED` screen mode opens a decorated window whose content has the logical frame size. A pixel-art game with a logical frame of 640 by 360 pixels opens a window of 640 by 360 device pixels, small on a current monitor; the player has to drag its border. The display modes of ADR-0061 apply in `FULL_SCREEN` only, so a settings menu has no way to offer a window size. Batch 3 of `platform-and-rendering.md` listed the gap; the first showcase game (a menu with a resolution choice for both the window and the full screen) needs it.

Other engines: libGDX `Graphics.setWindowedMode(width, height)`; SDL `SDL_SetWindowSize`; Godot `DisplayServer.window_set_size`. Each sets the size of the window content in pixels, and the window manager may refuse or reduce it.

## Decision

1. **Value type.** `WindowSize(int width, int height)` in `platform-api`: the size of the content of the `WINDOWED` window (its surface, without the decorations), in device pixels as every size of ADR-0043; both sides positive, otherwise `IllegalArgumentException`.
2. **Request.** `DisplayRequest` gets a fifth component, `windowSize`, after `displayMode`: `(screenMode, displayMode, windowSize, scalingPolicy, filters)`. `null` asks for the logical frame size, the behavior before this ADR. No overload keeps the four-component constructor (no backward compatibility without a requirement, AGENTS.md section 2).
3. **Other screen modes.** In `FULL_WINDOW` and `FULL_SCREEN` the window size is not applied; it is kept, and used again when a later request goes back to `WINDOWED`.
4. **Effective value.** The effective request always carries a window size (every field of `EffectiveResult.effective()` is known): the logical frame size for `null`, otherwise the requested size with each side reduced to the window bounds. A reduced size is degraded, with the reason `"Window size 4000x3000 larger than the screen, 1920x1040 used"`, placed after the display-mode reason and before the platform's reasons.
5. **Window bounds.** `DisplayState.setWindowBounds(width, height)` sets the largest window content, not bounded by default; `DisplayState.selectWindowSize(requested)` returns the effective size. The logical frame size used for `null` is not reduced, as before this ADR.
6. **Frame boundary.** The window size is realized at the frame boundary of the request, as the screen and display modes (`REQ-DISPLAY-005`). The window is resized only when the effective window size changes in `WINDOWED`, or when it comes back to `WINDOWED`: a request that only changes the filters leaves a window the player resized alone. The new surface size arrives as a resize event, as any resize; the logical frame never changes (`REQ-DISPLAY-004`).
7. **`platform-awt`.** The effective size is the preferred size of the canvas, converted to AWT units with the scale of the monitor; the window is packed and centered again. The bounds are the usable area of the default monitor (`GraphicsEnvironment.getMaximumWindowBounds()`, outside the task bars) less the decorations of the window, measured when the window opens; the request applied before the opening is resolved again with them, and realized again if its size changed.
8. **Headless platform** (`test-support`). Its fake window takes the effective size in `WINDOWED`: the surface starts at the window size of a `WINDOWED` initial request, and a later change of the effective size is posted as a resize at the frame boundary. Not bounded until the test calls `HeadlessPlatform.setWindowBounds(width, height)`.
9. **Example and index.** Example `WindowSizeExample` (initial window of three times the logical frame with `INTEGER` scaling, then a resize reduced to the screen) with `WindowSizeExampleTest`; one row in `api-index.md`.

## Options considered

- Shape of the request:
  - A `WindowSize` component of `DisplayRequest` (chosen by the owner): one request, one effective result and one listener for every display setting, as ADR-0046 wants; the size is explicit in its own type.
  - The display mode reused in `WINDOWED` as the window size (rejected by the owner): no new type, but a display mode has a refresh rate and a depth that mean nothing for a window, and ADR-0061 says a display mode needs `FULL_SCREEN`.
  - An integer scale of the logical frame (rejected by the owner): pixel-perfect, but a scale, not a free size; a game can still compute a size from a scale.
  - A method `Platform.setWindowSize` (rejected): a second way to change the display, outside the effective result.
- Too large a size:
  - Reduced to the screen and reported (chosen): never an exception for a missing capability (ADR-0006).
  - Applied as asked (rejected): the window would leave the screen on systems that do not reduce it themselves.
- Decorations:
  - Excluded from the size (chosen): the content is what the game draws and scales; decorations differ between systems.

## Consequences

- Positive consequences: a game opens its window at a useful size and offers window sizes in its settings; the same request type serves windows and full screen; the headless platform reproduces it for tests.
- Costs / constraints: every `new DisplayRequest(...)` call takes one more argument (60 call sites updated, among them the Android verification test); the bounds of `platform-awt` are measured once, when the window opens, so a change of the task bar or of the monitor configuration later is not seen; under a system without window manager (Xvfb) the decorations are empty.
- Impact on modules and APIs: `platform-api` gains `WindowSize`, the component `DisplayRequest.windowSize`, `DisplayState.setWindowBounds` and `DisplayState.selectWindowSize`; `test-support` gains `HeadlessPlatform.setWindowBounds`; `platform-awt` changes internally only; `examples` gains `WindowSizeExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `DisplayStateTest` (`testWindowSize`, `testInvalidWindowSize`), `HeadlessPlatformTest.testWindowSize`, `AwtDisplayTest` (`testWindowSize`, `testMaxContent`), platform test `AwtPlatformWindowTest.testWindowSize`, `WindowSizeExampleTest`; `requirements.md`, `traceability.md`, `features/display-modes.md`, `features/README.md`, `api-index.md`, `engine-features.md`, `architecture/interfaces.md`, `decisions/README.md`. `WindowSize` is a record with two `int` components, like `DisplayMode`, in a module already verified on Android API 21; the Android verification test is updated to the new constructor.

## Validation

Owner answers of 2026-11-30 (decisions 1 to 4); the rest under the batch delegation. Tests listed above.
