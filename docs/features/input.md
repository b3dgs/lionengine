# Input actions

The game logic reads actions ("jump", "move") instead of devices, and every press is seen by exactly one update step, on the desktop and on Android.

- State: Available
- Modules: `input-api`, `input-awt`, `input-glfw`, `input-sdl`, `input-android`
- Requirements: `REQ-IN-001` to `REQ-IN-021`, `REQ-MP-001`, `REQ-DET-001`
- Decision records (the reasons, opened by number): ADR-0018, ADR-0024, ADR-0035, ADR-0037, ADR-0038, ADR-0040, ADR-0046, ADR-0096, ADR-0097, ADR-0098, ADR-0099, ADR-0111, ADR-0121, ADR-0122, ADR-0129, ADR-0159, ADR-0161, ADR-0163, ADR-0202, ADR-0205, ADR-0351, ADR-0353, ADR-0393, ADR-0465, ADR-0472, ADR-0487, ADR-0519, ADR-0528, ADR-0550, ADR-0551

## What it does

- Reads the keyboard, the mouse, the touches and the gamepads as codes of the engine, bound to digital or analog actions that the game names. The bindings are built in code or read from a file, edited and written back.
- Gives per step the state and the edges of each action, the analog values, the pointers in pixels of the logical frame, the characters typed and erased, the text an input method composes, the edits of a text with a caret, the first button pressed or axis pushed (for a key menu) and the devices plugged and unplugged.
- Serves several players, each with its devices and its bindings, and several devices on one player.
- Holds actions from areas, sticks and slides of a touch screen, those of the two thumbs laid out by the engine, reads the gestures of one finger and of two, and rumbles the gamepads and the phone.
- Records the actions of a step as plain values and replays them (ADR-0024, ADR-0038); a whole run is in [`replay.md`](replay.md).

## Rules

### Codes

- A code is an `int` constant of the engine; no platform key code leaves an adapter. Ranges: `Key` from `0x0100` to `0x0172` (115 keys), `PointerButton` from `0x0200` (`LEFT`, also a touch, `RIGHT`, `MIDDLE`, `WHEEL_UP`, `WHEEL_DOWN`), `GamepadButton` from `0x0300` (`A`, `B`, `X`, `Y` by position, the shoulders, the clicks of the sticks, the D-pad, `START`, `BACK`), `GamepadAxis` from `0x0400` (`LEFT_X`, `LEFT_Y`, `RIGHT_X`, `RIGHT_Y` in `[-1, 1]`, Y down; `LEFT_TRIGGER`, `RIGHT_TRIGGER` in `[0, 1]`). A new code is appended, so that the others keep their values.
- The name of a code in a file is its prefix (`KEY_`, `POINTER_`, `GAMEPAD_`, `GAMEPAD_AXIS_`) and its constant, case-sensitive: `KEY_SPACE`, `GAMEPAD_AXIS_LEFT_X`. `InputCodes.getShortName` gives the constant alone.
- `InputCodes.getLabel(code)` is the text of a code in a menu of the keys: its short name with spaces (`PAGE UP`, `LEFT X`), but `+` for `EQUAL`, `-` for `MINUS`, `NUMPAD +` and `NUMPAD -` for the add and subtract keys of the keypad, `LB` and `RB` for the shoulders, `LT` and `RT` for the triggers, `LS` and `RS` for the clicks of the sticks (`REQ-IN-017`). It is in English and in capitals in every language of a game; two devices may give the same one, such as the key and the pointer button `LEFT`. It may be a new text at each call: a menu asks it when it opens or when a key changes.
- What a key code names is the position of the key on a US keyboard on GLFW, the letter typed on AWT, the key code of the system on Android. The keypad has the same codes whatever the num lock.
- On the desktop, AWT and GLFW give a code to the letters, digits, arrows, editing keys and modifiers, the numeric keypad, the punctuation, caps lock, print screen, pause, menu, the two super keys and `F1` to `F24` (`REQ-IN-013`). Num lock, scroll lock and, on GLFW, the equal key of the keypad, the two extra keys of a non-US keyboard and `F25` have none.
- `InputDevice.getKeyCharacter(code)` gives what a key prints under the layout of the player, a letter in upper case. GLFW answers for every key that prints a character, but those of the keypad; AWT for the letters only; every other device and key gives `null`, and a menu then prints the label of the code (`REQ-IN-015`).

