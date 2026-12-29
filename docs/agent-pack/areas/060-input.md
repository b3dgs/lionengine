# Input

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Read player input

- Module: `input-api`
- Types: `Action`, `ActionSet`, `ActionKind`, `Bindings`, `BindingsBuilder`, `BindingsLoader`, `InputState`, `Key`, `PointerButton`, `GamepadButton`, `GamepadAxis`, `InputCodes`
- Example: `InputExample`, `StickMenuExample`
- Since: 11.0.0

Declare each action once in a `new ActionSet()` of the game, `actions.digital("jump")` or `actions.analog("move")`, which numbers them and gives their list, `actions.getActions()`, to the reader of the bindings (`StickMenuExample`; or number them yourself, `Action.digital(id, "jump")`, with small dense ids from 0); bind codes in code (`new BindingsBuilder().bind(jump, Key.SPACE, GamepadButton.A).build()`) or load a file by its key: `new BindingsLoader(resources).load(key, actions)` (a file above the 16 MiB document limit of the reader is refused; `Bindings.read(new JsonReader().read(utf8, key), actions)` for an already parsed file), with `"format": "lionengine.bindings"`, `"version": 1` and `"actions": {"jump": ["KEY_SPACE", "GAMEPAD_A"]}`, every action present (an empty array if unbound), code names from `InputCodes` (`KEY_`, `POINTER_`, `GAMEPAD_`, `GAMEPAD_AXIS_` and the constant name); mistakes throw `DefinitionException` with the file position. One `InputState` per player, fed by devices attached to it (`InputDevice.attach(state)`, `detach()` releases what the device holds); an adapter's inbox events call `press(code)` and `release(code)`; the update callback calls `input.advance()` first, then the game reads `isDown(action)`, `wasPressed(action)`, `wasReleased(action)`: each press and release is seen by exactly one step whatever the step rate, a tap inside one step reports both edges. `setBindings(other)` rebinds and keeps held keys. Several devices may feed one state: a code is held while one of them holds it, an axis takes the largest magnitude (ADR-0465). A stick or a trigger holds a digital action like a button once pushed past a threshold (0.5, released under 0.8 times it): `bind(jump, GamepadAxis.RIGHT_TRIGGER)`, `bindNegative(up, GamepadAxis.LEFT_Y)` for the upper half, `bindThreshold(jump, GamepadAxis.RIGHT_TRIGGER, 1, 0.75)`; in a file `"-GAMEPAD_AXIS_LEFT_Y"` or `{"code": "GAMEPAD_AXIS_RIGHT_TRIGGER", "threshold": 0.75}` (ADR-0472). Analog actions (`ActionKind.ANALOG`): `bindNegative(move, Key.LEFT)`, `bind(move, Key.RIGHT, GamepadAxis.LEFT_X)` or `bindAxis(move, GamepadAxis.LEFT_X, 1, 0.2)` for another dead zone than `Bindings.DEFAULT_DEAD_ZONE` (0.15); in a file `"-KEY_LEFT"` for the sign -1 and `{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": 0.2}`; read `getValue(move)`, a `double` in [-1, 1], the binding of largest magnitude, sticks with a radial dead zone. Pointers: `getPointerX(0)`, `getPointerY(0)` in logical-frame pixels and `isPointerInside(0)` (the mouse is pointer 0), as of the step. No allocation per step; runtime thread only (REQ-IN-001, REQ-IN-003, REQ-IN-004, ADR-0035, ADR-0040, ADR-0096, ADR-0098)

## Play with buttons drawn on a touch screen

- Module: `input-api`
- Types: `TouchAreas`, `InputState`, `Player`
- Example: `ScreenPadExample`
- Since: 11.0.0

