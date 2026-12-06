# ADR-0204 — Showcase games in six languages, their texts in strings files

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (request of 2026-12-06 to show every showcase game in several languages with its texts outside the code, and answers of the same day: the fonts extended with accented capitals, a language option kept in the settings with the language of the system on a first run, every text a player sees moved to strings files, one pull request per step; then Portuguese and Italian added to English, French, Spanish and German); proposal written by the agent
- Related requirements: `REQ-L10N-001` to `REQ-L10N-003` (used, unchanged); keeps `REQ-SAVE-006`, `REQ-SAVE-007` and `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes [ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md) decision 13 in part (the font having the characters 32 to 95 only)

## Context

ADR-0200 gives the engine string tables by language. The five showcase games ([ADR-0104](0104-showcase-module-and-neon-rally.md), ADR-0112, ADR-0133, ADR-0148, ADR-0183) hard-code their English texts, and their fonts have the characters 32 to 95 only: no accented letter. The owner asked for every game in English, French, Spanish, German, Portuguese and Italian, and for a rule that makes every later game and showcase change do the same.

## Decision

1. **Languages.** English (`en`), French (`fr`), Spanish (`es`), German (`de`), Portuguese (`pt`, Brazilian wording, its plural rule the one of `pt` in ADR-0200) and Italian (`it`), in that order (`Language` of the showcase package). English is the language the games are written in and the fallback of the others. The menus show each language by its own name, in capitals and with its accents (French as `FRAN\u00c7AIS`, Portuguese as `PORTUGU\u00caS`).
2. **Texts.** Every text a player sees is read from strings files (ADR-0200): menus, values of the options, help lines, the heads-up display, banners, subtitles, and the names and descriptions of the catalog of Grim Hollow. Stay in the code and in English: the names of the games (`NEON RALLY`, `PEARL PUFF`), the names of the keys of the keyboard (`KeySlots`), numbers, times and percentages, logs and exception messages, and the engine examples.
3. **Files.** Each game ships `strings/<tag>.json` in its folder; the texts shared by every game (pages, display, CRT, music and effects volumes, language and gamepad options, help lines) are in `strings/common-<tag>.json` of the folder `com/b3dgs/lionengine/showcase/common`, served by a second provider after the folder of the game (`PackagedResources` on the desktop, a second `AssetProvider` of the asset folder `common` on Android). A key is read from the game file of the language, then the common file of the language, then the English game file, then the English common file (`GameStrings`). Every file is read at the start; changing the language reads nothing. Each strings folder has its `provenance.json`: the texts are AI-generated (source `generated`), English from the code, the other languages translated from it.
4. **Keys.** Lowercase, dot-separated: `option.<name>` for the label of a menu option, `page.<name>` for a heading, `<type>.<value>` for the choice of an option, built from the simple name of its enum and its name in small letters (`difficulty.hard`, `GameStrings.getChoice`), `display.*`, `value.on` and `value.off`, `gamepad.seat`, and per game `hud.*` and `menu.*`. A text that depends on a game value takes it as an argument (`{0}`), never by concatenation, so that each language orders its words.
5. **Characters.** The fonts of the five games gain, after the characters 32 to 95 and in the same pixel style, the 24 accented capitals of these languages (A, E, I, O and U with grave, acute, circumflex and diaeresis where used, A and O with tilde, C with cedilla, N with tilde: U+00C0 to U+00DC but for those no language uses) and the inverted marks U+00A1 and U+00BF (`GameText.CHARACTERS`, drawn by `generate-assets.py`: the letter squeezed to five rows under an accent row, the cedilla under the letter, the inverted marks turned over). The fonts have no small letters: every text is in capitals. A test checks that every text of every file uses only these characters.
6. **Choice of the language.** Each game offers a `LANGUAGE` option in its options page that cycles the six languages, applied at once to the menu. The language is kept in the settings file of the game (member `language`, the name of the enum, between the members of the game and `display`, ADR-0193); a first run, or a file without the member, takes the language of the system (`Locale.getDefault()`, the device language on Android) when it is one of the six, English otherwise. The Maven tests run with `-Duser.language=en -Duser.country=US`, so that they read English on any machine.
7. **Drawing.** A label is read from the table at each frame (a map lookup, no allocation); a text built from arguments is built when its value changes (a key bound, a match started, a gamepad plugged in, the language changed), never per frame.
8. **Delivery.** One pull request per step: first the rule, the shared support, the fonts and Neon Rally, the other games' strings files empty; then Pearl Puff, Fox Hop, Star Moth and Grim Hollow, one pull request each. Until its step, a game shows its own texts in English and the shared ones (display and CRT values, gamepads) in the language of the system.
9. **Rule.** [`../../AGENTS.md`](../../AGENTS.md) section 8 and [`../templates/GAME-AGENTS-TEMPLATE.md`](../templates/GAME-AGENTS-TEMPLATE.md) require every text a player sees in a strings file in the six languages, with the completeness and characters tests, for the showcase and for any game made with the engine.

## Options considered

- **Taken:** see the decisions above (the recommended option of each question).
- Fonts: texts without accents (`FRANCAIS`), wrong spelling; or a font with small letters, a redraw of the five fonts.
- Language: the language of the system only, no option; or an option without the system default.
- Scope: the menus only, the play texts left in English.
- Delivery: one pull request for the five games, too large to review.

## Consequences

- Positive: the five games play in six languages; every later text is translated when written; the engine's `StringTable` is used by real games.
- Negative: each text is written six times; the translations are machine-made and await a review by native speakers; long texts must fit the screen in every language (the longest, often German or French, sets the width).
- Neutral: the font sheets gain two rows (rally 128 by 48, the others 128 by 60).

## Validation

`GameStringsTest` (fallback chain, change of language, choices, settings member), `ShowcaseStringsTest` (each folder complete in the six languages, same placeholders, only font characters), and per game a test that every label, value and line of its menu and of its play has its text in every language (`rally.StringsTest`); the language kept by `rally.SettingsSaveTest`; `mvn -B verify`.
