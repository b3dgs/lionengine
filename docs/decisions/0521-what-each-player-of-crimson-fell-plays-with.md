# ADR-0521 — What each player of Crimson Fell plays with

- Status: ACCEPTED
- Date: 2026-12-26
- Decision makers: owner (request of 2026-12-26: "Add Crimson Fell full gamepad support, and two players gamepad support (keyboard and gamepad)"); agent for the choice of the devices and the rest below, the details reviewed in the pull request
- Related requirements: `REQ-DOC-001`, `REQ-IN-002`, `REQ-IN-004`, `REQ-IN-005`, `REQ-IN-007`, `REQ-IN-016`, `REQ-SAVE-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 9 of [ADR-0504](0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md) in part, the gamepad each player has; the keys and the buttons stand

## Context

In Crimson Fell the first gamepad always played the crimson soldier and the second one the azure soldier. With one gamepad, the player of the keyboard could only be the azure one, with its own keys. The second gamepad did not play the menu, the help lines named keys to a player who held a gamepad, a key option opened with a gamepad waited for a key that a gamepad does not have, and a gamepad unplugged left its soldier standing under the blows.

## Decision

1. **Each player has an option, "Plays with"**, at the top of the page of its controls, kept in the settings (`crimson_device`, `azure_device`):
   - `AUTO`, the default: its keys, and the gamepad of its rank, the first one for the crimson player. When the opponent chose that gamepad, it has the other one. A player alone against the computer has both sets of keys and any gamepad;
   - `KEYBOARD`: the keys, and no gamepad;
   - `PAD_1`, `PAD_2`: that gamepad, and no key. While it is not plugged in, the keys of the player take its place, so that no choice leaves a player without a device.
2. **Two players never share a gamepad**: the option passes over the one the opponent chose, and a settings file that gives one gamepad to both leaves the azure player on `AUTO`.
3. **The whole keyboard.** When a player plays with the gamepad it chose, the player of the keyboard has both sets of keys.
4. **The keyboard and both gamepads play the menu**, the pause and the way out: each gamepad is shared (`InputDevice.share`, [ADR-0519](0519-one-input-device-shared-by-several-players.md)) by the state of the menu and by a state of its own, which plays the soldier.
5. **A gamepad unplugged pauses the match** when it plays for a player of that match.
6. **The help lines follow the device used last**: a button or a stick of a gamepad, then its buttons are named in the menu, in the pause and at the end of a match; a key, a click or a tap, or no gamepad left, then the keys or the touch screen again. The page of the controls tells which gamepads are plugged in.
7. **`B` and the back button give up the capture of a key**, as `ESCAPE` does.
8. **The rumble** goes to the gamepads that play for the soldier hit; to the one used last for a player alone who may use any.

## Options considered

- **Taken**: one option per player, with a default that keeps what the game did.
- A screen where each player joins with a button before a match. Rejected: one more step before each match, also for one player alone.
- The gamepad given to the player who presses a button first. Rejected: the side of a player would change from one match to the next.
- The gamepad exchanged with the opponent when both want it, as the keys are. Rejected: going through the values of one option would change the other one.
- The buttons of the gamepad changed by the player. Left out: attack, block and hop each have a button under the thumb, and the first two more than one.

## Consequences

- Positive: a keyboard and one gamepad, or two gamepads, play on the sides their players want, from the menu to the end of a match.
- Costs: one more option on each page of controls.
- Modules and APIs: `showcase` only; no engine change, no dependency. Reading a step allocates nothing. Android/DEX: nothing new.
- Tests: `ControlsTest` (each choice, the gamepad unplugged, the menu, the rumble), `SettingsTest`, `SettingsSaveTest`, `GamepadGameTest` (the menu with either gamepad, the page of the controls, the keyboard against a gamepad, the pause of a gamepad unplugged), `TouchGameTest`, `StringsTest`.
- Limit: checked with the gamepads of the tests, not with a physical one.

## Validation

ACCEPTED, asked by the project owner on 2026-12-26. Checked by the tests above and by captures of the page of the controls.