### Actions and bindings

- `Action(id, name, kind)`: the id in `[0, 255]`, kept dense because it indexes tables; the name used by the file, not blank; the kind `DIGITAL` or `ANALOG`. An `ActionSet` numbers the actions of a game from `0` and refuses a name given twice.
- `Bindings` are immutable. Several codes may be bound to one action and one code to several actions; the same code twice on one action is refused, whatever its sign.
- `bind` binds with the sign `1`, `bindNegative` with `-1`. On a digital action, `-1` is only for a stick axis, whose negative half it reads.
- `bindAxis(action, axis, sign, deadZone)`: an axis of an analog action, dead zone in `[0, 1)`, `0.15` by default (`Bindings.DEFAULT_DEAD_ZONE`).
- `bindThreshold(action, axis, sign, threshold)`: an axis of a digital action, threshold in `(0, 1]`, `0.5` by default (`Bindings.DEFAULT_THRESHOLD`).
- `BindingsBuilder(Bindings)`, `unbind`, `clear` edit; `Bindings.write` writes the file, `read(root, defaults)` reads it over the defaults: an action the file does not name keeps its default bindings.
- `InputState.setBindings` keeps the held codes; the edges the change causes are seen at the next step.

### The step

- The events of the devices arrive through the inbox (ADR-0040). `InputState.advance()` runs once per update step, before the update of the scene; what the step reads does not change until the next one.
- A digital action is down while one of its codes, axes or touch areas, or the game itself, holds it. `wasPressed` and `wasReleased` belong to exactly one step: the first one after the event. With no step in an iteration they wait. A press and a release before the same step give both edges with `isDown` false.
- Key repeat, and the release of a code that is not held, are ignored.
- `getPressedCode()`: the first button pressed since the step before, in order of delivery, bound or not (a key, a pointer button, a gamepad button, never an axis), else `InputState.NO_CODE`. It belongs to one step, so the press that opens a capture is not the one captured (ADR-0111).
- `getPushedAxis()` and `getPushedSign()`: in the same way, the first half of an axis pushed as far as `0.5`, counted again only after it fell under `0.4`.
- `setHeld(action, down)` and `setValue(action, value)` are the controls of the game itself, seen at the next step beside the bindings; a value is clamped to `[-1, 1]` (`REQ-IN-014`).

### Axes and analog values

- A digital action bound to an axis is held from the threshold on, until the value falls under `0.8` times the threshold. The raw value is compared, without a dead zone.
- `getValue(action)` is computed at `advance()`: the value of largest magnitude among the bindings, the touch areas and `setValue`; the first binding on a tie. A button gives its sign while it is held.
- The dead zone of a stick is radial: at or under it the value is `0`; above it the magnitude is rescaled to `[0, 1]`, capped at `1`, in the direction of the stick. A trigger does the same on its own value.
- With several devices on one state, told apart by `getIndex()`, a code is held while one of them holds it, and an axis takes the largest magnitude after the dead zone of each device (`REQ-IN-012`).

### Pointers

- Ten pointers (`InputState.POINTERS`); the mouse is pointer `0`. A pointer starts at `(0, 0)`, outside.
- An adapter posts positions in pixels of the device; they become pixels of the logical frame when the event is delivered, by the presentation geometry of the platform (ADR-0046). A position beyond the presented frame is flagged outside. World positions come from the camera (`REQ-CAM-007`).
- The moves of one pointer that wait for their delivery are merged into the last one, as are the values of one axis (ADR-0161). A move that follows an exit or a change of connection is a new event.

### Mouse wheel

- `DeviceEvents.wheel(notches)`, positive toward the player: each whole notch is a press and a release of `WHEEL_DOWN` or `WHEEL_UP`, so the step sees both edges and the code not down. The notches before one step give one edge.
- Fractions add up in one direction until a whole notch (within `1e-9`); a turn the other way, a release of everything or a change of connection drops them.
- The engine binds nothing to the wheel nor to the zoom keys (`MINUS`, `EQUAL`, `NUMPAD_ADD`, `NUMPAD_SUBTRACT`): the zoom commands are the game's (ADR-0351).

