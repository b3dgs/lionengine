# ADR-0306 — The `PointerCapture` capability: the mouse held in the desktop window with its relative motion

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: the owner (request of the second review of 2026-12-10: the mouse of Star Moth locked to the game, implemented properly in the engine); the details are the batch's, reviewed in its pull request
- Related requirements: `REQ-PLATFORM-004`; kept: `REQ-PLATFORM-001`, `REQ-PLATFORM-003`, `REQ-DOC-001`, `REQ-DOC-002`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: supersedes in part [ADR-0277](0277-platform-and-rendering-batch-9-the-system-cursor-capability.md) decision 4 (its last sentence: `GLFW_CURSOR_DISABLED` is now used, by the capture only) and [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md) decision 8 (in part: "no captured cursor")

## Context

Since [ADR-0305](0305-showcase-tuning-from-the-owner-review-of-2026-12-09.md) the moth of Star Moth follows the motion of the mouse without a button. The owner found that it stops once the pointer leaves the window (it did not while firing: a held button keeps the pointer grabbed by the window system), and asked for the mouse to be locked to the game, implemented properly in the engine. The engine had `SystemCursor` (ADR-0277), which hides the cursor but leaves it free, and no capture: the input reports absolute positions only, so a pointer at an edge of the window gives no more motion even when it is held there.

## Decision

1. **Type.** `public interface PointerCapture` in `com.b3dgs.lionengine.platform`, an optional capability looked up with `Platform.getCapability(PointerCapture.class)`, beside `SystemCursor` and declared the same way: `void setCaptured(boolean captured)`, `boolean isCaptured()` (`false` until captured, then the value last given), `double takeMotionX()` and `double takeMotionY()` (the motion accumulated while captured since the last call, then forgotten; device pixels, the unit of the positions a platform gives its input adapter, converted by the game with `PresentationGeometry.scaleX()` and `scaleY()`; Y down). Releasing forgets the motion not taken; a released pointer accumulates none. Captured, the system cursor is not drawn over the window whatever `SystemCursor` asks, and released it shows as `SystemCursor` last asked. Threads: any; the implementations are thread-safe. No method is added to `Platform` or to `InputState`: while captured, the absolute positions of the input have no meaning for the game.
2. **Rule for the games.** A game captures the pointer only while it plays and releases it on its pause, its menu and its end, so that the key that leaves the play (`ESCAPE`) always gives the pointer back.
3. **`platform-lwjgl`.** The package-private `LwjglPointerCapture`, applied by `LwjglWindow.applyAppearance()` on the loop thread when the window opens and at each frame boundary, like `LwjglCursor`: captured, `Glfw.setCursorCaptured(window)`, which `LwjglGlfw` implements with `glfwSetInputMode(window, GLFW_CURSOR, GLFW_CURSOR_DISABLED)` (the cursor hidden, held in the window while it has the focus, virtual positions without bounds); released, `Glfw.setCursorVisible(window, visible)` with the value of the `LwjglCursor`, whose own changes wait while captured. The motion is the difference of two cursor positions in device pixels, given by `LwjglInput`; the first position after a change of mode only starts it, so the jump GLFW makes then is not counted. `GLFW_CURSOR_CAPTURED` (GLFW 3.4) was not chosen: it keeps absolute positions, so the motion would still stop at the edges, and it shows the cursor. Raw mouse motion is not enabled: the motion keeps the acceleration of the system, as the pointer the games followed before.
4. **`platform-awt`.** AWT cannot grab the pointer nor report its motion beyond the window, so the package-private `AwtPointerCapture` reads the position of the pointer on the screen (`MouseInfo`) each time the game takes the motion, once per step, and brings it back to the middle of the canvas with `java.awt.Robot.mouseMove` once it leaves the middle half of the canvas, through the package-private seam `AwtPointerScreen` (the robot created the first time it is needed); the move back is not counted, the motion is scaled by the canvas' graphics configuration to device pixels. It holds the pointer only while the window has the focus. Captured, the `AwtCursor` gives the canvas its blank cursor. A headless system or a refused robot leaves the pointer free (no motion, or the motion without the hold). Polling at each step was chosen over the mouse events of the canvas: events already queued before a move back would be counted against the new position, while the polled position is exact.
5. **Elsewhere.** `platform-android` (a touch screen), `platform-libretro` and `HeadlessPlatform` return `null`; a test registers `FakePointerCapture` on the headless platform with `setCapability`.
6. **Tests and example.** The contract suite `PointerCaptureContract` (released at first, the value read back, no motion released, the motion accumulated then forgotten, forgotten at the release) and the fake `FakePointerCapture` (it records every request and takes the motion given by `move(x, y)` while captured) in the `platform-api` test JAR, bound by `FakePointerCaptureTest`, `LwjglPointerCaptureTest` and `AwtPointerCaptureTest` (a fake screen: the hold, the focus, the cursor); `LwjglInputTest.testPointerCapture` over the fake GLFW; platform tests `LwjglCursorWindowTest.testCaptured` (`GLFW_CURSOR_DISABLED`, then `GLFW_CURSOR_HIDDEN`) and `AwtPlatformWindowTest.testPointerCapture` (the blank cursor while captured) under `xvfb-run -a`. Example `PointerCaptureExample` (`examples.platform`) with `PointerCaptureExampleTest`.
7. **Star Moth.** A flight captures the mouse and the moth follows its relative motion; the pause, the menu (`ESCAPE`) and the end of the game release it (`CaptureTest`). Without the capability (Android) the moth follows the pointer as before.

