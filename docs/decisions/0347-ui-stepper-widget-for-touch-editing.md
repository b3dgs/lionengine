# ADR-0347 — The `ui` stepper for touch editing: `Stepper`, and nothing else for phase E2

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: the owner, for the answer to `OQ-274` (the recommended options of [`../features/in-game-editor.md`](../features/in-game-editor.md), "Touch widgets", accepted on 2026-12-11); the choices of detail not stated by the pages are the batch's, reversible by a superseding ADR
- Related requirements: `REQ-UI-005`, `REQ-EDIT-004`
- Open questions resolved: `OQ-274`
- Supersedes / superseded by: none

## Context

[ADR-0335](0335-in-game-editor-for-developers-and-players.md) decision 3 draws the in-game inspector with the `ui` module: with a mouse, a panel; on touch, sliders and steppers built from the range and step of each parameter. `OQ-274` asked which widgets `ui` lacks for that. The analysis of [`../features/in-game-editor.md`](../features/in-game-editor.md), "Touch widgets", checked here against the code of `ui` (batches 1 to 8, [`../features/ui-widgets.md`](../features/ui-widgets.md)):

- a bounded integer is a `Slider` (whole numbers in `[min, max]` with a step; a press sets the value at the pointer, the value follows a held pointer); a bounded real is a `Slider` over whole steps, the game writing its value text with `setValueText` after each change (`Slider.setValue` writes the number into the text it owns, so the text is set again in `onChanged`): no change;
- a boolean is a `Toggle` and a choice a `Choice`: no change;
- many parameters on a small screen: one page per trait opened from a button, which `Page`, `Button` and `UiScreen` do already, each page short: no scrolling page is needed (`ListBox` scrolls rows by a finger drag where a list is wanted);
- a number with one bound or none cannot be a slider (a slider needs both bounds, its track and its `int` value): **a stepper was missing**.

Confirmed in the code: `Slider` is an `int` between two bounds with a track drawn from the middle of the widget; `Toggle`, `Choice` and `Slider` change by `LEFT` and `RIGHT` across the axis, repeat while held and tell `onChanged` once per change; the finger rules of the screen (press, capture, release, sliding off, no hover) apply to every widget the same way; the screen never reads the time of a held pointer, so a held press on a part of a widget could not repeat.

## Decision

1. **One widget, the `Stepper`; nothing else for phase E2.** `ui` gains `Stepper` (public final, `Widget` subclass, `@since 11.0.0`) and no other widget. The editor never draws a widget of its own outside `ui` ([ADR-0335](0335-in-game-editor-for-developers-and-players.md), "Impact on modules and APIs").
2. **Value and bounds.** A `double` value, `0` clamped to the bounds at creation; `Stepper(id, label, step)` without bounds and `Stepper(id, label, min, max, step)`, a bound given as `Stepper.NO_MIN` or `Stepper.NO_MAX` (the infinities) meaning none, so that a number with one bound or none is clamped to the bound it has. The step is finite and above `0`; a bound that is not a number, or `min >= max`, is refused (`IllegalArgumentException`). `getMin()`, `getMax()`, `getStep()`, `getValue()` and `setValue(double)` (clamped, a `NaN` refused, no listener told, the value text untouched). A `double` is chosen over an `int` because the inspector steps reals (`0.1` for a real without step, [`../features/in-game-editor.md`](../features/in-game-editor.md), "Inspector") and integers alike; the sum `value + step` is not rounded, so the game rounds what it shows and writes.
3. **Keys.** `LEFT` and `RIGHT` across the axis of the page step the value down and up by the step, clamped (no wrap), as for a `Slider`; a held direction repeats with the repeat of the screen and stops at a bound; `confirm` does nothing. A step that keeps the value (a bound, or a sum that leaves the finite numbers) tells nothing.
4. **Pointer and finger.** The control takes the right half of the rectangle: a `-` part at its left end and a `+` part at its right end, each `min(height, floorDiv(controlWidth - 1, 2))` pixels wide and as high as the widget (a square on a row at least as wide as high, so a row of 32 pixels gives parts of 32 by 32 for a finger, the touch size of [`../features/in-game-editor.md`](../features/in-game-editor.md), "Inspector"), the value text centered between them. A press on a part steps at once (a tap, a press and its release in one step, is one step); while the primary button is held with the pointer over the part pressed, the part steps again at the repeat delay and at each repeat interval of the screen (`UiScreen.setRepeat`), one step per instant reached, as a held direction does; nothing steps while the pointer is off the part pressed (the time keeps counting, so the repeat goes on when it comes back); the release steps nothing. A press on the label or the value text only focuses the stepper. The same rules hold for a mouse and a finger; only the focus differs, as for every widget. A stepper whose control would be narrower than 3 pixels (one for each part and one for the value) is refused when placed.
5. **Value text given by the game.** The stepper never writes a value text (empty by default) and never replaces the game's: the game sets it in its `onChanged` from the value (a `StringBuilder` it changes in place, without allocation). Unlike a `Slider`, whose value is an integer the widget can write, the stepper holds a real the game formats (decimals, unit, a name); the editor shows each real as the text it will write to the file.
6. **Look.** Each part is a filled rectangle in the track color of the theme with its sign, a bar of `scale` pixels thick (two crossed bars for the `+`), in the knob color (the disabled text color for a disabled stepper); the part pressed is inverted while the stepper is drawn pressed. The signs are rectangles of the `Shapes` of the screen, so no glyph of the game's font is needed (a font without `+` and `-` still works). No new theme setting; the value markers are not drawn. Updating and drawing allocate nothing.
7. **Implementation seams (package-private).** `Widget.hold(px, py)` makes one move of a held press (`false` by default; the stepper overrides it); `UiScreen` calls it once at the press and once per repeat instant while its captured widget is held, telling the listener after each change; the instants are counted by `DirectionRepeat.startPress()` and `updatePress(seconds)` with the delay and the interval of the held directions, so that a change of the times while held never takes a move back. No public signature other than `Stepper`'s changes.

