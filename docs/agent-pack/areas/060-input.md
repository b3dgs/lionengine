# Input

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Read player input

- Module: `input-api`
- Types: `Action`, `ActionSet`, `ActionKind`, `Bindings`, `BindingsBuilder`, `BindingsLoader`, `InputState`, `Key`, `PointerButton`, `GamepadButton`, `GamepadAxis`, `InputCodes`
- Example: `InputExample`, `StickMenuExample`
- Since: 11.0.0

Declare each action once in a `new ActionSet()`: `actions.digital("jump")`, `actions.analog("move")`. Bind in code (`new BindingsBuilder().bind(jump, Key.SPACE, GamepadButton.A).build()`) or in a file, `new BindingsLoader(resources).load(key, actions)`: `"format": "lionengine.bindings"`, `"version": 1`, `"actions": {"jump": ["KEY_SPACE", "GAMEPAD_A"]}`, every action present, the names of the codes from `InputCodes`. One `InputState` per player, fed by the devices attached to it; the update callback calls `input.advance()` first (a launcher's `context.addInput` does it), then the game reads `isDown(action)`, `wasPressed(action)`, `wasReleased(action)`: each press is seen by exactly one step, even a tap shorter than a step. `setBindings(other)` rebinds and keeps the held keys. Analog: `bindNegative(move, Key.LEFT)`, `bind(move, Key.RIGHT, GamepadAxis.LEFT_X)`, `bindAxis(move, GamepadAxis.LEFT_X, 1, 0.2)` for another dead zone (0.15); in a file `"-KEY_LEFT"` and `{"code": "GAMEPAD_AXIS_LEFT_X", "deadZone": 0.2}`; read `getValue(move)` in `[-1, 1]`. A stick or a trigger holds a digital action past a threshold (0.5): `bind(jump, GamepadAxis.RIGHT_TRIGGER)`, `bindNegative(up, GamepadAxis.LEFT_Y)`, `bindThreshold`. The mouse is pointer 0: `getPointerX(0)`, `getPointerY(0)` in logical pixels, `isPointerInside(0)`

## Play with buttons drawn on a touch screen

- Module: `input-api`
- Types: `TouchAreas`, `InputState`, `Player`
- Example: `ScreenPadExample`
- Since: 11.0.0

`TouchAreas areas = state.getTouchAreas()`; `int area = areas.add(jump, x, y, width, height)` once per button, in logical pixels, Y down: the action, declared in the bindings, is held while a finger is on the rectangle, with the edges of a key; on an analog action an area gives `1`, or `-1` with `addNegative`; `addStick` for a stick. Off at the creation: `areas.setEnabled(true)` when the game is played by touch, `setEnabled(false)` while `player.isGamepadConnected()`; `setEnabled(area, false)` for a control not shown, `setBounds(area, ...)` when the layout changes. `TouchControls` of `ui` draws them; to draw them yourself, `isHeld(area)`, `getX(area)` and the like; `find(x, y)` (`TouchAreas.NONE`) tells a finger on a control from one on the game. A control of your own: `state.setHeld(jump, down)` or `state.setValue(move, value)` after `advance()`, seen at the next step

## Steer with an on-screen stick, fixed or under the finger

- Module: `input-api`
- Types: `TouchAreas`, `TouchStick`, `InputState`
- Example: `TouchControlsExample`
- Since: 11.0.0

`TouchStick stick = state.getTouchAreas().addStick(horizontal, vertical, x, y, width, height)` over the zone where the thumb lands: two analog actions of the bindings, one possibly `null`. The value is positive to the right and down (up with `setUpright(true)`), in the step of the touch, `1` at the radius (half the smaller side, `setRadius`), rescaled past the dead zone (`0.15`, `setDeadZone`). `setFloating(true)` centers it where the finger lands, `setFollowing(true)` keeps it within a radius of the finger. It keeps its finger until it is lifted; other fingers hold the areas meanwhile. On with the areas (`setEnabled(true)` of the `TouchAreas`), or alone by `stick.setEnabled`. To draw it: `isHeld()`, `getCenterX()`, `getKnobX()` and their `Y`, `getRadius()`. A digital action is refused: read the value past a threshold

## Play an action game with the two thumbs, without hiding the picture

- Module: `input-api`
- Types: `Thumbs`, `TouchSlide`, `SwipeDirection`, `TouchAreas`
- Example: `ThumbsExample`
- Since: 11.0.0

`Thumbs thumbs = new Thumbs(state, width, height)`; `thumbs.addStick(moveX, moveY, 32.0)` for the left half, `TouchSlide slide = thumbs.addSlide(attack, 36.0)` for the right one, then `slide.setAction(SwipeDirection.UP, jump)` and `slide.setPressDelay(5)` when a slide must not press first; each half holds the border beside it. `state.getTouchAreas().setEnabled(true)` by touch. Buttons go over them with `areas.add`, held from a larger place with `areas.setReach`. Draw them with `TouchZoneView` of `ui`

## Move something with a finger that never covers it, or turn by swipes

- Module: `input-api`
- Types: `TouchDrag`, `TouchSwipes`, `TouchAreas`
- Example: `ThumbsExample`
- Since: 11.0.0

Keep one `new TouchDrag(1.5)`; after `advance()`, `drag.update(state, areas::isFree)`, then add `drag.getMoveX()` and `getMoveY()` to the position, in pixels, Y down. For a maze, `new TouchSwipes()` and `getTurn()`, `NONE` without a turn in the step. `areas.setBorders(true)` lets the finger land beside the picture

## Read the gestures of one finger or of the mouse: tap, double tap, long press, drag, swipe

- Module: `input-api`
- Types: `TouchGesture`, `SwipeDirection`, `PointerFilter`, `TouchAreas`
- Example: `TouchControlsExample`
- Since: 11.0.0

Keep one `new TouchGesture()` (slop 6 pixels, long press 0.5 s, swipe 200 pixels per second, or the constructor with yours) and `PointerFilter free = areas::isFree` in a field, so that the fingers on the controls are left out. Each step, after `advance()`, `gesture.update(state, free, seconds)`, then ask: `wasTapped()` with `getTapCount()` (`2` for a double tap, the first tap being told too), `wasLongPressed()`, `isDragging()` with `getMoveX()` and `getMoveY()`, `getSwipe()` at the end of a fast drag, `getVelocityX()` and `getVelocityY()` to throw something; `getX()`, `getY()` the finger, `getStartX()`, `getStartY()` its landing. A second finger cancels the gesture: update a `PinchGesture` with the same filter beside it. `reset()` when the scene that reads it stops for a while

## Bind the key a player presses next (key capture for a settings menu), and keep the bindings between runs

- Module: `input-api`
- Types: `InputState`, `InputCodes`, `InputDevice`, `Bindings`, `BindingsBuilder`
- Example: `KeyCaptureExample`
- Since: 11.0.0

After `advance()`, `state.getPressedCode()` is the code of the first button pressed in this step, bound or not, `InputState.NO_CODE` when none; the `ENTER` that starts a capture is not captured. `InputCodes.isKey(code)`, `isPointer`, `isGamepad` filter it; a stick or a trigger is `state.getPushedAxis()` and `getPushedSign()`, to bind with `bindThreshold(jump, axis, sign, Bindings.DEFAULT_THRESHOLD)`. Print `keyboard.getKeyCharacter(code)`, what the key prints for this player, or `InputCodes.getLabel(code)` when it is `null`, asked when the menu opens, not at each frame. While capturing ignore the actions, then `state.setBindings(new BindingsBuilder(state.getBindings()).clear(jump).bind(jump, code).build())`; `getActions(code)` finds the actions that share it. Save with `bindings.write(jsonWriter)`, load with `Bindings.read(root, defaults)`. A key is a position on a US layout, except on AWT, where it is the letter typed

## Play with the keyboard and mouse on desktop

- Module: `input-awt`
- Types: `AwtInput`, `InputDevice`, `AdapterDevice`, `DeviceEvents`, `PointerConversion`
- Example: `InputDesktop`, `TouchTargetsDesktop`
- Since: 11.0.0

A launcher gives it, `context.getDevice()`. Without one, after the `AwtPlatform` and the `GameWiring`: `new AwtInput(platform, wiring.getInbox())` before `wiring.start(scene)`, `input.attach(state)`, and `wiring.addInput(state)` to have it advanced first at each step. A key is the letter it types on the layout of the player; mouse buttons are `PointerButton.LEFT`, `MIDDLE`, `RIGHT`, the wheel `WHEEL_UP` and `WHEEL_DOWN`; key repeat is ignored. The mouse is pointer 0, in logical pixels. A window that loses the focus releases everything held. For an adapter of another platform, extend `AdapterDevice` over its `DeviceEvents` (`press(code)`, `release(code)`, `axis(axis, value)`, `move(pointer, deviceX, deviceY)`, `exit(pointer)` from its own thread, `releaseAll()` on focus loss) and test it with `InputDeviceContract` of the `input-api` test JAR

## Play with the keyboard and mouse in the desktop window drawn with OpenGL

- Module: `input-glfw`, `platform-lwjgl` (hook)
- Types: `GlfwInput`, `LwjglInputListener`, `LwjglPlatform`, `InputDevice`
- Example: `InputLwjgl`
- Since: 11.0.0

`LwjglLauncher` gives it, `context.getDevice()`. Without a launcher, on the main thread, after the `LwjglPlatform` and the `GameWiring`: `new GlfwInput(platform, wiring.getInbox())` before `wiring.start(scene)`, `input.attach(state)`, `wiring.addInput(state)`. A key is a position on a US keyboard whatever the layout; the rest is as with `AwtInput` (row above). Another listener of the window is an `LwjglInputListener` given to `platform.addInputListener(listener)`, called on the loop thread with plain GLFW codes and positions in device pixels

## Play by touch, keys and gamepads on Android

- Module: `input-android`, `platform-android` (hook), `input-api`
- Types: `AndroidInput`, `Gamepads`, `AndroidInputListener`, `AndroidPlatform`, `InputDevice`, `Key`
- Example: `TouchTargetsAndroid`, `TouchTargets`
- Since: 11.0.0

`GameActivity` gives them, `context.getDevice()` and `context.getGamepads()`, both attached by `context.addInput(state)`. Without it, in `onCreate`, after the platform and the loop and before `start`: `new AndroidInput(platform, loop.getInbox())`, `input.attach(state)`, and `input.getGamepad(slot).attach(state)` for each slot the game waits on (`getGamepadCount()`, 15). Touches are pointers 0 to 9 in logical pixels, outside once lifted; pointer 0 is also `PointerButton.LEFT` (a tap is a click). Gamepad buttons are read by position, the hat as the D-pad. The back key is `Key.BACK`: bound in the attached state it is a key only, and the game stops the loop to quit; unbound it closes the game. A focus loss releases everything held

## Play with several local players, plug gamepads in and out, record and replay input

- Module: `input-api`
- Types: `Player`, `InputState`, `InputDevice`, `DeviceEvents`, `ActionFrame`
- Example: `PlayersExample`, `SharedKeyboardExample`
- Since: 11.0.0

One `new Player(bindings)` per local player. `player.assign(device)` gives it a device, taken from another player; `player.share(device)` gives it to this one too, for two players on one keyboard with their own keys (`SharedKeyboardExample`); `unassign(device)`, `getDevices()`, `isGamepadConnected()`, `rumble(low, high, seconds)`. The update callback calls `player.getState().advance()` for each. Hot-plug: a slot has a constant `getIndex()` and `isConnected()`; the state it is attached to reports `wasConnected(index)` and `wasDisconnected(index)` for one step (pause the player there); attach the free slots to a lobby state to see a new gamepad. Recording: `new ActionFrame(bindings.getActions())`, `state.capture(frame)` after `advance()`, played again with `state.advance(frame)`; pointer positions are not in a frame

## Play with gamepads on desktop

- Module: `input-sdl`
- Types: `SdlGamepads`, `Gamepads`, `InputDevice`, `FocusListener`
- Example: `GamepadDesktop`, `GamepadLwjgl`
- Since: 11.0.0

The desktop launchers give them, `context.getGamepads()`. Without one, before the start, `SdlGamepads.openOrNone(platform, wiring.getInbox(), log)` (4 slots, or none with a warning where SDL cannot start) or `new SdlGamepads(platform, inbox, slots)` (up to 15); `getGamepad(slot)` is an `InputDevice` to attach to a state or assign to a `Player`; the same loop works on Android through `Gamepads`; `close()` once the loop stopped. A gamepad takes the lowest free slot and keeps it while connected; unplugging releases what it held. Buttons by position (south `A`, east `B`, west `X`, north `Y`), sticks in `[-1, 1]`, Y down, triggers in `[0, 1]`; a device unknown to the SDL controller database is dropped. It works beside any desktop platform; the JVM options are those of the LWJGL window ("Create the platform of a desktop window drawn with OpenGL"). Tests plug `VirtualGamepad`s of the `input-sdl` test JAR

## Rumble a gamepad or vibrate the phone

- Module: `input-api`, `input-sdl`, `input-android`
- Types: `InputDevice`, `SdlGamepads`, `AndroidInput`
- Example: `GamepadDesktop`
- Since: 11.0.0

`device.rumble(low, high, seconds)` drives the heavy low-frequency motor and the light high-frequency one, each in `[0, 1]`, for at most `InputDevice.MAX_RUMBLE_SECONDS` (10); a new call replaces the running one; `stopRumble()`. `device.canRumble()` tells whether it has motors now; a device without motors, or without the focus, ignores the call. It stops at a focus loss, a disconnection, a detachment and a close. Android: declare `<uses-permission android:name="android.permission.VIBRATE" />` in the manifest; `AndroidInput` vibrates the phone with one motor, `getGamepad(slot)` the gamepad. Tests: `FakeDevice` (`setMotors`, `getRumbleLow`) of the `input-api` test JAR

## Read the text a player types (a name field, a chat line)

- Module: `input-api`, `input-awt`, `input-glfw`, `input-android`
- Types: `InputState`, `TypedText`, `DeviceEvents`
- Example: `NameEntryExample`
- Since: 11.0.0

A `TextField` of `ui` does this by itself. After `advance()`, `state.getTypedText()` holds the characters typed in this step, as the layout and the modifiers give them: `applyTo(builder)` erases what the player erased, then adds them; or `getCount()`, `get(i)` (Unicode code points), `getErasedCount()`. Backspace, enter, tab, delete and escape are never characters: bind no action to `Key.BACKSPACE` meanwhile, and bind the others. While a `TextEntry` is started, draw `state.getComposition()` (`isActive()`, `getText()`, `getCaret()`) after your text: the input method has not accepted it yet. At most 64 characters wait between two steps

## Find the members of a bindings definition file

- Module: `input-api`, `core`
- Types: `Bindings`, `Schema`
- Example: `InputExample`
- Since: 11.0.0

`getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it). The `editor` registers it for `schema`, which writes `<format>.schema.json`: the actions of the file are those the game declares, which the schema cannot state

## Bind the mouse wheel and the `+` and `-` keys (zoom, weapon change, scroll)

- Module: `input-api`, `input-awt`, `input-glfw`, `platform-lwjgl` (hook)
- Types: `PointerButton`, `Key`, `DeviceEvents`, `BindingsBuilder`, `InputState`, `LwjglInputListener`
- Example: `ZoomedViewExample`
- Since: 11.0.0

Bind `PointerButton.WHEEL_UP` (away from the player) and `WHEEL_DOWN` like any code (`POINTER_WHEEL_UP`, `POINTER_WHEEL_DOWN` in a file): each notch is a press and a release in one step, so read `wasPressed(action)`, never `isDown(action)`; the notches before one step give one edge. `Key.MINUS`, `Key.EQUAL` (the main-row key carrying `+`), `Key.NUMPAD_ADD` and `Key.NUMPAD_SUBTRACT` are ordinary keys. `getPressedCode()` returns them too, for a rebinding menu. Android reads no wheel. An adapter posts a turn with `DeviceEvents.wheel(notches)`, positive toward the player

## Read a pinch of two fingers on a touch screen (zoom, rotate, move a map, scale a selection)

- Module: `input-api`
- Types: `PinchGesture`, `PointerFilter`, `InputState`
- Example: `PinchZoomExample`
- Since: 11.0.0

Keep one `new PinchGesture()` (dead zone 2 pixels, or `new PinchGesture(deadZone)`) and a `PointerFilter` of the pointers that may pinch, in a field. Each step, after `advance()`, `pinch.update(state, filter)` or `pinch.update(state)`. A pinch starts when exactly two pointers inside the frame pass the filter, ends when one is lifted (`wasEnded()`), and ignores a third finger. `getScale()` is the change of the distance between the fingers since the last one given (`1` for none), `getRotation()` the turn in degrees, counter-clockwise on screen, `getCenterX()`, `getCenterY()` their midpoint in frame pixels, `getMoveX()`, `getMoveY()` its move in the step. For example `camera.getZoom().set(camera.getZoom().getValue() * pinch.getScale())`

## Record a run into a file and play it again: a ghost, an attract mode, a match to watch, a bug to reproduce, a test

- Module: `input-api`, `core`
- Types: `ReplayInfo`, `ReplayRecorder`, `Replay`, `ReplayPlayback`, `StateHash`
- Example: `ReplayExample`
- Since: 11.0.0

The simulation is deterministic: a constant step, the random source of the world seeded with `info.seed()`, nothing else read. `new ReplayRecorder(new ReplayInfo(game, version, setup, seed, stepSeconds, players, actions))` at the start; at each step, after the inputs advanced, `capture(player, state)` for each player and `addCommand(player, bytes, offset, length)` for what is not an action (an order at a place, the pointer), then the world updates, then `endStep()` or `endStep(hash)`. `recorder.toReplay().encode()` gives the bytes to save, `Replay.decode(bytes)` reads them (`IllegalArgumentException` for a damaged file). Playing: `new ReplayPlayback(replay)`, start the world from `replay.getInfo()`, then while `hasNext()`: `next()`, `advance(player, state)` in place of `state.advance()`, the commands (`getCommandCount()`, `getCommandPlayer(i)`, `getCommand(i)`), the world, `check(hash)`; `getDivergence()` is the first step that differs, or `NO_STEP`. The hash: one `StateHash`, `clear()`, `add(value)` for each value that matters, `get()`

## Edit a text with a caret in a field of your own, or write an input adapter that gives it

- Module: `input-api`
- Types: `TextEdits`, `TextEdit`, `InputState`, `DeviceEvents`, `TextSource`
- Example: `TextFieldExample`
- Since: 11.0.0

Take `TextField` of `ui` first. Else, after `advance()`, read `state.getTextEdits()` in order, `getCount()` entries: `getKind(i)`, `getValue(i)` (the code point of `TYPE`, the number of characters of `ERASE`), `getText(i)` of `PASTE`, `isSelecting(i)` for a move with shift. The keys are fixed and repeat, whatever the bindings. Do not also apply `getTypedText()`: the same characters. An adapter calls `events.setTextSource(source)`, `repeat(code)` and `paste(text)`