### Typed text

- `InputState.getTypedText()`: the characters typed since the step before, as code points, once, in order, with the layout and the modifiers applied and the repeats of a held key included. They wait when no step runs.
- At most 64 characters wait (`TypedText.CAPACITY`); the others are dropped and counted.
- A control character (backspace, enter, tab) or half a surrogate pair is never typed text: `TypedText.isTypable`. A keyboard gives typed text, and so do the input method and the on-screen keyboard while the `TextEntry` of the platform is started ([`platform-and-rendering.md`](platform-and-rendering.md)); an adapter posts it with `DeviceEvents.type`, a gamepad never does. Enter is read as a `Key` code. A focus loss keeps the characters that wait.
- `getErasedCount()` is the number of characters to erase from the end of the text before those of the step are added; `applyTo(builder)` does both, by code points. Erasing first removes the characters that wait. The backspace key erases at its press and at each of its repeats, where the system repeats it, and is still pressed as `Key.BACKSPACE`; the on-screen keyboard clicks the keys of its enter and backspace. A game reads the count or the key, never both.
- `InputState.getComposition()` is the text the input method composes: `isActive()`, `getText()` and `getCaret()`, the index of the `char` before which the caret stands. It is no typed text: the game draws it after its own, and the characters accepted come as typed text in the step where it empties. It lasts from step to step until the input method changes it, and empties when the device releases everything.

### Text edits

- `InputState.getTextEdits()`: what the player did to a text with a caret since the step before, in order: `getKind(i)` is a `TextEdit`, `getValue(i)` the character typed or the number erased, `getText(i)` the text pasted, `isSelecting(i)` tells that shift was held. The `TextField` of `ui` reads them ([`ui-widgets.md`](ui-widgets.md)); a game reads them or the typed text, fed by the same events, never both. At most `TextEdits.CAPACITY` (128) wait for a step, the next ones dropped.

| `TextEdit` | Keys, whatever the bindings |
|---|---|
| `TYPE`, `ERASE` | the typed text and the erasing above |
| `LEFT`, `RIGHT`, `DELETE` | the arrows and the delete key, their repeats included |
| `WORD_LEFT`, `WORD_RIGHT` | an arrow with control or alt |
| `START`, `END` | home and end, or an arrow with a system key (Command) |
| `SELECT_ALL`, `COPY`, `CUT`, `PASTE` | control or a system key, without alt, and the key that types `A`, `C`, `X`, `V` under the layout of the player |
| `ACCEPT`, `CANCEL` | an enter key; escape, or the back key of a phone |

- A repeat is no press for the actions. While an input method composes, the keys belong to it and give no edit.
- A paste arrives while the `TextEntry` of the platform is started only; a web page and the on-screen keyboard of a phone paste by themselves, too.
- For the author of an adapter: `DeviceEvents.repeat(code)`, or a press of a code already held, `paste(text)`, and `setTextSource(source)`, a `TextSource` giving the character of a key and the text of the clipboard. Without a source, the letters are those of a US keyboard.
- On iOS the letters are read by position, and a held arrow does not repeat.

### Devices

- An `InputDevice` is created detached. `attach(state)` attaches it to this state alone and detaches it from every other; `share(state)` attaches it to one more state, and each state sees every event under its own bindings.
- `detach(state)` leaves one state, `detach()` all of them: what the device holds there is released, its pointers are flagged outside and its later events are dropped. A code held at the attachment counts from its next press.
- `getIndex()` is constant, in `[0, 16)`: `0` for the keyboard with the mouse or the touches, `slot + 1` for a gamepad.
- Losing the focus releases every code the device holds and sets its axes to `0`, with the released edges at the next step; the device stays attached and the pointers keep their positions. A key still held counts from its next press.
- `wasConnected(index)` and `wasDisconnected(index)` belong to one step. A disconnection first releases what the device holds and flags its pointers outside; a disconnected device posts nothing.
- `Gamepads` (`getGamepadCount()`, `getGamepad(slot)`) has its slots from `0` on every platform. A gamepad takes the lowest free slot and keeps it while it is connected.

