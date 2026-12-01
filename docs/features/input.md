# Feature: input actions

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 3 (`input-api`, `input-awt`), Phase 4 (`input-android`, desktop gamepads `input-sdl`)
- Affected modules: `input-api`, `input-awt`, `input-sdl`, `input-android`, `platform-api` (focus listener, batch 7), `test-support`, `examples`
- Requirements: `REQ-IN-001` to `REQ-IN-005`, `REQ-MP-001`, `REQ-DET-001`
- Applicable ADRs: [`ADR-0121`](../decisions/0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md) (batch 7), [`ADR-0122`](../decisions/0122-android-input-keys-touches-gamepads-and-back-key.md) (batch 5), [`ADR-0111`](../decisions/0111-bitmap-font-and-key-capture.md) (batch 6), [`ADR-0099`](../decisions/0099-input-focus-loss-hot-plug-players-and-recording.md) (batch 4), [`ADR-0098`](../decisions/0098-input-analog-values-dead-zone-and-pointer-positions.md) (batch 3), [`ADR-0006`](../decisions/0006-display-scaling-effective-result-and-fallback-orders.md), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0024`](../decisions/0024-determinism-performance-budgets-and-desktop-support.md), [`ADR-0035`](../decisions/0035-input-actions-devices-and-step-edges.md), [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md), [`ADR-0040`](../decisions/0040-thread-hand-off-contracts-in-core-and-loop-wiring.md), [`ADR-0046`](../decisions/0046-display-state-owned-by-the-platform-and-presentation-geometry.md)
- Open questions involved: `OQ-189` (physical gamepads on macOS beside AWT, batch 7)

## Objective

Let game logic read actions ("jump", "move") instead of devices, with every press seen by exactly one simulation step, on desktop and Android.

## Out of scope

Text entry (a later character stream); gestures beyond pointer press, move and release; gamepad rumble, motion sensors, touchpads and custom mapping strings (ADR-0121).

## Expected behavior

- **Devices and codes:** keyboard keys, pointer buttons and position (mouse and touch, one contract with a pointer index; mouse is pointer 0), gamepad buttons and axes in a standard layout (A, B, X, Y, shoulders, triggers, sticks, D-pad, start, back). Codes are engine-defined `int` constants; adapters map platform codes to them.
- **Actions and bindings:** the game declares actions, digital or analog, each with an id; `Bindings` maps codes to actions (several codes per action); built in code or read from a definition file (`"format": "lionengine.bindings"`, `"version": 1`, an object `actions` of action id → array of code names). A digital action is down when any binding is down; an analog action takes the binding of largest magnitude; a key bound to an analog action gives `-1`, `0` or `1` as declared by the binding.
- **Per-step edges (`InputState`):** raw events arrive through the inbox (as `core` `InboxEvent`s posted by the adapters, ADR-0040) and update a pending state at the start of an iteration. Each `InputState` is advanced once per update step, before the scene update, by the loop's update callback wired by the application or `composition` (ADR-0040). At each update step the action state exposes `isDown`, `wasPressed`, `wasReleased`. An edge belongs to exactly one step: the first step that runs after it arrived; with no step in an iteration it waits; a press and release before the same step make `wasPressed` and `wasReleased` both true in that step while `isDown` is false.
- **Analog:** sticks in `[-1, 1]` per axis with a radial dead zone, default 0.15: magnitudes below it are 0, above it are rescaled to `[0, 1]`; triggers in `[0, 1]`.
- **Pointer:** positions in logical-frame pixels after the inverse of the scaling policy: adapters post device-pixel positions, and their inbox events convert them at delivery, on the runtime thread, with the platform's presentation geometry (ADR-0046); outside the presented frame the position is flagged outside. World positions come from the camera (`REQ-CAM-007`).
- **Focus loss** releases every held input (edges emitted at the next step). **Hot-plug:** gamepad connected and disconnected events; a device keeps its index while connected. Key repeat is ignored.
- **Desktop gamepads** (batch 7, ADR-0121): SDL3 through LWJGL, without a window, in `input-sdl`; the game sets the number of gamepad slots (4 by default, device indices 1 to n, index 0 staying the keyboard and mouse); a gamepad takes the lowest free slot and keeps it while connected, extra gamepads wait; the platform tells its focus changes to `FocusListener`s, and the adapter releases its gamepads on focus loss.
- **Players:** a `Player` is a set of devices plus a `Bindings`; each player has its own `InputState`.
- **Recording:** the action states of each step are plain values that can be recorded and replayed (ADR-0024); an `InputState` can be driven from such recorded values instead of devices, which `multiplayer` uses for remote players and for replay (ADR-0038).

## Envisaged APIs / contracts

Canonical names (ADR-0037): `Action`, `Bindings`, `InputState`, `Player`; adapters in `input-awt` (through `AwtSurface`), `input-sdl` (`SdlGamepads`, ADR-0121) and `input-android` (`AndroidInput`, through the input listener hook of `AndroidPlatform`, ADR-0122).

## Batches (order)

1. Codes, actions, bindings, per-step edges with a fake device in the `input-api` test JAR (`REQ-IN-001`, `REQ-IN-003`, ADR-0045).
2. `input-awt`: keyboard and mouse (`REQ-IN-002`).
3. Analog values, dead zone, pointer inverse scaling (`REQ-IN-004`).
4. Focus loss, hot-plug, players (`REQ-IN-005`, `REQ-MP-001`).
5. `input-android` (Phase 4), [`android-frontend.md`](android-frontend.md) batch 3, whose page holds its expected behavior: keys, touch pointers, gamepads with hot-plug, focus loss, and the back key `Key.BACK` (ADR-0122).
6. Key capture: the first button pressed in a step (`REQ-IN-006`, ADR-0111), added at the owner's request of 2026-11-30 for the showcase games, before batch 5.
7. Desktop gamepads: `input-sdl` on SDL3 through LWJGL, with the platform focus listener (`REQ-IN-002`, `REQ-IN-005`, ADR-0121), added at the owner's request of 2026-12-01 (Phase 4), beside the Android track.

## State (2026-12-01)

Batches 1 to 7 are done. Physical gamepads on macOS beside AWT wait for `OQ-189`; the split-screen views come with `composition`.

Batch 1 (2026-11-30), codes, actions, bindings and per-step edges, with the example `InputExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0096`](../decisions/0096-input-codes-actions-bindings-and-per-step-edges.md) (owner answers and delegation of the batch):

- Codes: one flat `int` space with a range per device kind, constants in `Key` (`[0x0100, 0x01FF]`, 69 keys; batch 5 added `BACK`, `0x0145`, the Android back key, ADR-0122), `PointerButton` (`[0x0200, 0x02FF]`: `LEFT`, also a touch, `RIGHT`, `MIDDLE`) and `GamepadButton` (`[0x0300, 0x03FF]`: `A`, `B`, `X`, `Y` by position, shoulders, stick clicks, D-pad, `START`, `BACK`). In a file a code is named by its device prefix and constant name (`KEY_SPACE`, `POINTER_LEFT`, `GAMEPAD_A`), case-sensitive; `InputCodes.isCode`, `isName`, `getCode`, `getName`. Sticks and triggers are the axes of batch 3, pointer positions come with batch 3.
- Actions: the record `Action(int id, String name, ActionKind kind)`, id in `[0, 255]` and kept dense (it indexes the tables), name used by the file, kind `DIGITAL` or `ANALOG`; an analog action can be declared but no code bound to it until batch 3, which made it bindable.
- Bindings: immutable `Bindings`, built by `BindingsBuilder.declare(action)`, `bind(action, code)`, `build()`, or read by `Bindings.read(root, actions)` from a parsed `lionengine.bindings` file, version 1, where every action the game passes is required (an empty array for an unbound action). Several codes per action and several actions per code; a repeated code, an unknown code or action name, a code bound to an analog action, a missing action and a wrong header are refused (`DefinitionException` with file, line, column and JSON path for a file, `IllegalArgumentException` in code).
- `InputState`: `press(code)` and `release(code)` from the delivery of an adapter's inbox events (key repeat and the release of a code not held ignored), `advance()` once per update step before the scene update, then `isDown`, `wasPressed`, `wasReleased`. Edges are per action (first held code, last released code), each seen by the first step after it arrived; a press and release before one step give both edges with `isDown` false. `setBindings(bindings)` rebinds and keeps the held codes, emitting the edges the change causes at the next step. Nothing allocated per step. The adapter-side contract and its suite come with `input-awt` (batch 2); recording and replay with batch 4.
- Fake device: `FakeDevice` of the `input-api` test JAR posts presses, releases and taps to an `Inbox` with reused events.
- Tests: `InputCodesTest`, `ActionTest`, `BindingsBuilderTest`, `BindingsTest` (the file and every refusal with its message), `InputStateTest` (press, hold, release, tap, release and press again, waiting edges, several codes, shared codes, repeat, rebinding, refusals), `InputStateLoopTest` (a `GameLoop` on a controllable clock at 30, 60 and 120 steps per second: zero, one and several steps per iteration, taps, each edge exactly once over 1,000 irregular frames, determinism, no allocation over 10,000 iterations), `InputExampleTest`; device test `InputTest` on API 21.

Batch 2 (2026-11-30), the device contract and `input-awt` keyboard and mouse buttons, with the example `InputDesktop` and its API-index row. The details this page leaves to the batch follow [`ADR-0097`](../decisions/0097-input-device-contract-and-awt-keyboard-and-mouse.md) (owner answers and delegation of the batch):

- Device contract: `InputDevice` in `input-api`, `attach(state)` (detaching from another state first), `detach()` (releases in the state every code the device holds, edges at the next step, then drops its events), `isAttached()`; created detached; a code held at the attachment counts from its next press. Abstract suite `InputDeviceContract` in the `input-api` test JAR (routing, key repeat, tap, detach, change of state, events from another thread each seen by exactly one step with zero, one and several steps per iteration).
- Device events: `DeviceEvents` in `input-api` implements it for every adapter: `press(code)` and `release(code)` from one platform thread post preallocated events from a ring (`DEFAULT_CAPACITY` 1,024, the default inbox capacity), freed at their delivery; when the ring or the inbox is full the event is dropped and counted (`getDroppedCount()`); key repeat is not posted. Nothing allocated per event. `FakeDevice` is built on it.
- `AwtInput` (`input-awt`): `new AwtInput(platform, inbox)` before the start, on a platform with `AwtSurface`; listeners on the canvas, focus traversal keys off so that `TAB` reaches the game. Keys by AWT key code and location (left and right `SHIFT`, `CONTROL`, `ALT`, unknown location left, `ALT_GRAPH` right `ALT`, numeric keypad none), mouse buttons 1 to 3 as `LEFT`, `MIDDLE`, `RIGHT`; anything else dropped. No pointer position (added by batch 3), no focus loss (batch 4).
- Tests: `DeviceEventsTest`, `DeviceEventsContractTest`, `AwtCodesTest`, `AwtInputTest` (mapping, ignored events, drops, no allocation per event), `AwtInputContractTest`, headless; `AwtInputWindowTest` and `InputDesktopTest.testWindow` in a real window with a robot (tag `platform`); `InputDesktopTest` headless; device test `InputTest` on API 21 extended to `DeviceEvents`.

Batch 3 (2026-11-30), analog values, the dead zone and the pointer positions, with `InputExample` and `InputDesktop` extended and their API-index rows. The details this page leaves to the batch follow [`ADR-0098`](../decisions/0098-input-analog-values-dead-zone-and-pointer-positions.md) (owner answers and delegation of the batch):

- Axes: `GamepadAxis` in `[0x0400, 0x04FF]` (`LEFT_X`, `LEFT_Y`, `RIGHT_X`, `RIGHT_Y` in `[-1, 1]`, Y down; `LEFT_TRIGGER`, `RIGHT_TRIGGER` in `[0, 1]`), file names `GAMEPAD_AXIS_LEFT_X`; `InputCodes.LIMIT` `0x0500`, `InputCodes.isAxis`; axes are bound to analog actions only and are not pressed or released.
- Analog bindings: `BindingsBuilder.bind(action, code, sign)` (sign `-1` or `1`; a digital action takes `1` only) and `bind(action, axis, sign, deadZone)` (dead zone in `[0, 1)`, axes only, default `Bindings.DEFAULT_DEAD_ZONE` 0.15); in a file `"-KEY_LEFT"` gives the sign `-1` and an object `{"code": "GAMEPAD_AXIS_LEFT_Y", "deadZone": 0.2}` a dead zone, every refusal with its position.
- Analog values: `InputState.setAxis(axis, value)` from an inbox event (clamped), `getValue(action)` a `double` computed at `advance()`: the binding of largest magnitude, the first on a tie; a button gives its sign while held; a stick axis takes the radial dead zone of its stick (at or below it `0`, above it the magnitude rescaled to `[0, 1]`, capped at `1`, in the stick direction); a trigger the same on its value. A level, not an edge; nothing allocated per step.
- Pointers: `InputState.POINTERS` (10, the mouse is `0`), `setPointer(pointer, x, y, inside)` from an inbox event, `getPointerX`, `getPointerY` in logical-frame pixels and `isPointerInside`, taken at `advance()`; a pointer starts at `(0, 0)`, outside. `DeviceEvents.move(pointer, deviceX, deviceY)`, `exit(pointer)` and `axis(axis, value)` share the event ring; positions are converted at delivery by the `PointerConversion` of the device (`input-api` interface, the methods of `PresentationGeometry`); `detach` also resets the axes and flags the pointers outside.
- `AwtInput`: a mouse motion listener posts the mouse as pointer `0` in device pixels (AWT units times the canvas's configuration scale) when it moves, is dragged or enters, its exit when it leaves; converted with the inverse of `Platform.getPresentationGeometry()` at delivery, flagged outside beyond the presented frame. No gamepad on desktop (a recorded dependency is needed).
- Contract: `InputDeviceContract` checks axes (`hasAxes()`) and pointers (`hasPointer()`, sample positions, exit, detach, positions from another thread) for the devices that have them; `FakeDevice` gains `axis`, `move` and `exit`.
- Tests: `InputStateAnalogTest`, `InputStatePointerTest`, `DeviceEventsAnalogTest` (the conversion at delivery, no allocation per event), `BindingsBuilderTest`, `BindingsTest`, `InputCodesTest` extended, `AwtInputPointerTest` (inverse scaling for `FIT`, `INTEGER`, `STRETCH`, inside and outside, a resize between post and delivery, enter, drag, exit, no allocation), `AwtInputWindowTest` with the mouse position (tag `platform`), `InputExampleTest`, `InputDesktopTest`; device test `InputTest` on API 21 extended to the analog values and the pointer positions.

Batch 4 (2026-11-30), focus loss, hot-plug, players and recording, with the example `PlayersExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0099`](../decisions/0099-input-focus-loss-hot-plug-players-and-recording.md) (owner answers and delegation of the batch):

- Focus loss: `DeviceEvents.releaseAll()`, posted by the adapter from its platform thread when the application loses the focus, releases at delivery every code the device holds and sets its axes to `0` (released edges at the next step), keeps it attached and its pointer positions; a key still held counts from its next press. `AwtInput` posts it from a focus listener on the canvas (window deactivated or focus moved); `platform-api` is unchanged.
- Hot-plug: `InputDevice.getIndex()` (in `[0, InputState.DEVICES)`, `DEVICES` 16, chosen by the adapter, constant) and `isConnected()`; `DeviceEvents(inbox, capacity, conversion, index, connected)` and `connect()`, `disconnect()` through the ring; at delivery the attached state gets `wasConnected(index)` or `wasDisconnected(index)` at the next step, each seen by exactly one step; a disconnection first releases what the device holds and flags its pointers outside; a disconnected device posts nothing. One `DeviceEvents` per gamepad slot keeps the index of a plugged gamepad while it is connected. `AwtInput` is index `0`, always connected; no desktop gamepad (a recorded dependency is needed).
- Players: `Player(bindings)` owns its `InputState` (`getState()`); `assign(device)` attaches a device (moving it from another player, which releases what it held there), `unassign`, `isAssigned`, `getDevices()`; `InputDevice.isAttachedTo(state)` tells a player that a device moved away. The game advances each player's state once per step.
- Recording: `ActionFrame` holds the action states of one step as plain values (per digital action down, pressed, released; per analog action its value), with setters for decoded frames, `copy`, `clear` and value equality; `InputState.capture(frame)` copies the current step, `InputState.advance(frame)` advances from a frame instead of the devices (pending action edges consumed, held codes kept, pointer positions and device edges from the devices). Frames and states declare the same actions. Nothing allocated per step.
- Contract: `InputDeviceContract` requires `focusLost(device)` and checks an optional hot-plug capability (`hasConnection()`, `createSlot`, `connect`, `disconnect`); `FakeDevice` gains `focusLost`, `connect`, `disconnect` and a constructor with an index and a connection.
- Tests: `DeviceEventsFocusTest`, `ActionFrameTest`, `InputStateRecordingTest` (300 recorded steps replayed give identical states), `PlayerTest`, `DeviceEventsContractTest` and `AwtInputContractTest` with the new contract tests, `AwtInputTest` (focus loss, no allocation), `AwtInputWindowTest.testFocusLost` (a key held by a robot is released when another window takes the focus, tag `platform`), `PlayersExampleTest` (two players, hot-plug and focus loss in a `GameLoop` at 30, 60 and 120 steps per second, the replay ending where player 1 ended); device test `InputTest` on API 21 extended to focus loss, hot-plug, players and the replay.

Batch 5 (2026-12-01), `input-android`, with [`android-frontend.md`](android-frontend.md) batch 3, the examples `TouchTargets`, `TouchTargetsDesktop` and `TouchTargetsAndroid` and their API-index rows. The details follow [ADR-0122](../decisions/0122-android-input-keys-touches-gamepads-and-back-key.md) (owner answers and delegation of the batch):

- Surface hook: `AndroidInputListener` and `AndroidPlatform.addInputListener` in `platform-android`; the surface offers its key, touch and generic motion events to the listeners before its own handling, and the back key (and the API 33 back callback, as a down then an up event) before the close request.
- `AndroidInput(platform, inbox)`: keys and touches as one device (index `0`, always connected), one device per gamepad slot (`GAMEPADS` = 15, `getGamepad(slot)`, index `slot + 1`, created disconnected). Keys by position (US layout, left and right modifiers, the directional keys as arrows), a repeated key down never a press, other keys passed on to the system; `Key.BACK` for the back key, which stays the close request unless the attached state binds it. Touches: the lowest free pointer index in `[0, 10)`, positions converted at delivery, the pointer flagged outside at the end of its touch, pointer `0` also `PointerButton.LEFT`, a cancel ending every touch. Gamepads: the lowest free slot while connected (`InputManager.InputDeviceListener` or the first event), buttons by position, sticks, triggers and hat. Focus loss releases everything held, positions kept.
- Tests: JVM tests in the Gradle module (`AndroidCodesTest`, `AndroidTouchesTest`, `AndroidGamepadsTest`, `AndroidRouterTest`, `AndroidRouterContractTest` binding `InputDeviceContract`); `TouchTargetsTest`, `TouchTargetsDesktopTest` (headless and a real window, tag `platform`); `InputCodesTest` and `AwtCodesTest` with `Key.BACK`; device test `AndroidInputTest` on API 21.

Batch 6 (2026-11-30), key capture, with the example `KeyCaptureExample` and its API-index row. The details follow [ADR-0111](../decisions/0111-bitmap-font-and-key-capture.md):

- `InputState.getPressedCode()`: the code of the first button pressed in the current step, in delivery order, bound to an action or not (a key, a pointer button or a gamepad button, never an axis), `InputState.NO_CODE` when none; seen by exactly one step like an edge, so the press that starts a capture is not captured; key repeat ignored; taken from the devices by `advance(ActionFrame)` too. Nothing allocated.
- Tests: `InputStatePressedCodeTest`, `KeyCaptureExampleTest`; device test `InputTest.testPressedCode` on API 21.

Batch 7 (2026-12-01), desktop gamepads through SDL3 and the platform focus listener, with the example `GamepadDesktop` and its API-index row. The details follow [ADR-0121](../decisions/0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md) (owner answers and delegation of the batch):

- Module `input-sdl` (desktop only, Java 25): `SdlGamepads(platform, inbox)` with `DEFAULT_SLOTS` (4) slots or `SdlGamepads(platform, inbox, slots)` with 1 to `MAX_SLOTS` (15); `getSlot(index)` for the device indices 1 to `getSlotCount()`, each an `InputDevice` created disconnected; `getDroppedCount()`; `close()` (`AutoCloseable`). LWJGL 3.4.3 (`lwjgl`, `lwjgl-sdl` with SDL3 3.4.14) and their natives of Linux, macOS and Windows, x64 and arm64, at runtime; the aggregator property `lwjgl.version`.
- Thread: the daemon thread `lionengine-gamepad` initializes `SDL_INIT_GAMEPAD` alone (no video, no window), waits at most 10 ms per SDL event (SDL queues them, no tap is lost) and posts through the `DeviceEvents` of the slots; the constructor returns once SDL is initialized and throws `IllegalStateException` when it cannot be (SDL failure, natives missing, another adapter open: one per process). No allocation per event on that thread once warmed up (measured).
- Slots: a gamepad added, or present at the start, takes the lowest free slot and keeps it while connected (`wasConnected`, `wasDisconnected` at the next step; unplugging releases what it held); when all are taken, up to 16 more wait in the order they came and take the next slot freed.
- Mapping: south, east, west and north to `A`, `B`, `X`, `Y`, the shoulders, the stick clicks, the D-pad, `START`, `BACK`; sticks `[-32768, 32767]` scaled to `[-1, 1]` with Y down, triggers `[0, 32767]` to `[0, 1]`; the guide button, the paddles, the touchpad and the joysticks without a gamepad mapping are dropped.
- Focus: `platform-api` gains `FocusListener` and `Platform.addFocusListener`, `removeFocusListener`, called on the runtime thread at the delivery of `FOCUS_GAINED` and `FOCUS_LOST` by `AwtPlatform`, `HeadlessPlatform` and `AndroidPlatform` (`PlatformContract.testFocusListener`). The adapter listens to it: a focus loss releases what the slots hold at the next step, even when the focus came back before its thread saw it, and buttons and axes are dropped until the focus is back.
- Close: the slots with a gamepad are disconnected (their release delivered), the gamepads closed and SDL quit.
- JVM options of a game using it: `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` (warnings only).
- Tests: `SdlCodesTest`, `GamepadSlotsTest` (allocation included), `SdlGamepadsTest`, `SdlGamepadsContractTest` (`InputDeviceContract` with hot-plug and axes; the suite gains `getAxisTolerance()`), all on a fake SDL; `SdlGamepadsNativeTest` on the real natives with SDL virtual gamepads (`VirtualGamepad` of the test JAR), in the normal build of every desktop system; `SdlGamepadsDeviceTest` with a physical gamepad (tag `gamepad-device`, profile `gamepad-device-tests`, never CI); `PlatformContract.testFocusListener`; `GamepadDesktopTest` headless and in a real window (tag `platform`); device test `AndroidPlatformTest` extended to the focus listener. Physical gamepads on macOS beside AWT: `OQ-189`.

## Lifecycle and concurrency

Adapters post from platform threads to the inbox; everything else runs on the runtime thread.

## Units and Android/DEX compatibility

Pixels for pointers, dimensionless axes. `input-awt` and `input-sdl` desktop only (`input-sdl` ships the LWJGL and SDL3 natives of Linux, macOS and Windows, x64 and arm64); `input-android` uses platform APIs.

## Dependencies

`input-api` on `core`; `input-awt` on `input-api`, `platform-api`, `platform-awt`; `input-sdl` on `input-api`, `platform-api` and LWJGL (`lwjgl`, `lwjgl-sdl`, ADR-0121); `input-android` on `input-api`, `platform-api` and `platform-android` (the input listener hook, ADR-0122).

## Tests

Controllable-clock tests with zero, one and several steps per iteration; a tap within one step; several bindings per action; analog largest-magnitude rule; dead zone and rescale; inverse scaling for `FIT`, `INTEGER`, `STRETCH`; focus loss; hot-plug; two players; record and replay give identical states; desktop gamepads on the real SDL natives with virtual gamepads, physical ones under the tag `gamepad-device`.

## Acceptance criteria

- [x] `REQ-IN-001` and `REQ-IN-003` verified (batch 1).
- [x] `REQ-IN-002` on desktop: keyboard and mouse buttons through `input-awt` (batch 2).
- [x] `REQ-IN-004`: analog values with the dead zone, pointer positions with the inverse scaling (batch 3).
- [x] `REQ-IN-005`: focus loss releases with edges at the next step, hot-plug events keep device indices (batch 4).
- [x] `REQ-MP-001`, input side: players with their own devices and bindings, `PlayersExample` (batch 4); the split-screen demonstrator with two views comes with `composition` (Phase 5 roadmap item).
- [x] `REQ-IN-002` on desktop: gamepads through `input-sdl`, `GamepadDesktop` (batch 7); physical gamepads on macOS beside AWT wait for `OQ-189`.
- [x] `REQ-IN-002` on Android: keys, touch pointers and gamepads through `input-android` (batch 5).
- [x] `REQ-IN-006`: key capture, `KeyCaptureExample` (batch 6).
- [x] Complete Javadoc; headless example (bind keys, read edges and analog values, aim at the pointer, `InputExample`); desktop example (`InputDesktop`, mouse aim); two players, hot-plug, focus loss and replay (`PlayersExample`); API-index entries.
