# ADR-0184 — Grim Hollow on Android: virtual buttons, a finger that aims and the touch inventory

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: project owner (answers of 2026-12-05 to the batch questions: `OQ-206` option A, the backpack opened by its button only, an information button switching the inspect mode); agent, for the details marked "agent", reviewed in the pull request
- Related requirements: `REQ-DOC-001`, `REQ-IN-001`, `REQ-IN-002`, `REQ-INV-014`, `REQ-INV-015`
- Open questions resolved: `OQ-206`
- Supersedes / superseded by: supersedes decision 15 of [ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md) (Grim Hollow desktop only); follows [ADR-0145](0145-showcase-games-on-android-touch-controls-and-android-measurements.md), [ADR-0148](0148-star-moth-the-shooter-showcase.md) and [ADR-0179](0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md)

## Context

Grim Hollow (ADR-0183) is played with the keyboard for the moves and the mouse for the swings and the inventory screen, so it had no activity in `android/showcase`, where every other showcase game has one (ADR-0145 decision 2): `OQ-206`. Its sources were already compiled there. The inventory screen has an inspect mode for a touch screen (ADR-0179 decision 5), in which a tap shows the description of a thing instead of taking it; the screen gives the game no way to find the thing under a finger, so a touch player could not both read and move things with the inspect mode alone.

## Decision

1. **Touch play, option A of `OQ-206` (owner).** The game is played on Android with virtual buttons for the moves and the run, a finger on the world swinging toward it, and a long press using a thing; the back key (`Key.BACK`, bound to `BACK`) closes the backpack, then goes back to the menu, then quits, as `ESC`. The touches do nothing until `Showcase.enableTouch()` (ADR-0145 decision 1), so the desktop game is unchanged. The menu is played with taps, as in the other games (pointer `0` and `PointerButton.LEFT`).
2. **Buttons (agent: the sizes and the places, in the logical frame of 640 by 360).** `TouchPad` holds the buttons (`TouchButtons`, layer 9, under the display and the inventory screen): a pad of 120 by 120 pixels 12 pixels from the bottom-left corner made of four strips of 40 pixels (`<`, `>`, `^`, `V`) whose corners overlap, a finger on a corner walking along a diagonal; `RUN`, 64 by 40 at `(532, 316)`, left of the button of the bag and under the backpack, held to run; a pause button `II`, 32 by 32 at `(12, 44)`, under the gauges; and, only while the backpack is open, `INFO`, 48 by 24 at `(362, 24)`, left of the backpack, drawn brighter while the inspect mode is on. Several fingers hold several buttons. The game takes no gamepad (ADR-0183 decision 9), so the buttons are never hidden.
3. **The finger that aims (agent).** A finger that touched down on a button stays a finger of the buttons until it is lifted, wherever it slides. The first other finger on the frame (the lowest pointer index) is the pointer of the hunt and of the inventory screen, in place of the mouse: the hunt swings toward it while it is held, unless the screen took it.
4. **The backpack (owner).** It opens and closes with the button of the bag (and the close button of the backpack), by a tap, as with the mouse; no gesture opens it.
5. **The inventory screen by touch (owner: an information button; agent: the gestures and their values).** `TouchGesture` turns the finger that aims into the presses of `InventoryUi.update`. A finger that touches down where the screen takes it (over a visible panel, or anywhere while a thing is held) presses nothing at once: lifted without moving, it is a primary press where it touched down (take, put, throw outside the panels, press a button); held still 0.5 s, a secondary press there (use: drink a flask, wear a thing of the backpack, take off a thing worn); moved more than 10 pixels first, it takes what lies where it touched down, carries it and puts it down where it is lifted. While it waits, the screen sees it as the pointer, which shows the description of the thing under it. With no finger down, the screen sees no pointer, unless a thing is held: it stays drawn where the last finger was lifted. The split of a stack and the belt keys have no touch control: a long press on a flask of the belt drinks it. `INFO` switches the inspect mode of the screen (ADR-0179): a tap then shows the description of a thing in place of taking it, a long press still uses it; closing the backpack ends the mode, so that the belt, always shown, takes and puts again.
6. **Activity and files (ADR-0145 decision 2).** `GrimHollowAndroid` over `ShowcaseActivity`, asset folder `hollow` (`ShowcaseActivity.HOLLOW`), a launcher entry "Grim Hollow" in the manifest; the task `showcaseAssets` copies the files of the game with their provenance entries. The frame measurement of ADR-0145 decision 6 gains its row.
7. **Tests (agent).** `TouchGameTest` of the package `hollow` plays the game headless by touch in a full window: a tap on play, the six buttons drawn, the pad along an axis and a diagonal, the run button, a swing with a second finger while the first walks and no swing from a finger slid off the pad, the pause button, a helm worn and a bone stored by walking on them, a tap taking and putting a thing, a carry, a long press wearing a weapon, taking it off and drinking a flask, a thing thrown by a tap on the world without a swing, `INFO` and the inspect mode, the back key, a tap after a hunt. Device: `ShowcaseActivityTest.testGrimHollow` launches the activity, plays a hunt and goes back to the menu.

## Options considered

- `OQ-206` B, a tap on the ground walks there and on a monster strikes it (not taken: new rules of movement, far from the desktop play).
- `OQ-206` C, the game stays a desktop game (not taken).
- The backpack opened by a gesture too, a swipe or a two-finger tap (not taken: one more thing to learn, and a gesture misfires in a fight).
- The inspect mode always on, a long press taking a thing and a double tap using it (not taken: more gestures); no description on touch (not taken: the qualities and the values of the things would not be readable).
- A tap on the screen pressing at once, as a click (not taken: a long press could not use a thing without taking it first).

## Consequences

- Positive consequences: the five showcase games run on Android; the inventory screen of the engine is shown played by touch, its inspect mode included, without an engine change.
- Costs / constraints: a press of the screen by touch comes at the release of the finger, not at its touch down; the split of a stack has no touch control; the geometry of the buttons is duplicated between `TouchButtons` and the test of the touch-down place in `TouchPad`.
- Impact on modules and APIs: `lionengine-showcase` package `hollow` gains `TouchPad` and `TouchGesture` (package-private) and `Game.enableTouch`; `android/showcase` gains `GrimHollowAndroid`, `ShowcaseActivity.HOLLOW`, its manifest entry and its asset folder. No engine module changes.
- Impact on tests and documentation (including Android/DEX compatibility): `TouchGameTest`, `ShowcaseActivityTest.testGrimHollow`; `android-frontend.md`, `game-development-guide.md`, `README.md`, `engine-features.md`, `open-questions.md`, `features/README.md`, `roadmap.md`. The game code stays at the shared level (Java 21, API 26 with desugaring); the Android build runs lint `NewApi` on it as before.

## Validation

Owner answers of 2026-12-05 to the batch questions (decisions 1, 4 and 5); the details marked "agent" reviewed in the pull request. Tests listed in decision 7; the device test logic is the one of the other games, run by the `android` CI job on its emulator (no emulator in the cloud container).
