# ADR-0186 — Grim Hollow: the split of a stack by touch

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: project owner (answer of 2026-12-05: option A, a `SPLIT` toggle button beside `INFO`); agent, for the details marked "agent", reviewed in the pull request
- Related requirements: `REQ-DOC-001`, `REQ-INV-014`
- Open questions resolved: none
- Supersedes / superseded by: completes decision 5 of [ADR-0184](0184-grim-hollow-on-android-touch-play.md), which gave touch no split of a stack (its body is not modified); follows [ADR-0179](0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md)

## Context

On the desktop, `CTRL` held splits a stack: `InventoryUi.update` takes a `splitHeld` flag, and a primary press on a stack of more than one then picks half of it, rounded up. ADR-0184 decision 5 gave touch no such control, so a touch player could not carry part of a stack of bones.

## Decision

1. **A `SPLIT` toggle button (owner, option A).** While the backpack is open, `TouchPad` shows a button `SPLIT`, 48 by 24 pixels at `(362, 52)` (agent: under `INFO`, 4 pixels apart, left of the backpack), in the same group as `INFO`: shown only while the backpack is open, part of the buttons a finger can touch down on, so that it never swings. A tap switches the split on or off; it is drawn brighter while on, as `INFO` is for the inspect mode.
2. **Effect (agent).** While on, `BagScreen` passes `splitHeld` as `true` to `InventoryUi.update` for the touch gestures: a tap (or the start of a carry) on a stack of more than one picks half of it, rounded up, the rest staying in its cell. Putting a held thing down is not changed by the flag. The mode stays on until the button is tapped again, as the inspect mode does; closing the backpack and a new hunt end it. It is independent of the inspect mode (in which a tap describes instead of taking).
3. **Unchanged.** The belt keys have no touch control (a long press on a flask of the belt drinks it); the desktop game still splits with `CTRL`.
4. **Tests (agent).** `TouchGameTest.testSplit`: the button does nothing while the backpack is closed; a tap on a stack of six bones takes all of it; with the split on, a tap takes three, three staying; the button switches it off; closing the backpack ends it. The counts of drawn buttons of `TouchGameTest` gain the new button.

## Options considered

- B, a carry started by two fingers splits (not taken: a second finger is the finger that aims for the hunt, and the gesture is hidden).
- C, no split on touch (not taken).
- A split that ends after one take (not taken: a mode that stays is the way of `INFO`, and a second tap switches it off).

## Consequences

- Positive consequences: the whole inventory screen can be played by touch, the split included, without an engine change.
- Costs / constraints: one more button of the touch play, its geometry duplicated between `TouchButtons` and the touch-down test of `TouchPad`, as for `INFO`.
- Impact on modules and APIs: `lionengine-showcase` package `hollow` only (`TouchPad`, `BagScreen`, `PlayScene`; package-private); no engine module changes.
- Impact on tests and documentation (including Android/DEX compatibility): `TouchGameTest`; `android-frontend.md`, `features/README.md`, `decisions/README.md`. The game code stays at the shared level.

## Validation

Owner answer of 2026-12-05 to the batch question (decision 1); the details marked "agent" reviewed in the pull request. Test listed in decision 4.
