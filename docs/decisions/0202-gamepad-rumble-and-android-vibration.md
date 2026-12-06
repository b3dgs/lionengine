# ADR-0202 — Gamepad rumble and Android vibration

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answers of 2026-12-06 to `OQ-214`: the recommended option of points 1 to 3, and "also the showcase games" for point 4); proposal written by the agent at the owner's request, rank 14 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-IN-007` (VALIDATED on 2026-12-06); keeps `REQ-IN-002`, `REQ-IN-005` and `REQ-PERF-001`
- Open questions resolved: `OQ-214` (points 1 to 4)
- Supersedes / superseded by: none; adds to [ADR-0097](0097-input-device-contract-and-awt-keyboard-and-mouse.md), [ADR-0121](0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md) and [ADR-0122](0122-android-input-keys-touches-gamepads-and-back-key.md), whose bodies stay as they are

## Context

A game cannot make a gamepad rumble or a phone vibrate: `input-api` has no output towards a device. SDL3, already used for the desktop gamepads (ADR-0121), drives the two motors of a gamepad (`SDL_RumbleGamepad`); Android drives the vibrators of a gamepad and of the phone (`Vibrator`, and from API 31 `VibratorManager` and `CombinedVibration`). The feature page is [`../features/input.md`](../features/input.md), batch 9; the options are those of `OQ-214`.

## Decision

1. **API** (point 1). Three default methods of `InputDevice`: `canRumble()` (`false` by default), `rumble(low, high, seconds)` (checks its arguments, then does nothing) and `stopRumble()` (does nothing). A device without motors keeps the defaults; an implementation calls `InputDevice.super.rumble` first, so that every device checks the same arguments. `FakeDevice` of the test JAR records the calls (`setMotors`, `getRumbleLow`, `getRumbleHigh`, `getRumbleSeconds`, `getRumbleCount`); `InputDeviceContract` checks the arguments on every device, and, through the hooks `hasRumble()`, `getMotors(device)` and `getRumbleTolerance()`, the rumble, its replacement, and its stop at a focus loss, a disconnection and a detachment.
2. **Model** (point 2). Two motors: `low`, the heavy low-frequency motor, and `high`, the light high-frequency motor, each an intensity in `[0, 1]`; a duration in seconds in `(0, InputDevice.MAX_RUMBLE_SECONDS]`, `10`. `NaN` and values out of range are `IllegalArgumentException`. A new call replaces the rumble running; both intensities `0` stop it, as `stopRumble()` does. A device with one motor takes the larger intensity. A device that cannot rumble (no motors, disconnected) ignores the call. The rumble stops at a focus loss, a disconnection, a detachment and a close, and new calls are ignored without the input focus. Called on the runtime thread; no allocation per call on the desktop.
3. **Desktop** (`input-sdl`). Each slot is an `SdlSlot` with a lock-free request (`AtomicLong`: low 16 bits, high 16 bits, milliseconds above; `-1` for none, `0` to stop) that the runtime thread sets and the gamepad thread takes at its next pump (every millisecond or so) to call `SDL_RumbleGamepad`: SDL expires the rumble itself. Intensities are scaled to `[0, 65535]`, the duration rounded to milliseconds, at least 1. A slot has motors when SDL reports `SDL_PROP_GAMEPAD_CAP_RUMBLE_BOOLEAN` for its gamepad. A focus loss stops the rumble of every slot on the gamepad thread and drops a pending request; closing a gamepad (removal, close) stops its rumble in SDL. `SdlBackend` gains `canRumble(handle)` and `rumble(handle, low, high, millis)`. The test `VirtualGamepad` has a rumble callback (`getLow()`, `getHigh()`), so that game tests check the rumble without hardware.
4. **Android** (point 3). The game declares `android.permission.VIBRATE` in its manifest; `input-android` does not, and its vibrator classes suppress the lint `MissingPermission` with that reason. Without the permission, `AndroidInput` (the keys-and-touch device, index 0) and the gamepads report `canRumble()` `false`. With it, `AndroidInput` vibrates the phone (`Vibrator`, one motor, `VibrationEffect.createOneShot`, the amplitude `max(1, round(i × 255))` or `DEFAULT_AMPLITUDE` without amplitude control); a gamepad vibrates its own vibrators: on API 31 and later its `VibratorManager`, two vibrators taking `low` and `high` in parallel (`CombinedVibration`), one taking the larger; on API 26 to 30 its single `Vibrator` (`InputDevice.getVibrator`, deprecated, isolated in one method). A focus loss stops the phone and every gamepad, a disconnection its gamepad, a detachment its device.
5. **Showcase and examples** (point 4). Fox Hop and Star Moth rumble on a hit every device of the player that can: the gamepad of the first slot and, on Android, the phone, with an on/off menu option `RUMBLE` saved as the settings member `"rumble"` (default on); pausing and leaving the play scene stop the rumble. `Showcase` gains `default void attachBuiltIn(InputDevice device)`, called by each launcher with its keyboard (desktop) or `AndroidInput` (Android), so that a game reaches the phone; the shared `Rumbles` holds up to `1 + GamepadSeats.SEATS` devices and drives them together. Values: Star Moth, a hit `(0.8, 0.4, 0.25 s)`, the moth destroyed `(1.0, 0.6, 0.6 s)`; Fox Hop, a hit `(0.7, 0.3, 0.2 s)`, a life lost `(1.0, 0.5, 0.5 s)`. The showcase application manifest declares `VIBRATE`, as does the verification application. Fox Hop had no gamepad play: at the owner's request of 2026-12-06 its first gamepad slot plays as in Star Moth (left stick or D-pad to run and move in the menu, `A` to jump and activate, `B` back, `START` pause, fixed buttons beside the keys of the settings), and its virtual buttons hide while that gamepad is connected. The example `GamepadSquare` binds `RUMBLE` to the button `A` and the space key and rumbles `(1.0, 0.5, 0.3 s)`.

## Options considered

- **Recommended (taken) for points 1 to 3**, see `OQ-214`; point 4 took the showcase option rather than the example only.
- Point 1: a separate `Rumble` capability looked up from the device (one more type for three methods); an output queue through the inbox (latency of one step, allocation).
- Point 2: one intensity (loses the two motors of most gamepads); a duration in steps (tied to the step rate).
- Point 3: the library manifest declares `VIBRATE` (every game gets the permission); no phone vibration (touch games get no feedback).
- Point 4: the example only (the showcase games keep no feedback).

## Consequences

- Positive: a game gives force feedback on desktop gamepads, Android gamepads and the phone through one call, with no frontend type.
- Negative: the desktop rumble reaches SDL at the next pump of the gamepad thread (about 1 ms); a phone vibration has one motor; the rumble cannot be checked on hardware by the CI.
- Neutral: AWT and GLFW keyboards keep the defaults; `InputDeviceContract` checks the arguments of every device.

## Validation

`FakeDeviceRumbleTest` and the `InputDeviceContract` cases in `input-api`; `GamepadSlotsRumbleTest`, `SdlGamepadsTest.testRumble`, `SdlGamepadsContractTest` and the native `SdlGamepadsNativeTest.testRumble` (virtual gamepad) in `input-sdl`; `AndroidRumbleTest` (JVM) and `AndroidInputTest.testRumble` (emulator) for `input-android`; `GamepadDesktopTest` for the example; `RumblesTest`, the `RumbleTest` of Fox Hop and Star Moth and the `GamepadTest` of Fox Hop in `showcase`; the `api-index.md` entry.
