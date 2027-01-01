# ADR-0640 — Touch play that never hides the game

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: owner (request of 2027-01-01: every game of the showcase, then Lionheart Remake and Swell Window, easier to play on a touch screen, a control shifted from what is drawn rather than the player under the finger, a slide rather than a button where the game needs it, one philosophy for all, a package of the engine for it if useful) and agent (the shape)
- Related requirements: `REQ-IN-022`, `REQ-IN-005`, `REQ-IN-019`, `REQ-IN-020`, `REQ-UI-005`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0145](0145-showcase-games-on-android-touch-controls-and-android-measurements.md) (decision 1, the controls of each game), [ADR-0184](0184-grim-hollow-on-android-touch-play.md) (decisions 1 to 3, the pad, the run button and the swing toward the finger), [ADR-0290](0290-bog-and-bone-batch-7-touch-play-on-android.md) (decision 4, the building placed under the finger), [ADR-0455](0455-copper-coast-the-road-racer-showcase.md) (decision 5, the buttons that steer) and [ADR-0504](0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md) (decision 9, the cross and the buttons)

## Context

The games were made for keys and a mouse, then given virtual buttons. On a phone this costs a player three things. The finger hides what it plays: the paddle, the moth, the place of a building. A small button is looked for with the eyes while the game goes on, and a thumb that drifts off it stops playing without notice. And the thumbs, which hold the phone by its ends, must reach into the picture, although a frame of 16:9 leaves a black border on each side of a screen of 20:9, just under them.

## Decision

1. **A finger never covers what it plays.** What follows a finger follows its moves from wherever it landed, never its place; what must be shown at a place is shown above the finger.
2. **The left thumb moves, the right thumb acts.** The stick starts where the thumb lands, in its half of the screen, and follows a thumb that goes too far. The action the player repeats most is a tap anywhere in the other half; the others are slides of the same thumb.
3. **As few buttons as the game allows**: the pause, and what has no gesture. A button is held from a larger place than what is drawn, up to the border beside it.
4. **The borders beside the picture count** (`TouchAreas.setBorders`), off by default: a finger there touches, `isPointerInside` stays `false`, and the gestures that read the picture ignore it.
5. **The controls are drawn faintly at rest in the bottom corners**, so that a new player sees what to do, with the names of the slides.
6. **The engine holds what the games share.** In `input`: `TouchSlide`, a zone whose press and four slides hold actions; `TouchStick.setFollowing`, `setUpright` and `getPull`; `TouchZone`, their common part; `TouchAreas.setReach`. In the new package `input.touch`: `Thumbs`, the layout of the two thumbs; `TouchDrag`, a relative move with a gain; `TouchSwipes`, turns told while the finger slides. In `ui`: `TouchZoneView`, which draws them. They play actions and give numbers: no game rule.
7. **Each game keeps its own controls over them**: what a game needs is in the table of [`android-frontend.md`](../features/android-frontend.md#showcase-games-androidshowcase).
8. **The gesture that opens the in-game editor is two fingers held on the same half of the frame**, since a player now holds a finger on each half.

## Options considered

- **The same pad for every game.** Rejected: a drag is better for a paddle, a swipe for a maze, a tap for a strategy game.
- **The frame stretched or moved to leave room for the controls.** Rejected: the picture shrinks or is distorted, and the borders already give the room on the phones of today.
- **The controls in a module of its own.** Rejected: they read the input state only, which `input-api` holds, and a module for three classes costs every build.
- **A swipe told when the finger is lifted** (`TouchGesture`). Kept for menus; too late for a turn or a hop.

## Consequences

- Positive consequences: a thumb plays without being looked at; the picture stays free; a new game gets its touch play in a few lines (`ThumbsExample`).
- Costs / constraints: a slide waits for a few steps before it is told from a tap, when a press must not come first (`setPressDelay`). A tap in the half of a thumb is no longer free for the game.
- Impact on modules and APIs: additions to `input-api` and `ui`; no change of the existing behavior while `setBorders` is off.
- Impact on tests and documentation: the tests and the pages of the two modules, of the in-game editor and of the front-ends; the touch tests of each game.

## Validation

Scripted fingers in the tests of the engine and of each game; the games played by simulated fingers in a browser with the screen of a phone. The distances and the times are not tuned by a person on a phone yet.