## Options considered

### Where the capture lives

- **A new capability next to `SystemCursor`** (chosen): absent where there is no mouse, one responsibility, `SystemCursor` and its contract unchanged.
- Two methods more on `SystemCursor`: one lookup less, but a change of an accepted public contract and of its three bindings, and a cursor capability that would also report motion.

### What the capture gives

- **Relative motion through the capability** (chosen): the motion never stops at an edge, which is what a game steered by the mouse needs.
- The pointer confined to the window with absolute positions: the input unchanged, but the motion stops once the pointer reaches an edge, which is the defect the owner reported.

### How AWT holds the pointer

- **Polling the pointer at each step and moving it back with `Robot`** (chosen), see decision 4.
- From the mouse events of the canvas: no work without motion, but the events queued before a move back give false jumps, and an event is lost once the pointer has left the window.

## Consequences

- Positive consequences: a game steered by the mouse keeps its control at the edges of the window on both desktop platforms; the headless tests check what the game asks for.
- Costs / constraints: one more public type in `platform-api` and its contract suite and fake in the test JAR; one more method in the package-private seam `Glfw`; on AWT the pointer can leave the window between two steps when it crosses a quarter of the canvas in one, and is brought back at the next step; on a Wayland session without XWayland the AWT robot may be refused (not run).
- Impact on modules and APIs: `platform-api` (`PointerCapture`; test JAR: `PointerCaptureContract`, `FakePointerCapture`), `platform-awt` (`AwtPointerCapture`, `AwtPointerScreen`, `AwtCursor`, `AwtCapabilities`), `platform-lwjgl` (`LwjglPointerCapture`, `LwjglWindow`, `LwjglInput`, `Glfw.setCursorCaptured`), `examples` (`PointerCaptureExample`), `showcase` (Star Moth); `platform-android`, `platform-libretro`, `test-support` and the input adapters unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): `PointerCapture` is a plain interface of `boolean` and `double` methods, DEX safe without desugaring; the implementations are desktop only. `api-index`, `traceability` (`REQ-PLATFORM-004`) and `engine-features.md` change with the batch.

## Validation

Requested by the owner on 2026-12-10 (second review of the showcase games: the mouse of Star Moth locked to the game, through the engine); the name, the signatures and the implementations are the batch's, reviewed in its pull request.
