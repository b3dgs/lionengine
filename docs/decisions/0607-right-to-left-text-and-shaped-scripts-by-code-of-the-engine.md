# ADR-0607 — Right-to-left text and shaped scripts, by code of the engine

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (Arabic, Hebrew and Hindi, in the boxes and the typed text, by code of the engine) and agent (the shape of the API, the rules read from the fonts)
- Related requirements: new: `REQ-TEXT-007`, `REQ-TEXT-009`; kept: `REQ-TEXT-001` to `REQ-TEXT-006`, `REQ-UI-009`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0606](0606-truetype-fonts-drawn-while-the-game-runs-by-code-of-the-engine.md) and [ADR-0195](0195-proportional-text-bmfont-files-and-text-boxes.md)

## Context

The engine draws one glyph per character, from left to right. Arabic letters change their form with their neighbours, Hindi signs move around their letter, Hebrew and Arabic are read from right to left, and a sentence often holds a number or a name of another language. A game must give the same lines on the desktop, Android, iOS and in a browser.

## Decision

1. **The order of a text is in `core`, package `text`** (`BidiLevels`, `TextDirection`, `TextClusters`): the Unicode Bidirectional Algorithm on the tables of Unicode 15, without a drawing type.
2. **The letters are shaped by the rules of the TrueType font** (`GSUB`, `GPOS`, `GDEF`), read by code of `graphics.truetype`, for Arabic, Hebrew and Devanagari. No library.
3. **`BitmapFont` stays the font of everything that draws a text.** It knows a `TextShaper`, an interface of `graphics` that the TrueType loader fills; a plain text takes the same path as before, with the same commands.
4. **The glyphs a font may need are drawn at the load**: from the characters asked for, the loader follows the rules of the font to every form they may take.
5. **`GlyphLine` holds one line laid out**: its glyphs, the caret of each character, the parts of a selection. The box, the text field and a game use the same one.
6. **The advance of a shaped letter is a whole pixel, and its picture is stretched to it**, by less than half a pixel at each side: joined letters touch at every size.
7. **The alignment is not turned with the direction**: the game chooses it, as the place of its widgets.

## Options considered

- **HarfBuzz by its LWJGL binding.** Rejected: natives on the desktop only. No port in plain Java was found.
- **The text layout of each platform** (`java.awt.font.TextLayout`, Android, the canvas of the browser). Rejected: four results, and none on iOS by RoboVM without more code.
- **The joined forms that Unicode keeps for old systems** (U+FB50 to U+FEFF). Rejected: no form for the marks, incomplete in the fonts of today, nothing for Hindi.
- **Positions finer than a pixel.** Rejected: every measure of the engine is a whole pixel (`REQ-TEXT-003`).

## Consequences

- Positive consequences: a game translated in Arabic, Hebrew or Hindi loads a font file and keeps its code.
- Costs / constraints: an Arabic font has more glyphs than letters, so a larger image and up to about 0.1 second at the load. One file per font. A text of an image font that holds Hebrew or Arabic letters is drawn in the order it is read, no longer from left to right.
- Impact on modules and APIs: `core` (package `text`), `graphics`, `ui` (the text field).
- Impact on tests and documentation (including Android/DEX compatibility): plain Java of the verified list; a device test and a check in the browser.

## Validation

The glyphs and the places were compared with HarfBuzz 15 on 56,000 texts per run, real words and random ones, with seven fonts (Noto Sans, Naskh and Nastaliq, Amiri, Noto Sans Hebrew, Noto Sans and Serif Devanagari): all equal, but for a sign without letter, where HarfBuzz adds a dotted circle. A part of these texts is kept as a test.