`TouchAreas areas = state.getTouchAreas()`; `int area = areas.add(jump, x, y, width, height)` once per button, in logical-frame pixels (Y down): the action, declared in the bindings, is held while a finger is on the rectangle, in the step of the touch, with the edges of a key, a tap shorter than a step included; on an analog action an area gives `1`, or `-1` with `addNegative`, and the areas held are added up. Off at the creation, since a mouse is a pointer too: `areas.setEnabled(true)` when the game is played by touch, `setEnabled(false)` while `player.isGamepadConnected()`; `setEnabled(area, false)` for a control not shown, `setBounds(area, ...)` when the layout changes. A game that draws its controls reads `isHeld(area)`, `getX(area)` to `getHeight(area)`, and `find(x, y)` (`TouchAreas.NONE`) to tell a finger on a control from one on the game. A stick is `addStick`, and `TouchControls` of `ui` draws the controls (`TouchControlsExample`). Another control whose value depends on the place of the finger stays yours: `state.setHeld(jump, down)` or `state.setValue(move, value)` after `advance()`, seen at the next step (the walking bar of the example). No allocation per step; runtime thread only (REQ-IN-014, ADR-0465, ADR-0472)

## Steer with an on-screen stick, fixed or under the finger

- Module: `input-api`
- Types: `TouchAreas`, `TouchStick`, `InputState`
- Example: `TouchControlsExample`
- Since: 11.0.0

`TouchStick stick = state.getTouchAreas().addStick(horizontal, vertical, x, y, width, height)` over the zone where the thumb lands: two analog actions of the bindings, one possibly `null`. The value is right and up positive, in the step of the touch, `1` at the radius (half the smaller side, `setRadius`), rescaled past the dead zone (`0.15`, `setDeadZone`). `setFloating(true)` centers it where the finger lands. It keeps its finger until it is lifted; other fingers hold the areas meanwhile. On with the areas (`setEnabled(true)` of the `TouchAreas`), or alone by `stick.setEnabled`. To draw it: `isHeld()`, `getCenterX()`, `getKnobX()` and their `Y`, `getRadius()`. A digital action is refused: read the value past a threshold (REQ-IN-020, ADR-0551)

## Read the gestures of one finger or of the mouse: tap, double tap, long press, drag, swipe

- Module: `input-api`
- Types: `TouchGesture`, `SwipeDirection`, `PointerFilter`, `TouchAreas`
- Example: `TouchControlsExample`
- Since: 11.0.0

Keep one `new TouchGesture()` (slop 6 pixels, long press 0.5 s, swipe 200 pixels per second, or the constructor with yours) and `PointerFilter free = areas::isFree` in a field, so that the fingers on the controls are left out. Each step, after `advance()`, `gesture.update(state, free, seconds)`, then ask: `wasTapped()` with `getTapCount()` (`2` for a double tap, the first tap being told too), `wasLongPressed()`, `isDragging()` with `getMoveX()` and `getMoveY()` (add them to what is dragged, nothing is lost under the slop), `getSwipe()` at the end of a fast drag, `getVelocityX()` and `getVelocityY()` to throw something; `getX()`, `getY()` the finger, `getStartX()`, `getStartY()` its landing. A second finger cancels the gesture: update a `PinchGesture` with the same filter beside it. `reset()` when the scene that reads it stops for a while. No allocation (REQ-IN-019, ADR-0551)

## Bind the key a player presses next (key capture for a settings menu), and keep the bindings between runs

- Module: `input-api`
- Types: `InputState`, `InputCodes`, `InputDevice`, `Bindings`, `BindingsBuilder`
- Example: `KeyCaptureExample`
- Since: 11.0.0

