# ADR-0522 — The buttons of the gamepads of Crimson Fell

- Status: ACCEPTED
- Date: 2026-12-26
- Decision makers: owner (request of 2026-12-26: "Add gamepad button remapping to Crimson Fell"); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-DOC-001`, `REQ-IN-001`, `REQ-IN-006`, `REQ-SAVE-006`, `REQ-SAVE-007`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part decision 9 of [ADR-0504](0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md), the fixed buttons of the gamepads, and decision 7 of [ADR-0521](0521-what-each-player-of-crimson-fell-plays-with.md), on the pages of the buttons, where `B` is a button to choose

## Context

The keys of Crimson Fell are chosen in its menu, the buttons of the gamepads are fixed: `X` attacks, `B` blocks, `A` hops.

## Decision

1. **Each player has its own buttons**, to attack, to block and to hop, on a page "Gamepad buttons" opened from the page of its controls. They follow the player, not the gamepad: whichever gamepad the player has plays with them.
2. **A button chosen is `A`, `B`, `X`, `Y`, a shoulder, a stick pressed or a trigger** (`KeySlots.isButton`). The stick and the pad walk and aim, `START` pauses and the back button goes back: they stay fixed, as do the buttons of the menu.
3. **A button of another action exchanges with it**, as the keys do.
4. **The capture** waits for the next button of either gamepad and ignores what cannot be chosen. `ESCAPE` or the back button of a gamepad gives it up; `B` does not, since it is a button to choose.
5. **The other buttons that act stay while they are free**: `Y` attacks, the right shoulder and the triggers block, unless the player chose them for an action.
6. **The settings keep them** as names, `crimson_buttons` and `azure_buttons`; a list that is missing or names something else leaves the defaults.
7. **The help lines name the buttons of the player**, the shoulders, the triggers and the sticks by two letters (`LB`, `RT`, `LS`).

## Options considered

- **Taken**: one set of buttons per player, beside its keys, in the slots the keys use.
- One set per gamepad. Rejected: a player who takes the other gamepad would lose its buttons.
- The pad and the stick changed too. Left out: they are the directions of the menu as well, and either one walks and aims.

## Consequences

- Positive: a player plays with the buttons it wants, a trigger to attack for example.
- Costs: one more page for each player.
- Modules and APIs: `showcase` only (`KeySlots.isButton`, `KeySlots.readButtons`, `SettingsReader.getButtons`, shared by its games); no engine change, no dependency. Android/DEX: nothing new.
- Tests: `ControlsTest.testButtonsChanged`, `GamepadGameTest.testButtons`, `SettingsReaderTest.testButtons`, `SettingsTest`, `SettingsSaveTest`, `StringsTest`.
- Limit: checked with the gamepads of the tests, not with a physical one.

## Validation

ACCEPTED, asked by the project owner on 2026-12-26. Checked by the tests above and by captures of the page.
