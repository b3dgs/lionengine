# ADR-0519 — One input device shared by several players

- Status: ACCEPTED
- Date: 2026-12-26
- Decision makers: owner (request of 2026-12-26: fill the gaps that the versus and co-op modes of a game found in the engine, among them two players on one keyboard); agent for the methods and the details below, reviewed in the pull request
- Related requirements: `REQ-IN-016`, `REQ-MP-001`, `REQ-IN-005`, `REQ-IN-007`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 5 of [ADR-0099](0099-input-focus-loss-hot-plug-players-and-recording.md) in part: a device may belong to several players at once

## Context

Two players on one keyboard is the oldest way to play together, and each needs its own actions on its own keys. A `Player` owns an `InputState` with its bindings, but a device fed one state only: `assign` took the keyboard from the first player. A game had to write a device of its own, which received the keys of the platform and gave them to two others, with the held codes, the focus loss and the rumble done again.

## Decision

1. **`InputDevice.share(InputState)`** attaches the device to one more state, beside those it has. Each state sees every event of the device and reads it with its own bindings. A state that already has the device is left as it is.
2. **`attach(InputState)` keeps its meaning**: this state alone. It leaves every other state, and keeps what the device holds in this one when the device was shared with it.
3. **`detach(InputState)`** leaves one state, and changes nothing for the others, nor when the device is not attached to it. `detach()` leaves them all. What the device holds is released in each state left, by the rules of a detachment.
4. **What a device holds is kept by state.** A code held when a state joins counts there from its next press, as at any attachment. A focus loss and a disconnection release in every state.
5. **The rumble belongs to the device.** It stops when the last state leaves, not before.
6. **`Player.share(InputDevice)`** assigns the device to this player too. `Player.unassign` leaves the others theirs; `Player.assign` still takes the device from everyone.
7. **The back key on Android.** The request to close is refused while one of the states of the built-in device binds `Key.BACK`.

## Options considered

- **Taken**: several states for a device, two methods more on `InputDevice` and one on `Player`.
- One player whose bindings hold the actions of both ("jump 1", "jump 2"). Rejected: the logic of a player could no longer be written once for every player, and a gamepad picked up by the second one could not take its place.
- A device made of another one, in `input-api`. Rejected: it repeats the held codes, the focus loss, the hot-plug and the rumble of the device it wraps, and the game has to know which one to give to whom.
- `attach` that adds a state, without `share`. Rejected: assigning a device to another player would no longer take it from the first, which games rely on.

## Consequences

- Positive: two players on one keyboard take one line each, on every platform, and one of them may leave for a gamepad.
- Costs: an event is applied once per state. A device with one state does what it did.
- Modules and APIs: `input-api` (`InputDevice.share`, `InputDevice.detach(InputState)`, `Player.share`, both `DeviceEvents` and `AdapterDevice`), `input-android`. An `InputDevice` written by a game has two methods more to implement; one that extends `AdapterDevice` has none.
- Tests: `InputDeviceContract` (`testShare`, `testShareEnded`, `testRumbleStopped`) on every adapter, `PlayerTest.testShare`, `AndroidRouterTest.testCloseRequestShared`, `SharedKeyboardExampleTest`. No allocation per event. Android/DEX: arrays and lists only, no API above the minimum level.

## Validation

ACCEPTED, asked by the project owner on 2026-12-26. Checked by the tests above.