### Players

- A `Player` owns an `InputState` and the devices assigned to it. `assign(device)` gives a device to this player alone and takes it from the others; `share(device)` gives it to this player too, for two players on one keyboard, and `unassign(device)` leaves the others theirs. The game advances the state of each player once per step.
- `isGamepadConnected()` tells whether a connected device of an index above `0` is assigned.
- `rumble` drives every assigned device that can; `setRumble(false)` stops the rumble and mutes the player (`isRumbleEnabled()`, true at first).

### Touch areas, sticks and gestures

- `InputState.getTouchAreas()` holds rectangles in pixels of the logical frame. An area holds its digital action, or gives `1` or `-1` (`add`, `addNegative`) to its analog action, while a pointer inside the frame is on it, from the step of the touch. The areas of one analog action add up, clamped to `[-1, 1]`. An area holds nothing while the bindings do not declare its action.
- The areas are off until `setEnabled(true)`; one area is hidden with `setEnabled(area, false)`. The left and top edges belong to a rectangle, the right and bottom ones do not. `find(x, y)` gives the first usable area, or `TouchAreas.NONE`.
- `addStick(horizontal, vertical, x, y, width, height)` adds a `TouchStick` over one or two analog actions, one of them possibly `null`. A finger that lands in its zone, on no area, moves the knob until it is lifted, even out of the zone, and holds no area meanwhile; a finger that slides in does not take it. The value is the way from the center over the radius (half the smaller side of the zone, `setRadius`), at most `1`, rescaled past a radial dead zone of `0.15` (`setDeadZone`). `setFloating(true)` puts the center where the finger lands. Its value adds up with the areas of the same action.
- `TouchStick.setFollowing(true)` makes the center follow a finger that goes past the radius, so that the way back stays one radius long. `setUpright(true)` makes the vertical value positive up instead of down. `getPull()` is the way of the finger over the radius, not capped: a game may run past `1`.
- `addSlide(press, x, y, width, height)` adds a `TouchSlide`: a finger that lands in its zone, on no area, holds the action of the press, then the action of a direction (`setAction(SwipeDirection, action)`) once it went `setDistance` (`16` pixels) that way, until it slides another way or is lifted. `setPressDelay(steps)` makes the press wait, so that a slide never presses first; a finger lifted before presses for one step. A new finger takes the control. An action is down for one step at least.
- `setReach(area, x, y, width, height)` makes an area held from a larger place than its bounds, which stay what is drawn.
- `setBorders(true)` counts the fingers beside the picture, in the borders of a wide screen: they hold the areas, the sticks and the slides whose zone goes past the frame, and `isPointerTouching(pointer)` is true. `isPointerInside` stays false there. Off at the creation.
- `setRest(x, y)` of a `TouchZone`, the common part of a stick and a slide, is where it is drawn while no finger holds it.
- The package `input.touch` holds what an action game builds over them (ADR-0640), so that a finger never covers what it plays:
  - `Thumbs(state, width, height)` lays out the two thumbs, each on its half of the screen with the border beside it, and turns the borders on: `addStick` floats and follows, `addSlide` acts. `setTop` leaves a band at the top, `setLeftHanded(true)` swaps them, `resize` follows a new frame.
  - `TouchDrag(gain)` gives the move of a finger in the step, times the gain, wherever it landed; another finger goes on without a jump.
  - `TouchSwipes(distance)` gives a turn (`getTurn`) as soon as the finger went the distance (`12` pixels) that way, from its landing or its last turn.