## Options considered

### A: one `Stepper` widget with two parts (chosen)

One class, the rules of the value widgets (keys, repeat, clamping, one `onChanged` per change), a finger-sized part on each side. The inspector uses it for every number a slider cannot hold.

### B: two buttons and a label per number, assembled by the editor

No change of `ui`. Rejected: three widgets per parameter, a repeat of a held press that `Button` does not have, a focus that stops on each part, and the editor drawing what `ui` should offer (forbidden by [ADR-0335](0335-in-game-editor-for-developers-and-players.md)).

### C: a `Slider` with a `long` or `double` value and optional bounds

Rejected: a slider's meaning is its track between two bounds; a track without bounds has no position, and changing the type of `Slider` breaks the widgets and examples built on it.

### D: a number field typed with a keyboard

Rejected for touch: no keyboard on a phone in the engine's input model; kept out of phase E2 (a parameter that is not a number, a name or a path, stays a `Label` shown, not changed).

## Consequences

- **Positive consequences:** the inspector of [`../features/in-game-editor.md`](../features/in-game-editor.md) (batch 5) changes any number by touch, with the repeat of a held finger, from the same widgets as the menus; `OQ-274` is closed with no other widget needed.
- **Costs / constraints:** a `double` value whose sum is not rounded (documented); one more widget kind in the painter and the Javadoc of the screen; the `UiScreen` calls a no-op `hold` per step for the other captured widgets.
- **Impact on modules and APIs:** the new public type `Stepper` and the constants `NO_MIN` and `NO_MAX`; the package-private seams of decision 7; no signature of an existing public type changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `StepperTest` (keys, repeat, bounds, the parts under a mouse and a finger, the repeat of a held press, refusals), `StepperRenderTest` (the drawing, the pressed part, no allocation per update and frame), `StepperExampleTest`; the example `StepperExample`; the API index, the traceability, [`../features/ui-widgets.md`](../features/ui-widgets.md) batch 9 and [`../engine-features.md`](../engine-features.md). Android/DEX: shared code at the Java 21 level; only `java.lang.Math` (`clamp` on `double`, verified with `Slider`) and `Double` methods of API 1 are used.

## Validation

Accepted by the owner on 2026-12-11 ("all recommended", the owner decisions that open phase E2 of the editor): the answer to `OQ-274` and every choice of this ADR are decisions.
