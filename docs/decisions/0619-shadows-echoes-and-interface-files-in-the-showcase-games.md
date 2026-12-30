# ADR-0619 — Cast shadows, echoes, a TrueType font, a text field and a page file in the showcase games

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: use the new systems in the showcase); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-SPRITE-023`, `REQ-AUDIO-018`, `REQ-TEXT-005`, `REQ-UI-009`, `REQ-UI-010`, `REQ-EDIT-017`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It replaces the line typed by hand of the chat of Bog and Bone (ADR-0288) and the options of its pause page written in code (ADR-0283, ADR-0286).

## Context

The lights cast shadows (ADR-0603), a place has a reverberation (ADR-0597), a font is read from a TrueType file while the game runs (ADR-0606), a line is typed in a text field (ADR-0593) and a page of a menu is a file which the editor opens (ADR-0594). Only the examples used them.

## Decision

1. **Grim Hollow is hunted at night.** One lighting stage covers the world, under the weather and the display: a dim blue moon, a lantern on the soldier, and a light at each fire, whose strength wavers and whose shadows are soft. The walls, the cliffs, the trees, the barrels, the monsters and the soldier have a shape that stops the light. A lightning shows the whole hollow.
2. **The hour is an option**, `TIME OF DAY` in the options, saved, night by default. The day has no lighting stage: it is the game without its lights.
3. **A shape covers the whole picture of a thing**, not its foot alone, since the hollow is seen from the south with its walls drawn upright. A solid is lit itself, so that no picture is cut by its own shadow. What is low (a rock, a grave, a fence) casts none.
4. **The effects echo under a roof**: `Reverb.HALL` in the chapel, `Reverb.ROOM` in a house, none in the open air, reached in at most 0.8 s. A shelter is a floor of boards or of old paving with walls on at least three of its four sides, at most 6 cells away: no map states it. The music never echoes.
5. **The large messages of Grim Hollow are written in Cinzel Bold**, read from a file cut to the characters of the game (OFL-1.1). The other texts keep the bitmap font, made for their small size.
6. **The line of the chat of Bog and Bone is a `TextField`** on a screen of its own, in the lobby and in a match, with the clipboard and the keyboard of the platform. The name and the address keep their typed line, inside a row of the menu.
7. **The pause page of Bog and Bone is a page file.** The file holds the options, their places and the keys of their texts; the code finds an option by its id. Its editor launcher gives the theme and the English texts.

## Options considered

### `TileShadows` for the walls of Grim Hollow

It reads every solid tile, and water, fences and graves are solid there.

### The night without an option

Players who find the night too dark, and captures compared with the day, would have no way back.

### Every menu of the showcase in page files

`ShowcaseMenu` adds the options a platform offers and shows the values of the game: a file would state only a part of them.

## Consequences

- Positive consequences: each of the five systems runs in a complete game, on the desktop, on Android and in a web page.
- Costs / constraints: a frame of the night has one lighting stage and a shape for each solid near it. A renderer without lights shows the day.
- Impact on modules and APIs: `showcase` and `showcase-editor`; no engine API, no dependency. One third-party file, the font, with its provenance.
- Impact on tests and documentation (including Android/DEX compatibility): the tests below; nothing the engine does not already ask of Android.

## Validation

`NightTest`, `LevelTest.testShelter`, `StringsTest.testHunt` and `SettingsSaveTest` of `hollow`; `LobbyTest.testChatLine` and `GameTest` of `bog.app`; `ShowcasePagesTest` and `ShowcaseRoundTripTest` of `showcase-editor`. Captures of both games on software OpenGL.
