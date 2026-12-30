# ADR-0627 — Star Moth mirrored in Arabic and Hebrew

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: project owner (asked on 2026-12-30 for the mirrored interface in Star Moth), agent for the details below
- Related requirements: `REQ-UI-011`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0621](0621-every-system-of-the-engine-in-a-showcase-game.md) decision 3 (the values stay on the right in every language); uses [ADR-0626](0626-an-interface-mirrored-for-a-language-read-from-right-to-left.md)

## Context

Star Moth has texts in Arabic and Hebrew, but its menus keep the places of a language read from left to right, and only an example uses the mirror of `ui`.

## Decision

1. `Language.isRightToLeft()` of the showcase is true for Arabic and Hebrew. `ShowcaseMenu`, the menu the games share, mirrors its screen and the frame behind it in these languages, and follows a change of language at once: a game that adds one of them has nothing to call.
2. `LEFT` goes to the next value in a mirrored menu, as the mirror gives it, **except on the option of the language**. There the directions keep their sense: the first language read from right to left would otherwise send a player who presses `RIGHT` back to the language before it, for ever. A click or `confirm` goes to the next value everywhere.
3. What a menu draws beside its options asks `mirrorX` of `ShowcaseMenu`. The moth of the menu goes to the other side and is turned over, so that it still looks at the options.
4. In a flight, the shields, the power and the weapon change sides with the score. The bar of the progress and the flight itself keep their direction: the moth flies to the right, and the bar tells how far.
5. The title, the headings, the best score and the help line are centered and stay so.

## Options considered

- **The menu rebuilt with other columns.** A second set of places to keep in step, and the directions to exchange by hand.
- **The whole game turned over.** The waves, the pictures and the aim of the player would have two versions for no gain in reading.
- **The option of the language mirrored as the others.** It holds the player between Italian and Arabic.

## Consequences

- Positive: a complete game shows the mirror, on every front-end.
- Costs / constraints: no reader of Arabic or Hebrew judged the result.
- Impact on modules and APIs: `showcase` only; no engine API.
- Impact on tests and documentation: the tests below; [`features/ui-widgets.md`](../features/ui-widgets.md), [`engine-features.md`](../engine-features.md). Android/DEX: nothing new.

## Validation

`GameTest.testMirroredMenu`, `testMirroredInput`, `testLanguages` and `testMirroredDisplay` of `nebula.app`. Captures of the menus and of a flight in Arabic, Hebrew, Hindi and English on software OpenGL.
