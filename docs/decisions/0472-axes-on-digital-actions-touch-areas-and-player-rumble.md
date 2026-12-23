# ADR-0472 — Axes on digital actions, touch areas, the character of a key and the rumble of a player

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of OQ-280 to OQ-322: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-IN-001`, `REQ-IN-002`, `REQ-IN-004`, `REQ-IN-006`, `REQ-IN-007`, `REQ-IN-014`; added: `REQ-IN-015` (the character of a key); kept: `REQ-IN-003`, `REQ-IN-005`, `REQ-IN-012`
- Open questions resolved: `OQ-280`, `OQ-281`, `OQ-312`, `OQ-321`
- Supersedes / superseded by: supersedes in part [ADR-0098](0098-input-analog-values-dead-zone-and-pointer-positions.md) decisions 2 and 3 (an axis and the sign `-1` refused on a digital action; the object of a binding always with a `deadZone`), [ADR-0465](0465-several-devices-on-one-input-state.md) decision 2 (a control computed from the pointers acts at the next step: still true of `setHeld` and `setValue`, not of the touch areas), [ADR-0122](0122-android-input-keys-touches-gamepads-and-back-key.md) decision 4 (`BUTTON_L2` and `BUTTON_R2` not read), [ADR-0129](0129-glfw-input-adapter-and-lwjgl-input-listener.md) decision 5 (`input-glfw` loads no LWJGL class) and [ADR-0202](0202-gamepad-rumble-and-android-vibration.md) decision 5 (the shared `Rumbles` of the showcase); completes ADR-0465 decisions 3 and 12

## Context

The review of 2026-12-22 left four input questions to the owner. A stick or a trigger could not be bound to a digital action, so each game wrote its own threshold and edges (INPUT-4). A key menu printed the name of a position, `W` for the key that prints `Z` on a French keyboard (INPUT-6). Each game wired the rumble and the gamepad of its player, and three implementations of on-screen buttons existed, each with its own hit test (USE-14, USE-26). A game numbered its actions by hand and repeated their list for the reader of the bindings (INPUT-15).

Three to-dos of the review were left too: a desktop game had to catch the exception of a machine where SDL does not start (USE-5), an Android gamepad that sends its triggers as keys only had no trigger (INPUT-17), and a disconnection dropped by a full queue on Android waited for the next event of a gamepad.

## Decision

### Axes on digital actions (`OQ-280`)

1. **An axis binds to a digital action with a half and a threshold.** `BindingsBuilder.bind(action, axis)` takes the positive half (right, down, a trigger), `bindNegative(action, stickAxis)` the negative one (left, up), both at `Bindings.DEFAULT_THRESHOLD` (`0.5`); `bindThreshold(action, axis, sign, threshold)` gives another threshold, in `(0, 1]`. A trigger has no negative half, and a button still takes the sign `1` only on a digital action.
2. **A pushed half axis is a held code.** It holds the action from the threshold on and releases it under `0.8` times the threshold, so a stick kept at the threshold does not flicker. The value compared is the raw one, without dead zone, of the device that pushes it the furthest. The edges are those of a button.
3. **The bindings file states it the same way**: `"GAMEPAD_AXIS_RIGHT_TRIGGER"`, `"-GAMEPAD_AXIS_LEFT_Y"`, or `{"code": "GAMEPAD_AXIS_RIGHT_TRIGGER", "threshold": 0.75}`. An object has exactly one of `deadZone` (an analog action) and `threshold` (a digital one). The version stays `1`: every file valid before stays valid.
4. **The capture of a settings menu sees an axis**: `InputState.getPushedAxis()` and `getPushedSign()` give the first axis pushed in the step at the default threshold, beside `getPressedCode()`; `Bindings.getSign(action, code)` tells which half is bound.

### The actions of a game (`OQ-321`)

5. **`ActionSet`** gives each action the next identifier (`digital(name)`, `analog(name)`) and their list (`getActions()`) for `Bindings.read` and `BindingsLoader`. It is an object of the game: the engine keeps no list, as ADR-0020 asks. The order of the calls gives the identifiers, so the two sides of a network game make the same calls.

### The character of a key (`OQ-281`)

6. **`InputDevice.getKeyCharacter(code)`** gives what a key prints under the layout of the player, a letter in upper case, or `null` when the device does not know: `GlfwInput` asks `glfwGetKeyName` on the runtime thread, `AwtInput` answers for the letters only, every other device gives `null`. A menu falls back on `InputCodes.getShortName(code)`. A key of the numeric keypad gives `null`.

### Players and touch screens (`OQ-312`)

7. **`Player` rumbles its devices**: `rumble(low, high, seconds)`, `stopRumble()`, `setRumble(boolean)` for the choice of the player and `isRumbleEnabled()`. **`isGamepadConnected()`** tells whether an assigned device of index `1` or more is connected.
8. **`TouchAreas`**, one per state (`InputState.getTouchAreas()`), holds an action while a finger is on a rectangle of the logical frame: `add(action, x, y, width, height)`, `addNegative` for `-1` on an analog action, `setBounds`, `setEnabled` for all of them or for one, `isHeld(area)` to draw the control, `find(x, y)`. The drawing stays in the game. The areas are taken by the `advance()` that takes the positions of the pointers, without a step of delay, and a tap shorter than a step gives both edges.

### To-dos of the review

9. **`SdlGamepads.openOrNone(platform, inbox, log)`** gives an adapter without slot, with a warning in the log, where SDL does not start: a game runs the same code. The constructors still throw.
10. **Android: a gamepad that has none of the four trigger axes** gives `0` or `1` on `GAMEPAD_AXIS_LEFT_TRIGGER` and `RIGHT_TRIGGER` from its keys `BUTTON_L2` and `BUTTON_R2`, which are then consumed. The trigger keys of the other gamepads are passed on, as before.
11. **Android: what a gamepad slot could not post is posted again at every event of the window**, a key, a touch or a focus change included (`AndroidGamepads.recover()`), so that a lost disconnection does not wait for another gamepad.

## Details chosen by the batch

- The release at `0.8` times the threshold, not at the threshold minus a constant: a small threshold would never be released.
- `bindThreshold` beside `bindAxis`, not one method whose number means a dead zone or a threshold.
- Both halves of one axis on one action are refused: a code is bound once per action, as ADR-0098 decision 2 says.
- The capture uses the default threshold, whatever the bindings say; an axis let go and pushed between two deliveries is lost, since an adapter merges the values of an axis (ADR-0465 decision 4).
- New messages: `A button of a digital action takes the sign 1 only: `, `A trigger has no negative half: `, `Dead zone applies to analog actions only: `, `Threshold applies to axes only: `, `Threshold applies to digital actions only: `, `Threshold must be in (0, 1]: `, `A binding object takes either a dead zone or a threshold`.
- `getKeyCharacter` gives a `String` or `null`, not an `Optional`; on AWT the digits and the punctuation give `null`, since AWT does not tell the layout.
- `Player.rumble` checks its arguments even without a device and with the rumble off.
- The touch areas are off until the game turns them on (`setEnabled(true)`): a mouse is a pointer inside the frame too.
- A left or top edge belongs to its area, a right or bottom one does not: two neighbors are never held by one finger.
- The areas held on one analog action are added up and clamped to `[-1, 1]`: left and right together give `0`. An action that the bindings do not declare is refused when its area is added.
- `openOrNone` logs `No gamepad library: the game runs without gamepads`, with the cause.
- On Android the kind of the triggers is read when the gamepad takes its slot, for both triggers together.

## Options considered

- **Keep the refusal of an axis on a digital action, the game calling `InputState.setHeld`** (option B of `OQ-280`). Not taken by the owner: one step later, and the threshold and the edges written by each game.
- **The `Player` methods without the touch areas** (option B of `OQ-312`). Not taken: the three hit tests would stay.
- **An axis returned by `getPressedCode()`.** Rejected: its callers expect a button.
- **A static set of actions kept by the engine.** Rejected: ADR-0020 allows no static mutable state.

## Consequences

- **Positive consequences:** "jump on the right trigger" and "menu up with the left stick" are lines of the bindings file; a control drawn on a touch screen acts in the step of the touch; the showcase deletes `Rumbles` and the hit test of `TouchButtons`.
- **Costs / constraints:** a code that relied on the refusal of an axis on a digital action no longer gets it. `input-glfw` makes one GLFW call. In Fox Hop the left stick now moves in the menu, and runs from `0.15` on its horizontal axis.
- **Impact on modules and APIs:** `input-api`, `input-awt`, `input-glfw`, `input-sdl`, `input-android`; `examples` and `showcase` follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** new: `InputStateAxisHoldTest`, `ActionSetTest`, `PlayerRumbleTest`, `TouchAreasTest`, `StickMenuExampleTest`, `BindingsTest.testReadThreshold`, `InputDeviceContract.testKeyCharacter`, `SdlGamepadsTest.testOpenOrNone`, `AndroidGamepadsTest.testTriggerKeys` and `testRecover`, `AndroidRouterTest.testTriggerKeys`. The shared code uses no new JDK API; `input-android` calls `InputDevice.getMotionRange(int)` (API 9).

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. The Android part was compiled and its JVM tests run outside Gradle: the build, the lint and the emulator run are those of the pull request. That a gamepad with trigger keys only reports no trigger axis comes from the review, not from a device.

Left as they are in the showcase:

- its actions are `static final` constants, so it does not use `ActionSet`: a static set would be the static mutable state decision 5 avoids;
- its key menus (`KeySlots.label`) print the names of the codes: they build their labels without a device;
- the gamepad directions of Pearl Puff take the dominant axis of the stick, which two independent half axes do not give.