After `advance()`, `state.getPressedCode()` is the code of the first button pressed in this step, bound to an action or not (a key, a pointer button or a gamepad button), `InputState.NO_CODE` (`-1`) when none; it is seen by exactly one step, so the `ENTER` that starts a capture was seen by the step that started it and is never captured; key repeat ignored; filter with `InputCodes.isKey(code)`, `isPointer`, `isGamepad`, a stick or a trigger pushed half way is `state.getPushedAxis()`, its half `getPushedSign()`, to bind with `bindThreshold(jump, axis, sign, Bindings.DEFAULT_THRESHOLD)`; print `keyboard.getKeyCharacter(code)`, what the key prints for this player on GLFW and AWT, or `InputCodes.getLabel(code)` when it is `null` (`PAGE UP`, `+`, `LB`, `RT`, `LEFT Y`: English capitals, asked when the menu opens or a key changes, not at each frame), and the half with `bindings.getSign(action, code)` (ADR-0472); while capturing ignore the actions, then `state.setBindings(new BindingsBuilder(state.getBindings()).clear(jump).bind(jump, code).build())` (`unbind(action, code)` removes one code, `getActions(code)` finds the actions that share it); save with `bindings.write(jsonWriter)`, load with `Bindings.read(root, defaults)`, an action the file lacks taking its default codes (ADR-0465); a key is a position on a US layout, except on AWT, where it is the letter typed; nothing allocated; runtime thread only (REQ-IN-001, REQ-IN-006, REQ-IN-017, ADR-0111, ADR-0465, ADR-0528)

## Play with the keyboard and mouse on desktop

- Module: `input-awt`
- Types: `AwtInput`, `InputDevice`, `AdapterDevice`, `DeviceEvents`, `PointerConversion`
- Example: `InputDesktop`, `TouchTargetsDesktop`
- Since: 11.0.0

A launcher gives it, `context.getDevice()` (ADR-0487). Without one, create the `AwtPlatform` and the `GameWiring`, then `new AwtInput(platform, wiring.getInbox())` before `wiring.start(scene)`, and `input.attach(state)` for the game's `InputState`; `wiring.addInput(state)` has it advanced first at each step, as with any device. Keys map by the letter or sign they type on the layout of the player, the position on a US one (left and right modifiers by location, the numeric keypad with codes of its own, ADR-0351, ADR-0465), mouse buttons 1 to 3 to `PointerButton.LEFT`, `MIDDLE`, `RIGHT`, the wheel to `WHEEL_UP` and `WHEEL_DOWN`; other keys and buttons do nothing; key repeat is ignored. The mouse is pointer 0, in logical-frame pixels through the inverse of the window's scaling, outside when it leaves the presented frame or the window. When the window loses the focus every held key and button is released (released edges at the next step; a key still held counts from its next press); `input.getIndex()` is `0`, `isConnected()` always `true`. An adapter for another platform gives a device that extends `AdapterDevice` over its `DeviceEvents` (`press(code)`, `release(code)`, `axis(axis, value)`, `move(pointer, deviceX, deviceY)`, `exit(pointer)` from its platform thread, a ring of reused inbox events, drops counted by `getDroppedCount()` and caught up by the next event; `new DeviceEvents(inbox, conversion)` with a `PointerConversion` over `Platform.getPresentationGeometry()`, applied at delivery) and binds the `InputDeviceContract` suite of the `input-api` test JAR; it posts `releaseAll()` on focus loss and, for a gamepad slot created with `new DeviceEvents(inbox, index, false)`, `connect()` and `disconnect()` (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, ADR-0035, ADR-0040, ADR-0046, ADR-0097, ADR-0098, ADR-0099)

## Play with the keyboard and mouse in the desktop window drawn with OpenGL

- Module: `input-glfw`, `platform-lwjgl` (hook)
- Types: `GlfwInput`, `LwjglInputListener`, `LwjglPlatform`, `InputDevice`
- Example: `InputLwjgl`
- Since: 11.0.0

