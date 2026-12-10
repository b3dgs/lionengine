# ADR-0353 — A pinch gesture of two fingers, and the pinch zoom of Grim Hollow

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the request of 2026-12-10 for a pinch zoom on Android after the zoom of Grim Hollow with the mouse wheel and the `+` and `-` keys; the earlier decision of 2026-12-10 that the zoom commands are the game's and nothing about the zoom is fixed on the engine side, ADR-0351); agent, under the delegation of the batch, for the details listed under "Assumptions"
- Related requirements: `REQ-IN-011` (added, VALIDATED); keeps `REQ-IN-002`, `REQ-IN-004`, `REQ-CAM-002`, `REQ-RT-006` and `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0184](0184-grim-hollow-on-android-touch-play.md) decision 3, for the point named in "Decision"; builds on [ADR-0351](0351-zoomed-world-view-mouse-wheel-and-zoom-keys.md) (its decision 10 left a pinch out of the input codes, which this decision keeps) and [ADR-0352](0352-grim-hollow-camera-zoom-with-the-mouse-wheel-and-the-plus-and-minus-keys.md) (the zoom range and the hunts of Grim Hollow; its consequence "touch play has no zoom" no longer holds). Their bodies are not modified

## Context

ADR-0351 gave the desktop a zoomed world view driven by the mouse wheel and the `+` and `-` keys, and left the touch screen without any way to zoom: Android reads no wheel, and a pinch is no input code (its decision 10). ADR-0352 zoomed the Grim Hollow camera with them, so the game played by touch (ADR-0184) could not zoom. The owner asked for a pinch zoom on Android too. The engine already gives every touch its own pointer of `InputState` (`POINTERS` = 10, ADR-0098, ADR-0122): a finger is inside the presented frame while it touches it and outside once lifted, and `AndroidListener` gives the positions of every finger of a multi-touch event. What was missing is the reading of two of those pointers as a pinch, which every touch game would otherwise write again, and the touch play of Grim Hollow already uses two fingers at once (a finger on a virtual button and a finger that aims).

## Decision

1. **`PinchGesture` (`input-api`).** A platform-neutral tracker over the pointers of an `InputState`, updated once per update step after `InputState.advance()` with `update(state, eligible)`, where `eligible` (`java.util.function.IntPredicate`) is a filter of the pointer indexes the caller lets take part, asked only when a pinch may start. A pointer takes part while it is inside the presented frame (`isPointerInside`), which is how a touch adapter reports a finger down. It reports for the step: `isActive()`, `wasStarted()`, `wasEnded()`, `getScale()` (the distance between the two fingers over the distance of the last scale given; `1` with no pinch, at its start, at its end and under the dead zone), `getCenterX()` and `getCenterY()` (the midpoint, in pixels of the logical frame), `getFirst()` and `getSecond()` (the two pointer indexes, `NONE` = `-1` with no pinch), `getDeadZone()` and `reset()` (forgets the pinch without an end).
2. **Rules of the gesture.** A pinch starts when exactly two pointers inside pass the filter, the lower index being the first finger; three or more start none until only two are left. While both fingers stay inside, a third finger is ignored and the filter is not asked again. The scale is given once the distance changed by at least the dead zone since the last scale given, so a slow pinch adds up and the product of the scales of a pinch is its last distance over its first one. The pinch ends at the step one of its fingers is lifted, and none starts again in that step. Defaults: dead zone `DEFAULT_DEAD_ZONE` = 2 pixels of the logical frame (a constructor takes another, finite and 0 or more); a distance under `MIN_DISTANCE` = 1 pixel is taken as 1 pixel, so two fingers on one pixel give no infinite scale. No allocation per step with a filter kept by the caller; deterministic; runtime thread only. The gesture has no zoom notion: it gives a scale, and the game decides what it changes, its range and its pivot (ADR-0351, owner decision). A pinch is still no input code and binds no action (ADR-0351 decision 10 unchanged).
3. **Android.** No change of `input-android`: `AndroidListener` already gives each finger of `ACTION_POINTER_DOWN`, `ACTION_MOVE` and `ACTION_POINTER_UP` its own pointer index (`AndroidTouches`), which the device test `AndroidInputTest.testPinch` checks with a synthesized two-finger gesture read by a `PinchGesture`.
4. **Example.** `PinchZoomExample` (`examples/camera`): the scale of each step multiplies the zoom of the camera (`Camera.setZoom`, clamped by its zoom range 0.5 to 3, pivoting on the center of the view); a finger that touched down on a button of the example is kept out by the filter.
5. **Grim Hollow by touch.** Two fingers that did not touch down on a virtual button pinch: the zoom of the camera follows the pinch continuously, `camera.setZoom(camera.getZoom() * scale)` at each step, at once (not eased: the fingers already move smoothly, and an easing would lag behind them), clamped by the zoom range of ADR-0352 (`0.8` to `1.953125`) and pivoting on the center of the view as the steps of the wheel and keys do. Only while the hunt runs: not paused, the backpack closed, the hunt not over (the scene lets the touch pad pinch at the next step, `TouchPad.setPinchable`); each hunt starts at zoom 1, as for the other zoom commands. While they pinch, the two fingers neither aim nor swing nor act on the inventory screen; when one is lifted, the other is ignored until it is lifted too, and it cannot start a new pinch. A finger on a button and one other finger keep the behaviour of ADR-0184: the other finger aims and swings. A finger left from a pinch is not the finger that aims. Amends ADR-0184 decision 3 (the first other finger on the frame is the pointer of the hunt: now the first other finger that does not pinch and is not left from a pinch). The desktop play is unchanged: the touch pad is disabled there, and the gesture never runs.
6. **No new text.** The help lines of the zoom are not shown in touch play (the main page shows its key help lines only without touch), so no string changes.

## Assumptions

Values and details the request left open, taken by the batch; each is reversible in `PinchGesture`, `TouchPad` or `PlayScene`:

- The dead zone of 2 pixels of the logical frame: below the jitter of a finger at the scales of the showcase (a logical pixel is about three device pixels on a 1080p phone in Grim Hollow), and small enough that a slow pinch starts at once.
- A pointer is "down" while inside the presented frame: a finger on the borders around a letterboxed frame takes no part. A pointer index freed and taken by a new finger between two steps would be followed as the same finger (one jump of the scale); the platforms post the end of a touch before a new one, so this needs a lift and a touch within one step.
- The first finger of a pinch that touches down a step or more before the second is, until the second arrives, a single finger: it aims and swings for those steps, as a tap on the world does. Delaying every swing to wait for a possible second finger would slow every blow of the touch play.
- The pinch zoom pivots on the center of the view, not on the midpoint of the fingers, so that the soldier the camera follows stays in the middle as with the wheel; the midpoint is given by the gesture for a game that wants it.
- `setZoom` rather than `zoomTo` with a short time: a pinch gives a new scale at each step, and an easing restarted at each step would trail the fingers.

## Options considered

### Option A: a gesture helper in `input-api` over the pointers, the game choosing the filter and the zoom (chosen)

Platform-neutral, tested headless with scripted pointers, reused by any touch game, and nothing about a zoom in the engine.

### Option B: pinch input codes (`PINCH_IN`, `PINCH_OUT`) posted by the Android adapter, like the wheel

The pinch would be bindable like the wheel, but a pinch is continuous, not a notch: the codes would lose the scale, and the adapter could not know which fingers hold a game's virtual buttons.

### Option C: Android `ScaleGestureDetector` in `input-android`

Android only (not testable on the JVM, not usable by another touch platform), with its own thresholds and no knowledge of the game's buttons.

## Consequences

- Positive consequences: a touch game reads a pinch in a few lines; Grim Hollow zooms by touch as on the desktop; the touch play keeps its buttons and its aiming finger.
- Costs / constraints: a second finger on the world now zooms instead of nothing; the first finger of a pinch may swing for the steps before the second touches down.
- Impact on modules and APIs: `input-api`: `PinchGesture` (new public class). `examples`: `PinchZoomExample`. `lionengine-showcase`: `hollow` (`TouchPad`, `Controls.getPinchScale`, `PlayScene`). `android/verification`: `AndroidInputTest.testPinch`. No change of `input-android`.
- Impact on tests and documentation (including Android/DEX compatibility): `PinchGestureTest` (start, scale and midpoint, dead zone, end, third finger, filter, minimal distance, reset, determinism, arguments, no allocation), `PinchZoomExampleTest`, `PinchTest` of Grim Hollow (pinch out and in, clamps, a button finger and a free finger, no swing after a pinch, only while the hunt runs, zoom 1 at each hunt, no pinch without touch play); `docs/requirements.md` (`REQ-IN-011`), the traceability, the API index, `docs/features/input.md` batch 12, `docs/engine-features.md`, `docs/android-compatibility.md` (`java.util.function.IntPredicate`, API 24, native on the minimum API 26).

## Validation

Owner request of 2026-12-10, relayed to the batch by the orchestrator; the details listed under "Assumptions" are the agent's, reviewed in the pull request. The JVM tests pass; the device test compiles (`:verification:assembleDebugAndroidTest`) and runs in the `android` job of the CI. The touch play cannot be seen with `scripts/screenshot-game.sh`, which runs the desktop game.
