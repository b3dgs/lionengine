# ADR-0551 — Touch gestures and on-screen controls

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (request of 2026-12-28 to complete the touch input, several fingers, gestures and on-screen controls, which the gap analysis reports as missing) and agent (the shape of the types)
- Related requirements: new: `REQ-IN-019`, `REQ-IN-020`; kept: `REQ-IN-005`, `REQ-IN-011`, `REQ-IN-014`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0353](0353-pinch-gesture-and-grim-hollow-pinch-zoom.md) and [ADR-0472](0472-axes-on-digital-actions-touch-areas-and-player-rumble.md)

## Context

The input state gives ten pointers, rectangles that hold actions and the pinch of two fingers. Each showcase game played by touch wrote its own taps, drags and swipes, its own stick, which acted a step late through `setValue`, and the drawing of its buttons.

## Decision

1. **`TouchGesture` reads one finger**: taps and their count, long press, drag with its move of the step, swipe with its direction, speed. Constants for a frame of about 320 pixels, changed at the creation. A second finger cancels it and leaves both to `PinchGesture`.
2. **`PinchGesture` gives the rotation and the move of the midpoint** beside the scale, so that two fingers hold a map. The rotation has the sign of the one of a sprite, counter-clockwise on screen, and the dead zone of the pinch, as a length of arc.
3. **A finger touches** when its pointer is inside the frame, and pointer `0`, which a mouse moves too, only with the left button held: the gestures and the sticks work with a mouse. The input state remembers the landing, so that a tap shorter than a step is seen. The areas and the pinch keep their rule, the pointer inside.
4. **`TouchAreas.addStick` adds an analog stick** taken in the step of the touch as an area is. It keeps the finger that landed in its zone wherever it goes, which holds no area meanwhile. Fixed, or floating under the finger.
5. **`TouchAreas.isFree(pointer)`** is the filter of the gestures: a finger on a control does not play the world under it.
6. **`TouchControls` of `ui` draws the areas and the sticks** in the font of a theme. It plays nothing: a game that wants another look draws its own from the same areas.

## Options considered

- **Gestures as codes bound to actions.** Rejected: a tap has a place and a drag a move, which an action does not carry.
- **One recognizer of every gesture with listeners.** Rejected: the logic of the engine reads the state of a step; events would arrive between two.
- **The stick as a gamepad axis.** Rejected: it would take a slot and a dead zone per binding from a gamepad that may be there too.
- **Widgets of a `UiScreen` for the controls.** Rejected: a screen has one captured pointer, and its widgets act at their release.

## Consequences

- Positive consequences: a game is played by touch with a few lines, and a drag, a tap and a stick feel the same in each.
- Costs / constraints: a double tap also gives its first tap; a game that wants only one of them waits by itself.
- Impact on modules and APIs: `input-api` (`TouchGesture`, `SwipeDirection`, `TouchStick`, `TouchAreas`, `PinchGesture`), `ui` (`TouchControls`).
- Impact on tests and documentation (including Android/DEX compatibility): [`../features/input.md`](../features/input.md), [`../features/ui-widgets.md`](../features/ui-widgets.md); plain Java, nothing specific to Android.

## Validation

Scripted pointers in unit tests, and `TouchControlsExample` played by its test. The default distances and durations were not tuned on a phone.
