# ADR-0535 — Any gamepad against a keyboard in Crimson Fell

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened") and agent
- Related requirements: `REQ-IN-007`, `REQ-IN-005`
- Open questions resolved: `OQ-341` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0521](0521-what-each-player-of-crimson-fell-plays-with.md) decision 1 (the gamepad of a player on `AUTO`)

## Context

With "Plays with" on `AUTO`, a player has its keys and the gamepad of its rank. When the crimson player chose `KEYBOARD` and one gamepad is plugged in, that gamepad is the first one and plays for nobody: the azure player waits for the second.

## Decision

1. **A player on `AUTO` whose opponent chose `KEYBOARD` has any gamepad**, besides its own keys, on either side. The rest of ADR-0521 decision 1 stands: the gamepad of its rank otherwise, the other one when the opponent chose that one, both sets of keys and any gamepad for a player alone.
2. **With two gamepads plugged in, both play for it**, as for a player alone: the last one used rumbles, and unplugging either pauses the match (ADR-0521 decisions 5 and 8).

## Options considered

### The azure player chooses its gamepad in the menu

Nothing changes in the code, but the only gamepad of the machine does nothing until its player finds the option.

## Consequences

- Positive consequences: one player takes the keyboard, the other the gamepad that is there, without a second option to set.
- Costs / constraints: a second gamepad left plugged in plays for the same player, and pauses the match when it goes.
- Impact on modules and APIs: `showcase` only, `Seating` of the package `fell.app.input`. No text of the menu states the rule, so the strings files do not change.
- Impact on tests and documentation (including Android/DEX compatibility): `ControlsTest.testAnyGamepadAgainstKeyboard`; [`engine-features.md`](../engine-features.md).

## Validation

`ControlsTest` of `fell.app.input`, for both sides. Accepted on the request of the owner of 2026-12-27.