`LwjglLauncher` gives it, `context.getDevice()` (ADR-0487). Without a launcher, on the main thread, after the `LwjglPlatform` and the `GameWiring` and before `wiring.start(scene)`: `new GlfwInput(platform, wiring.getInbox())`, then `input.attach(state)` for the game's `InputState`; `wiring.addInput(state)` has it advanced first at each step, as with any device. It adds an `LwjglInputListener` to the platform (`platform.addInputListener(listener)`, `removeInputListener(listener)`), which GLFW calls on the loop thread while the window events are handled at the start of each frame: the input of a frame reaches the steps of that frame. Keys map by GLFW key token, a position on a US keyboard whatever the layout (left and right modifiers by their own tokens, the numeric keypad with codes of its own, ADR-0351, ADR-0465), mouse buttons 1 to 3 of GLFW to `PointerButton.LEFT`, `RIGHT`, `MIDDLE`, the vertical scroll to `WHEEL_UP` and `WHEEL_DOWN`; other keys and buttons do nothing; key repeat is ignored. The mouse is pointer 0, posted in device pixels and converted to logical-frame pixels at delivery through the inverse of the window's scaling, outside when it leaves the presented frame or the window. When the window loses the focus every held key and button is released (released edges at the next step); `input.getIndex()` is `0`, `isConnected()` always `true`; the cursor is the system one, typed text is not read. A listener receives plain GLFW codes (key tokens, button numbers from `0`) and positions in device pixels, no LWJGL type (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0097, ADR-0098, ADR-0099, ADR-0129)

## Play by touch, keys and gamepads on Android

- Module: `input-android`, `platform-android` (hook), `input-api`
- Types: `AndroidInput`, `Gamepads`, `AndroidInputListener`, `AndroidPlatform`, `InputDevice`, `Key`
- Example: `TouchTargetsAndroid`, `TouchTargets`
- Since: 11.0.0

`GameActivity` gives it, `context.getDevice()` and `context.getGamepads()`, both attached by `context.addInput(state)` (ADR-0487). Without it, in the activity's `onCreate`, on the main thread, after the platform and the loop and before `start`: `new AndroidInput(platform, loop.getInbox())`, then `input.attach(state)` for the game's `InputState` and `input.getGamepad(slot).attach(state)` for the gamepad slots the game waits on (`getGamepadCount()`, 15, slot `s` from `0` is the device of index `s + 1`, disconnected until a gamepad takes it; `wasConnected(index)` and `wasDisconnected(index)` as on any device); the update callback calls `state.advance()` first. Keys map by the key code of the system, the position on a US layout unless the keyboard layout maps the keys again (the directional keys of a keyboard as the arrows), a repeated key is never a press, keys without engine code (media, volume, `MENU`) stay with the system. Touches are pointers 0 to 9, each at the lowest free index while it lasts, in logical-frame pixels through the inverse of the scaling, flagged outside at the end of the touch or beyond the presented frame; pointer 0 is also `PointerButton.LEFT` (a tap is a click). Gamepads: buttons by position (`GamepadButton.A` to `Y`, shoulders, stick clicks, D-pad, `START`, `BACK` from `SELECT`), left and right sticks, triggers and the hat as the D-pad. The back key is `Key.BACK` (`KEY_BACK` in a file): bound in the attached state it is a key only and the game stops the loop to quit; unbound it closes the game. Focus loss releases everything held, the positions are kept. Another input adapter receives the surface events through `AndroidPlatform.addInputListener(AndroidInputListener)` on the main thread before the start (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0035, ADR-0098, ADR-0099, ADR-0122)

## Play with several local players, plug gamepads in and out, record and replay input

- Module: `input-api`
- Types: `Player`, `InputState`, `InputDevice`, `DeviceEvents`, `ActionFrame`
- Example: `PlayersExample`, `SharedKeyboardExample`
- Since: 11.0.0

One `new Player(bindings)` per local player, each with its own `Bindings` over the same actions; `player.assign(device)` routes a device to the player's `InputState` (`getState()`), moving it from another player (what it held there is released); `player.share(device)` gives it to this player too, for two players on one keyboard with their own keys (`SharedKeyboardExample`, ADR-0519); `unassign(device)`, `isAssigned(device)`, `getDevices()`; `player.isGamepadConnected()` tells whether it plays with a gamepad now, `player.rumble(low, high, seconds)`, `stopRumble()` and `setRumble(boolean)` drive every device it has (ADR-0472); the update callback calls `player.getState().advance()` for each player, then reads its actions. Hot-plug: a device has a constant `getIndex()` in `[0, InputState.DEVICES)` and `isConnected()`; the state it is attached to reports `wasConnected(index)` and `wasDisconnected(index)` for exactly one step, and a disconnection first releases what the device held (pause the player there); attach free gamepad slots to a lobby state to see a new gamepad. Focus loss releases everything at the next step. Recording: `new ActionFrame(bindings.getActions())` per step, `state.capture(frame)` after `advance()`; replay with `state.advance(frame)` instead of `advance()` on a state of the same actions: the same edges and values step by step; `setDigital` and `setValue` build a frame from decoded data. Pointer positions are not in a frame. No allocation per step; runtime thread only (REQ-IN-005, REQ-IN-016, REQ-MP-001, ADR-0024, ADR-0035, ADR-0099, ADR-0519)