- A pointer touches while it is inside the frame, and pointer `0` only with `PointerButton.LEFT` held too, so that a mouse that hovers takes no stick and starts no gesture of one finger.
- `TouchAreas.isFree(pointer)` tells a finger on no control, by its place, and that holds no stick: the filter to give to the gestures.
- `TouchGesture.update(state, filter, stepSeconds)` runs once per step, after `advance()`, and follows one finger, from its landing alone among those the filter accepts:
  - `wasTapped()` when it is lifted without a drag nor a long press, a tap shorter than a step included; `getTapCount()` counts the taps that land within `0.3` s and 4 slops of the last one. The first tap of two is given at once.
  - `wasLongPressed()` once, after `0.5` s without a drag; a drag may follow.
  - `isDragging()` past the slop, `6` pixels: `getMoveX()` and `getMoveY()` are the move of the step, the first one from the landing.
  - `getSwipe()` at the step a drag ends at `200` pixels per second or more, the nearest of the four sides; `getVelocityX()` and `getVelocityY()` are the speed smoothed over about `0.04` s.
  - A second finger cancels it, without an end; the next gesture waits for a new landing.
- `PinchGesture.update(state, eligible)` runs once per step, after `advance()`. A pinch starts when exactly two pointers inside the frame pass the filter, the lower index first; the filter is asked only while no pinch runs. A third finger is ignored. When one of the two leaves the frame or is lifted the pinch ends, and no other starts in that step.
- `getScale()` is the distance over the distance of the last scale given, once the change reaches the dead zone, `2` pixels by default (`PinchGesture.DEFAULT_DEAD_ZONE`), and `1` otherwise. A distance under `1` pixel counts as `1`. `getCenterX()` and `getCenterY()` are the middle of the fingers, `getMoveX()` and `getMoveY()` its move in the step. `getRotation()` is the turn since the last one given, in degrees, counter-clockwise on screen, once the fingers moved around each other by the dead zone. It knows no zoom and has no code (ADR-0353).

### Rumble

- `rumble(low, high, seconds)`: `low` for the heavy, low-frequency motor, `high` for the light, high-frequency one, each in `[0, 1]`; the duration in `(0, 10]` seconds (`InputDevice.MAX_RUMBLE_SECONDS`). A value outside is refused on every device, even one without a motor.
- A new call replaces the rumble that runs; two intensities of `0` stop it. A device with one motor takes the larger intensity. A device that cannot rumble (`canRumble()`) ignores the call, and so does a device without the focus.
- The rumble stops at a focus loss, a disconnection, a detachment and a close. Attaching a device to a state it did not have stops its rumble; attaching it to one of the states that share it does not.

### Recording

- `InputState.capture(frame)` copies the actions of the step into an `ActionFrame`: down, pressed and released of each digital action, the value of each analog one. `advance(frame)` advances from a frame instead of the devices. The pending edges of the actions are consumed; the pointers, the typed text, the first press and the connections still come from the devices.
- A frame and a state must declare the same actions.

### When the inbox is full

- `DeviceEvents` posts through a ring of 1,024 events (`DeviceEvents.DEFAULT_CAPACITY`). An event that does not fit is dropped and counted (`getDroppedCount()`).
- After a drop other than a move, the next event of the device first releases what it holds and applies the exits, the disconnection and the connection that were dropped, so that nothing stays held.

### Adapters

- `AwtInput` listens to the canvas of a platform with `AwtSurface`, from its creation, and turns the focus traversal keys off so that `TAB` reaches the game. Left and right modifiers are told by the location of the key, left when it is unknown; `ALT_GRAPH` is the right `ALT`; the main-row key posted as plus is `EQUAL`. A horizontal turn that AWT sends as a wheel event counts as vertical.
- `GlfwInput` listens through `LwjglInputListener`, the hook of `platform-lwjgl`: no repeat, no key without a token, the horizontal scroll dropped. The input of a frame reaches the steps of that frame.
- On AWT and GLFW, the mouse buttons beyond the three first are dropped, and so are the keys without a code.
- `SdlGamepads` reads the desktop gamepads with SDL3, without a window: 4 slots by default, 1 to 15. When every slot is taken, up to 16 more gamepads wait in the order they came and take the next slot freed.
  - Sticks are scaled from `[-32768, 32767]` to `[-1, 1]`, triggers from `[0, 32767]` to `[0, 1]`. The guide button, the paddles, the touchpad and the joysticks without a gamepad mapping are dropped.
  - Without the focus, buttons and axes are dropped; a focus loss releases the slots even when the focus is back before the thread sees it.
  - `openOrNone(platform, inbox, log)` gives an instance without a slot, with a warning in the log, where SDL does not start: the game runs without gamepads.
