# ADR-0465 — Several devices on one input state, editable bindings, gamepads

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-IN-001`, `REQ-IN-005`, `REQ-IN-010`, `REQ-IN-011`; added: `REQ-IN-012` (several devices on one state), `REQ-IN-013` (the keys added), `REQ-IN-014` (the controls of the game); kept: `REQ-IN-002` to `REQ-IN-004`, `REQ-IN-006` to `REQ-IN-009`
- Open questions resolved: none; opened: `OQ-280`, `OQ-281`
- Supersedes / superseded by: supersedes in part [ADR-0097](0097-input-device-contract-and-awt-keyboard-and-mouse.md) decisions 4 and 5 (a dropped event is lost, AWT keys by position, no code for the keypad), [ADR-0098](0098-input-analog-values-dead-zone-and-pointer-positions.md) decisions 2, 3 and 6 (`bind` with a sign or a dead zone, the constructors with a capacity), [ADR-0099](0099-input-focus-loss-hot-plug-players-and-recording.md) decision 1 (a dropped release of everything), [ADR-0121](0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md) decision 4 (slots counted from 1), [ADR-0122](0122-android-input-keys-touches-gamepads-and-back-key.md) decision 6 (`GAMEPADS`), [ADR-0351](0351-zoomed-world-view-mouse-wheel-and-zoom-keys.md) decision 11 (the position of a key on every platform) and [ADR-0353](0353-pinch-gesture-and-grim-hollow-pinch-zoom.md) decision 1 (`IntPredicate`)

## Context

The review of 2026-12-22 found that the usual wiring of a single player, every gamepad slot attached to one `InputState`, was wrong: the state kept one flag per code and one value per axis, so a second gamepad released a button the first one held, and the noise of an idle stick replaced the value of the one in use (INPUT-1). On Android, moving a stick released a D-pad that sends keys (INPUT-2). A release or a focus loss dropped by a full ring left a key held for ever (INPUT-7).

It also found that a game could read its bindings but not write them nor change one (INPUT-3), that gamepad slots counted from 1 on the desktop and from 0 on Android (INPUT-8), that `bind(action, code, sign)` read as two codes (INPUT-14), that ordinary keys had no code (INPUT-11), and that the documents promised keys by position on AWT, which only knows the letter a layout gives (INPUT-6).

## Decision

### The state

1. **Devices are told apart by their index.** A code is held while at least one device holds it: a press of a held code gives no edge, and the last release gives one. An axis takes, after the dead zone, the value of largest magnitude among the devices, the lowest index on a tie. `press`, `release` and `setAxis` called by the game itself count as one more device. Two devices of the same index on one state are not told apart.
2. **The controls of the game feed the actions.** `InputState.setHeld(Action, boolean)` holds a digital action and `setValue(Action, double)` gives an analog one, beside the bindings, such as the buttons a game draws on a touch screen. They are taken by the next `advance()`: a control computed from the pointers of a step acts at the next step. `getPressedCode()` does not see them.

### The events of a device

3. **What a drop loses is caught up.** After any dropped event but a move, the next event of the device that is posted first releases what the device holds, flags outside the pointers whose exit was dropped, and applies the disconnection and the connection that were dropped. A code still held on the platform counts from its next press. A call with nothing to post tries again; the SDL thread does so at each turn (`GamepadSlots.recover()`).
4. **The values of an axis are merged**, as the moves of a pointer were: while its event waits, a new value replaces the waiting one, so a stick cannot fill the ring in a slow frame.
5. **The hat of an Android gamepad posts its changes only**, so that a gamepad whose D-pad sends keys keeps its direction while a stick moves.

### Gamepads and adapters

6. **`Gamepads`** (`getGamepadCount()`, `getGamepad(slot)`) is implemented by `SdlGamepads` and `AndroidInput`. Slots count from `0`; the device index of the slot `s` is `s + 1`, `0` being the keyboard, the mouse or the touches.
7. **`AdapterDevice`** is the base of the device of an adapter: `AwtInput`, `GlfwInput` and `AndroidInput` keep their listener and their table of codes. A device without pointer needs no conversion: `DeviceEvents(Inbox)`, `(Inbox, PointerConversion)` and `(Inbox, int index, boolean connected)`; only the constructor of five arguments takes a capacity.

### Bindings

8. **One method per meaning.** `BindingsBuilder.bind(action, codes...)` for the sign `1`, `bindNegative(action, codes...)` for `-1`, `bindAxis(action, axis, sign, deadZone)`.
9. **A table can be edited and saved.** `BindingsBuilder(Bindings)` starts from a table, `unbind(action, code)` and `clear(action)` remove; `Bindings.getActions(code)` finds the actions that share a code; `Bindings.write(JsonWriter)` writes a file that `read` gives back equal; `Bindings.read(root, defaults)` takes from the defaults the actions that the file does not declare.
10. **`Action.digital(id, name)` and `Action.analog(id, name)`** create an action without its kind as an argument.

### Codes

11. **Forty-one keys are appended after the existing ones, which keep their values** (`0x014A` to `0x0172`): `NUMPAD_0` to `NUMPAD_9`, `NUMPAD_DECIMAL`, `NUMPAD_DIVIDE`, `NUMPAD_MULTIPLY`, `NUMPAD_ENTER`, `COMMA`, `PERIOD`, `SLASH`, `SEMICOLON`, `APOSTROPHE`, `BRACKET_LEFT`, `BRACKET_RIGHT`, `BACKSLASH`, `GRAVE`, `CAPS_LOCK`, `PRINT_SCREEN`, `PAUSE`, `MENU`, `SUPER_LEFT`, `SUPER_RIGHT` and `F13` to `F24`. A code of the keypad does not depend on the num lock. The num lock, the scroll lock and the equal key of the keypad have no code, and the menu key of Android stays with the system (ADR-0122).
12. **What a key code names.** Keys are named by their position on a US layout. On another layout GLFW gives the position, AWT gives the key that types the letter, and Android gives the key code of the system, which is the position unless its keyboard layout maps the keys again. A game lets its player change the keys, and prefers for its defaults the keys that no layout moves, such as the arrows.
13. **The kind of a code is asked, not parsed**: `InputCodes.isKey`, `isPointer`, `isGamepad` beside `isAxis`, and `getShortName(code)`, the name without its prefix.

### Gestures

14. **`PointerFilter`** replaces `java.util.function.IntPredicate` in `PinchGesture.update(state, filter)`, as ADR-0037 asks; `update(state)` lets every pointer take part.

## Options considered

- **One `InputState` per device, merged by the game.** Rejected: it moves the rule to each game; the state already merges the bindings of an action.
- **Several gamepads refused on one state.** Rejected: it is how a single player plays with any gamepad, and what the examples teach.
- **The state swept at each step for the keys no longer held.** Rejected: the state does not know what the platform holds; the next event of the device does.
- **Slots counted from 1 everywhere, as the device index.** Rejected: a loop over a count starts at `0`, and a slot is not an index.
- **AWT keys by position.** Not possible: AWT gives no scan code in its public API.
- **An axis bound to a digital action.** Refused by ADR-0098 decision 2; kept as a question of the owner (`OQ-280`).

## Consequences

- **Positive consequences:** any number of gamepads plays for one player; no input stays stuck; a key menu saves what the player chose with two calls.
- **Costs / constraints:** `bind(action, code, -1)` of an older game still compiles, as two codes, and fails at the build of the table with "Unknown input code": a migration searches the calls. A saved table that names `KEY_W` puts it on another key of a French keyboard on GLFW and on AWT. On Android, a lost disconnection waits for the next event of its slot. An Android gamepad that sends its triggers as keys only has none, as the Javadoc of `AndroidInput` states. Android now consumes the keys that have a code since decision 11.
- **Impact on modules and APIs:** `input-api`, `input-awt`, `input-glfw`, `input-sdl`, `input-android`; `examples` and `showcase` follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `InputStateDevicesTest`, `InputDeviceContract.testSharedState` (every adapter), `DeviceEventsOverflowTest`, `GamepadSlotsTest.testRecover`, `BindingsEditTest`, `InputStateGameTest`, `AdapterDeviceTest`, `InputCodesTest.testKinds`, `KeyCaptureExampleTest.testSaveAndLoad`, `AndroidGamepadsTest.testHatKeepsDirectionKeys`. No new JDK or Android API.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. The forty-one keys and their names are accepted as they are. Left to the owner: `OQ-280` (a stick or a trigger on a digital action), `OQ-281` (the character printed on a key). Not checked in this batch: the key codes of a remapped keyboard layout on an Android device.