## Play with gamepads on desktop

- Module: `input-sdl`
- Types: `SdlGamepads`, `Gamepads`, `InputDevice`, `FocusListener`
- Example: `GamepadDesktop`, `GamepadLwjgl`
- Since: 11.0.0

The desktop launchers give them, `context.getGamepads()` (ADR-0487). Without one, before the start, `SdlGamepads.openOrNone(platform, wiring.getInbox(), log)` (4 slots, or none with a warning in the log on a machine where SDL cannot start: the same code runs, ADR-0472), `new SdlGamepads(platform, inbox)` (4 slots) or `new SdlGamepads(platform, inbox, slots)` (1 to `SdlGamepads.MAX_SLOTS`, 15), next to the `AwtInput` of the keyboard; `getGamepad(slot)`, for `slot` from 0 to `getGamepadCount() - 1`, is an `InputDevice` to attach to a state or assign to a `Player` (its device index is `slot + 1`, 0 being the keyboard and mouse); the same loop works on Android through `Gamepads`, and one state may take every slot (ADR-0465); `close()` once the loop stopped (`SdlGamepads` is `AutoCloseable`). SDL3 through LWJGL reads the gamepads on the daemon thread `lionengine-gamepad`, without a window, so it works beside any platform (`AwtPlatform`, or `LwjglPlatform` in `GamepadLwjgl`, ADR-0124); a gamepad plugged in, or present at the start, takes the lowest free slot and keeps it while connected (`wasConnected(index)`, `wasDisconnected(index)` for one step; unplugging releases what it held); extra gamepads wait for a free slot. Buttons by position (south `A`, east `B`, west `X`, north `Y`), shoulders, stick clicks, D-pad, `START`, `BACK`; sticks in `[-1, 1]`, Y down, triggers in `[0, 1]`; guide, paddles, touchpad and joysticks unknown to the SDL controller database are dropped; every tap is seen; no allocation per event. The adapter is a `FocusListener` of the platform: focus loss releases what the slots hold and drops their input until the focus is back. The constructors throw `IllegalStateException` when SDL cannot start (no natives for the system, another adapter open). No JVM option on a Java 21 runtime; on a later one `-Djdk.util.jar.version=21` (the JNI bindings of LWJGL, which allocate nothing) and `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` (no JDK warning) (ADR-0393); desktop only (the natives of Linux x64, arm64 and arm32, macOS x64 and arm64, Windows x64, arm64 and x86); tests plug `VirtualGamepad`s of the `input-sdl` test JAR (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0099, ADR-0121)

## Rumble a gamepad or vibrate the phone

- Module: `input-api`, `input-sdl`, `input-android`
- Types: `InputDevice`, `SdlGamepads`, `AndroidInput`
- Example: `GamepadDesktop`
- Since: 11.0.0