- `AndroidInput` is one device for the keys and the touches, and has 15 gamepad slots.
  - A touch takes the lowest free pointer index. Pointer `0` is also `PointerButton.LEFT`. The end of a touch flags its pointer outside; a cancelled gesture ends every touch.
  - A gamepad connects at the message of the system or at its first event. The hat is the D-pad, from `0.5` on; a stick leaves alone a D-pad that sends keys. A gamepad without trigger axes gives `0` or `1` from its trigger keys.
  - The back key is `Key.BACK`. It closes the game unless the attached state binds it. The keys without a code, the menu key included, stay with the system.
  - Android reads no wheel.

### Refusals

- An argument out of its range, an action that the state does not declare or of the other kind, and a code that is not one are an `IllegalArgumentException`: `Action not declared in the bindings: `, `Action not digital: `, `Action not analog: `, `Unknown input code: `, `Frame of other actions than the bindings: `, followed by the value.
- An error of a bindings file is a `DefinitionException` with its file, line, column and JSON path: `Unknown input code name: `, `Code bound twice to the action: `, `A trigger has no negative half: `, `Dead zone must be in [0, 1): `, `Threshold must be in (0, 1]: `, `A binding object takes either a dead zone or a threshold`, `Action not declared by the game`, `Missing value`.

## API

Signatures: [`input-api`](../agent-pack/api/lionengine-input-api.txt), [`input-awt`](../agent-pack/api/lionengine-input-awt.txt), [`input-glfw`](../agent-pack/api/lionengine-input-glfw.txt), [`input-sdl`](../agent-pack/api/lionengine-input-sdl.txt), [`input-android`](../agent-pack/api/input-android.txt).

| Type | Role | Example |
|---|---|---|
| `Action`, `ActionSet`, `Bindings`, `BindingsBuilder`, `BindingsLoader` | what the game reads and its bindings | `InputExample`, `StickMenuExample` |
| `Key`, `PointerButton`, `GamepadButton`, `GamepadAxis`, `InputCodes` | the codes, their names and their labels | `KeyCaptureExample` |
| `InputState`, `ActionFrame` | the state of a step, recording and replay | `InputExample`, `PlayersExample` |
| `Player`, `Gamepads`, `InputDevice` | devices of a player, rumble | `PlayersExample`, `SharedKeyboardExample`, `GamepadDesktop`, `GamepadLwjgl` |
| `TypedText`, `Composition` | the characters typed and erased, the text composed | `NameEntryExample` |
| `TextEdits`, `TextEdit` | the edits of a text with a caret | `TextFieldExample` |
| `TouchAreas`, `TouchStick`, `TouchSlide`, `TouchZone` | controls of a touch screen | `ScreenPadExample`, `TouchControlsExample`, `ThumbsExample` |
| `Thumbs`, `TouchDrag`, `TouchSwipes` of `input.touch` | the thumbs of an action game | `ThumbsExample` |
| `TouchGesture`, `SwipeDirection`, `PinchGesture`, `PointerFilter` | gestures | `TouchControlsExample`, `PinchZoomExample` |
| `AwtInput`, `GlfwInput`, `SdlGamepads`, `AndroidInput` | the adapters | `InputDesktop`, `InputLwjgl`, `GamepadDesktop`, `TouchTargetsAndroid` |
| `DeviceEvents`, `AdapterDevice`, `PointerConversion`, `TextSource` | for the author of an adapter | none |

The launchers give a game its built-in device and its gamepads: `GameContext.getDevice`, `getGamepads`, `addInput` (ADR-0487).

## Files and formats

`lionengine.bindings`, version 1: `actions`, an object from the name of an action to an array of bindings. Without defaults, every action of the game is required; an empty array leaves an action unbound. A binding is:

- the name of a code, with a leading `-` for the sign `-1`: `"KEY_RIGHT"`, `"-KEY_LEFT"`;
- or an object with `code` and either `deadZone` (analog action) or `threshold` (digital action): `{"code": "GAMEPAD_AXIS_LEFT_Y", "deadZone": 0.2}`.

`BindingsLoader.load(key, actions)` reads it through the resources (ADR-0163). `Bindings.write` writes an object only where the limit is not the default one.

