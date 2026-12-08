# ADR-0277 — Platform and rendering batch 9: the `SystemCursor` capability, hidden by a blank AWT cursor and `GLFW_CURSOR_HIDDEN`

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: the owner (answer of 2026-12-08 to the question round of the batch: the name and the two methods), the batch within [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md) decision 8 and the "System cursor" section of [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md); reviewed in its pull request
- Related requirements: `REQ-PLATFORM-004`; kept: `REQ-PLATFORM-001`, `REQ-PLATFORM-003`, `REQ-DOC-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none (ADR-0272 already supersedes in part [ADR-0129](0129-glfw-input-adapter-and-lwjgl-input-listener.md) decision 4)

## Context

Batch 9 of [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md) lets a game that draws its own cursor hide the system one over its desktop window, for the real-time strategy showcase ([`../features/real-time-strategy.md`](../features/real-time-strategy.md), "Cursor"). The page fixes the behavior (an optional capability of `platform-api`, visible until set, hidden over the content of the window in every screen mode, applied when the window opens or at the next frame boundary without blocking the loop, kept across the screen modes; a blank custom cursor on AWT, `GLFW_CURSOR_HIDDEN` on LWJGL through the seam `Glfw`; absent on Android, libretro and the headless platform) and leaves the name and the signatures to the batch. [ADR-0139](0139-window-appearance-capability-title-and-icon.md) (`WindowAppearance`) is the model.

## Decision

1. **Type (owner).** `public interface SystemCursor` in `com.b3dgs.lionengine.platform`, with `void setVisible(boolean visible)` and `boolean isVisible()` (`true` until the game hides it, then the value last given). Looked up with `Platform.getCapability(SystemCursor.class)`; no method is added to `Platform`. Giving the value already set changes nothing. Threads: the runtime thread, before `start` or while the loop runs.
2. **Tests (agent).** The abstract contract suite `SystemCursorContract` (visible at first, the value read back, the last one winning, a repeated value kept) and the fake `FakeSystemCursor` (it keeps the value and records every request in order, `getRequests()`) in the `platform-api` test JAR, bound by `FakeSystemCursorTest`, `AwtCursorTest` and `LwjglCursorTest`.
3. **`platform-awt` (agent).** The package-private `AwtCursor` works on the canvas of the window, which exists from the creation of the platform: a change of the value is posted to the AWT event thread through a hook (`EventQueue::invokeLater`; a recorder in the tests without display), a repeated value posts nothing. On the event thread, hidden: the canvas takes a blank custom cursor named `lionengine-hidden`, a fully transparent `TYPE_INT_ARGB` image of `Toolkit.getBestCursorSize(1, 1)` (at least 1 by 1) with its hot spot at `(0, 0)`, created once with the default toolkit the first time it is needed; shown: `Cursor.getDefaultCursor()`. The canvas keeps its cursor when the window opens and when a change of screen mode disposes and shows the native window again, so nothing is applied again then. The capabilities of the AWT platform (`AwtSurface`, `WindowAppearance`, `SystemCursor`) move to the package-private `AwtCapabilities`, which keeps `AwtPlatform` within the class fan-out of 25; `hasCapability` is `getCapability(type) != null`.
4. **`platform-lwjgl` (agent).** The package-private `LwjglCursor` keeps the value and whether it differs from the one applied; `LwjglWindow.applyAppearance()`, already called on the loop thread when the window opens and at each frame boundary, applies it with the title and the icon: `Glfw.setCursorVisible(window, visible)`, which `LwjglGlfw` implements with `glfwSetInputMode(window, GLFW_CURSOR, GLFW_CURSOR_HIDDEN or GLFW_CURSOR_NORMAL)`. A change undone before the next frame applies nothing; a frame without a change calls nothing, so the frames still allocate nothing. The GLFW window is the same across the screen modes, and so is its cursor mode. `GLFW_CURSOR_DISABLED` (a captured cursor) is never used.
5. **Elsewhere (agent).** `platform-android`, `platform-libretro` and `HeadlessPlatform` are unchanged: they return `null`; a test registers `FakeSystemCursor` on the headless platform with `setCapability`.
6. **Example (agent).** `CursorExample` (`examples.platform`): created with the platform, it hides the system cursor where the capability exists; `draw(shapes, commands, x, y, inside)` draws an arrow of 11 rows of whole pixels (one filled rectangle of `Shapes` per row, opaque white, layer `1000`), its tip on the pixel of the pointer position the game reads from `InputState`, nothing outside the presented frame or without the capability. Test: `CursorExampleTest` (headless, with and without the fake).
7. **Platform tests (agent).** `AwtPlatformWindowTest.testSystemCursor` (the canvas has the blank cursor after a request made before the start, kept across a change to a full window and back, then the default one) and `LwjglCursorWindowTest` (`glfwGetInputMode` gives `GLFW_CURSOR_HIDDEN` after a request made before the start, kept across a full window and back, then `GLFW_CURSOR_NORMAL`), under `xvfb-run -a` in the `platform-tests` profile; `LwjglPlatformTest.testSystemCursor` over the fake GLFW (applied at the opening and at the next frame, once, kept across full screen and back). Not run: macOS and Windows windows (`OQ-190` for macOS), Wayland.

## Options considered

### Name and methods

- **`SystemCursor` with `setVisible(boolean)` and `isVisible()`** (chosen by the owner): the name of the feature page, a positive flag as `Component.setVisible`.
- `SystemCursor` with `setHidden(boolean)` and `isHidden()`: reads as the request a game makes, but a negative flag.
- `CursorVisibility` with `setCursorVisible(boolean)` and `isCursorVisible()`: names the property rather than the cursor; no other cursor capability is planned (no captured cursor, ADR-0272).

### Where the AWT cursor is applied

- **On the canvas** (chosen): the area of the logical frame and of the black bars around it, the content of the window; the title bar and the borders keep the cursor of the system, as the page asks.
- On the `Frame`: AWT gives the frame's cursor to its children without one, and the decorations are drawn by the window manager, so the result would be the same, but the frame only exists from the start, while the canvas exists from the creation of the platform: a request made before the start needs no step at the opening.

### When the LWJGL cursor is applied

- **At the frame boundary with the title and the icon** (chosen): GLFW is used on the loop thread only (ADR-0124); one flag read per frame.
- At once from `setVisible`: refused, the runtime thread may call before the window exists, and GLFW refuses calls from another thread on macOS.

## Consequences

- Positive consequences: a game drawing its own cursor shows one cursor on both desktop platforms; the headless tests can check what the game asked for.
- Costs / constraints: one more public type in `platform-api`, its contract suite and fake in the test JAR; one more method in the package-private seam `Glfw`.
- Impact on modules and APIs: `platform-api` (`SystemCursor`; test JAR: `SystemCursorContract`, `FakeSystemCursor`), `platform-awt` (`AwtCursor`, `AwtCapabilities`), `platform-lwjgl` (`LwjglCursor`, `Glfw.setCursorVisible`), `examples` (`CursorExample`); `platform-android`, `platform-libretro`, `test-support` and the input adapters unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): `SystemCursor` is a plain interface of `boolean` methods in `platform-api`, DEX safe without desugaring; the implementations are desktop only. `api-index`, `traceability` (`REQ-PLATFORM-004`), `engine-features.md` and the feature page change with the batch.

## Validation

The owner chose the name and the methods on 2026-12-08 (recommended option of the batch's question round); the other details are the batch's, within the feature page and ADR-0272 decision 8, reviewed in its pull request.