On the runtime thread, `device.canRumble()` tells whether the device has motors now (a connected gamepad that reports rumble, the phone with the permission); `device.rumble(low, high, seconds)` drives the heavy low-frequency motor and the light high-frequency motor, each in `[0, 1]`, for `seconds` in `(0, InputDevice.MAX_RUMBLE_SECONDS]` (10), a new call replacing the running rumble, both `0` stopping it; `stopRumble()` stops it. Out-of-range or `NaN` arguments are `IllegalArgumentException` on every device; a device without motors (`AwtInput`, `GlfwInput`, a disconnected slot) ignores the call. The rumble stops at a focus loss, a disconnection, a detachment and a close; calls without the focus are ignored. Desktop: the slots of `SdlGamepads`, SDL called on the gamepad thread about 1 ms later, no allocation; tests read the motors of a `VirtualGamepad` (`getLow()`, `getHigh()`). Android: declare `<uses-permission android:name="android.permission.VIBRATE" />` in the game manifest; `AndroidInput` (index 0) vibrates the phone with one motor (the larger intensity), `getGamepad(slot)` the gamepad's own vibrators (two on API 31 and later). Tests use `FakeDevice` (`setMotors`, `getRumbleLow`) and the rumble cases of `InputDeviceContract` (`hasRumble`, `getMotors`) of the `input-api` test JAR (REQ-IN-007, ADR-0202)

## Read the text a player types (a name field, a chat line)

- Module: `input-api`, `input-awt`, `input-glfw`, `input-android`
- Types: `InputState`, `TypedText`, `DeviceEvents`
- Example: `NameEntryExample`
- Since: 11.0.0

After `advance()`, `state.getTypedText()` holds the characters typed in this step as Unicode code points, in the order typed: `getCount()`, `get(i)`, or `appendTo(builder)` (a character outside the Basic Multilingual Plane is one code point, `appendCodePoint`); they are the characters the layout and the modifiers give, so a capital, an accent or a symbol arrives as typed, and a held key repeats its character. Backspace, enter, tab, delete and escape are never characters: `applyTo(builder)` erases what the player erased, `getErasedCount()`, then adds the characters, so bind no action to `Key.BACKSPACE` meanwhile; bind the others (`Key.ENTER`). While a `TextEntry` is started, draw `state.getComposition()` (`isActive()`, `getText()`, `getCaret()`) after your text: the input method has not accepted it yet. A character is seen by exactly one step, waits when no step runs, at most `TypedText.CAPACITY` (64) wait between two steps (`getDroppedCount()`); nothing is allocated. Adapters post with `DeviceEvents.type(codePoint)`, filtered by `TypedText.isTypable`. Every platform gives them (REQ-IN-008, REQ-IN-018, ADR-0205, ADR-0550)

## Find the members of a bindings definition file

- Module: `input-api`, `core`
- Types: `Bindings`, `Schema`
- Example: `InputExample`
- Since: 11.0.0

`getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it). The `editor` registers it for `schema`, which writes `<format>.schema.json`: the actions of the file are those the game declares, which the schema cannot state (REQ-EDIT-010, REQ-EDIT-002, ADR-0341 decision 7)

## Bind the mouse wheel and the `+` and `-` keys (zoom, weapon change, scroll)

- Module: `input-api`, `input-awt`, `input-glfw`, `platform-lwjgl` (hook)
- Types: `PointerButton`, `Key`, `DeviceEvents`, `BindingsBuilder`, `InputState`, `LwjglInputListener`
- Example: `ZoomedViewExample`
- Since: 11.0.0

Bind `PointerButton.WHEEL_UP` (a notch away from the player) and `WHEEL_DOWN` (toward the player) like any code, in code or in a bindings file (`POINTER_WHEEL_UP`, `POINTER_WHEEL_DOWN`): each notch is a press and a release in one step, so `wasPressed(action)` and `wasReleased(action)` are `true` and `isDown(action)` is `false`; the notches before one step give one edge, and the fractions of a smooth wheel or a touchpad add up until a whole notch. The keys `Key.MINUS`, `Key.EQUAL` (the main-row key carrying `+`; a platform plus key is posted as it), `Key.NUMPAD_ADD` and `Key.NUMPAD_SUBTRACT` (`KEY_MINUS`, `KEY_EQUAL`, `KEY_NUMPAD_ADD`, `KEY_NUMPAD_SUBTRACT`) are ordinary keys too. `getPressedCode()` returns a notch or these keys like any press, so a rebinding menu captures them. The engine binds no command to them: the zoom commands are the game's defaults, which the player can change (ADR-0351). AWT reads the wheel by itself; GLFW through `LwjglInputListener.onScroll` (a default method; `GlfwInput` drops the horizontal offset); Android reads no wheel. An adapter posts a turn with `DeviceEvents.wheel(notches)`, positive toward the player.

## Read a pinch of two fingers on a touch screen (zoom, rotate, move a map, scale a selection)

- Module: `input-api`
- Types: `PinchGesture`, `PointerFilter`, `InputState`
- Example: `PinchZoomExample`
- Since: 11.0.0

Keep one `new PinchGesture()` (dead zone `PinchGesture.DEFAULT_DEAD_ZONE` = 2 pixels, or `new PinchGesture(deadZone)`) and a `PointerFilter` of the pointers that may pinch (keep out the fingers on the game's buttons; a lambda kept in a field allocates nothing). Each update step, after `advance()`, `pinch.update(state, filter)`, or `pinch.update(state)` when every pointer may pinch: a pinch starts when exactly two pointers inside the frame pass the filter, ends at the step one is lifted (`wasEnded()`), ignores a third finger; `getScale()` is the distance between the fingers over the distance of the last scale given (`1` with no pinch, at its start and end, and under the dead zone), `getCenterX()` and `getCenterY()` their midpoint in frame pixels, `getMoveX()` and `getMoveY()` its move in the step, `getRotation()` the turn in degrees since the last one given, counter-clockwise on screen, with the same dead zone as a length of arc, `getFirst()` and `getSecond()` their pointer indexes (`PinchGesture.NONE` with none). The game decides what the scale changes, for example `camera.getZoom().set(camera.getZoom().getValue() * pinch.getScale())` clamped by the zoom range; a pinch is no input code and binds no action (REQ-IN-019, ADR-0551, ADR-0353).

## Record a run into a file and play it again: a ghost, an attract mode, a match to watch, a bug to reproduce, a test

- Module: `input-api`, `core`
- Types: `ReplayInfo`, `ReplayRecorder`, `Replay`, `ReplayPlayback`, `StateHash`
- Example: `ReplayExample`
- Since: 11.0.0

The simulation is deterministic: a constant step, the random source of the world seeded with `info.seed()`, nothing else read. `new ReplayRecorder(new ReplayInfo(game, version, setup, seed, stepSeconds, players, actions))` at the start; at each step, after the inputs advanced, `capture(player, state)` for each player and `addCommand(player, bytes, offset, length)` for what is not an action (an order at a place, the pointer), then the world updates, then `endStep()` or `endStep(hash)`. `recorder.toReplay().encode()` gives the bytes to save, `Replay.decode(bytes)` reads them (`IllegalArgumentException` for a damaged file). Playing: `new ReplayPlayback(replay)`, start the world from `replay.getInfo()`, then while `hasNext()`: `next()`, `advance(player, state)` in place of `state.advance()`, the commands (`getCommandCount()`, `getCommandPlayer(i)`, `getCommand(i)`), the world, `check(hash)`; `getDivergence()` is the first step that differs, or `NO_STEP`. The hash: one `StateHash`, `clear()`, `add(value)` for each value that matters, `get()` (REQ-DET-004, ADR-0560)

## Edit a text with a caret in a field of your own, or write an input adapter that gives it

- Module: `input-api`
- Types: `TextEdits`, `TextEdit`, `InputState`, `DeviceEvents`, `TextSource`
- Example: `TextFieldExample`
- Since: 11.0.0

Take `TextField` of `ui` first. Else, after `advance()`, read `state.getTextEdits()` in order, `getCount()` entries: `getKind(i)`, `getValue(i)` (the code point of `TYPE`, the number of characters of `ERASE`), `getText(i)` of `PASTE`, `isSelecting(i)` for a move with shift. The keys are fixed and repeat, whatever the bindings. Do not also apply `getTypedText()`: the same characters. An adapter calls `events.setTextSource(source)`, `repeat(code)` and `paste(text)` (REQ-IN-021, ADR-0593)