## Lifecycle and threads

- An adapter posts from the thread of its platform; everything else runs on the runtime thread. The thread of GLFW is the loop thread, which polls the window before each iteration.
- `SdlGamepads` owns the daemon thread `lionengine-gamepad`, which waits at most 10 ms for an event of SDL. Its constructor returns once SDL is initialized, and throws an `IllegalStateException` when it cannot be. One instance per process. `close()` disconnects the slots, with their releases, and quits SDL.
- An adapter is created before the platform starts and listens until the platform stops.
- Nothing allocates per event nor per step, but `Player.getDevices()`, `Bindings.getActions(code)` and `getCodes(action)`, which are for menus.
- `input-api` depends on `core` and `resources`; the adapters add `platform-api` and the module of their platform.

## Platforms

- `input-awt`, `input-glfw` and `input-sdl` are for the desktop only. `input-sdl` ships the natives of LWJGL and SDL3 for Linux (x64, arm64, arm32), macOS (x64, arm64) and Windows (x64, arm64, x86).
- JVM options of a game with `input-sdl`: none on Java 21. On a later runtime, `-Djdk.util.jar.version=21` keeps the JNI bindings of LWJGL, which allocate nothing, and `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` silence the warnings of the JDK; a JDK 21 does not start with the last one (ADR-0393).
- The Android input (touch, the keyboard, the gamepads and the rumble of `input-android`) is on [`android-frontend.md`](android-frontend.md), "Input (`input-android`)".
- On Android, nothing rumbles unless the game declares `android.permission.VIBRATE`. The phone has one motor; a gamepad has two on API 31 and later, one before.

## Editor impact

The bindings file publishes its schema (`Bindings.getSchema()`), `threshold` and `deadZone` included. The editor validates it, against the actions a game extension gives (`EditorRegistry.addAction`); it has no view of its own.

## Tests

- `input-api`: `InputCodesTest`, `ActionTest`, `ActionSetTest`, `BindingsBuilderTest`, `BindingsEditTest`, `BindingsTest` (every refusal with its message and place), `BindingsLoaderTest`, `BindingsSchemaContractTest`; `InputStateTest`, `InputStateLoopTest` (each edge exactly once at 30, 60 and 120 steps per second, no allocation), `InputStateAnalogTest`, `InputStateAxisHoldTest`, `InputStatePointerTest`, `InputStatePressedCodeTest`, `InputStateDevicesTest`, `InputStateGameTest`, `InputStateRecordingTest`, `TypedTextTest`, `CompositionTest`, `TextEditsTest`, `TouchAreasTest`, `TouchStickTest`, `TouchSlideTest`, `TouchPlayTest`, `TouchGestureTest`, `PinchGestureTest`, `PlayerTest`, `PlayerRumbleTest`, and the `DeviceEvents` suites (focus, overflow, wheel, analog).
- `InputDeviceContract` and `WheelDeviceContract`, in the test JAR of `input-api`, run on every adapter over a fake platform; `FakeDevice` is for the tests of a game.
- `AwtInputWindowTest`, `GlfwInputWindowTest`, `InputLwjglTest`: a robot in a real window, tag `platform`.
- `SdlGamepadsNativeTest`: the real natives with virtual gamepads, in the normal build. `SdlGamepadsDeviceTest`: a physical gamepad, `mvn -B verify -Pgamepad-device-tests`, never in CI.
- Android: the JVM suites of `android/input-android`, and `InputTest` and `AndroidInputTest` on an emulator, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".
- One test per example, in `examples`.

## Not done

- A physical gamepad was never tried on a Mac: an accepted limit (ADR-0572); a report of a player reopens the point. The keys and the pointer of a GLFW window are checked there by a robot, on a US and a French layout.
- A physical wheel, touchpad, keypad, keyboard, gamepad and phone vibrator are not checked by the CI.
- The input method is told of no text around the caret.
- No input method of a desktop system was used by hand. The distances and durations of the gestures were not tuned on a phone.
- No gesture of three fingers, no motion sensor, no touchpad, no custom mapping of a gamepad (ADR-0121, ADR-0353).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 190
-->
