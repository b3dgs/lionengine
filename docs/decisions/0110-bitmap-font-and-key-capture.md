# ADR-0110 — Bitmap font and key capture

- Status: ACCEPTED
- Date: 2026-11-30
- Decision makers: project owner (answer of 2026-11-30 to the question raised by the second showcase game: "engine first", the text drawing and the key capture added to the engine before the game, in the same pull request); agent, under the owner's delegation, for the shape of the two APIs, reversible by a superseding ADR
- Related requirements: `REQ-SPRITE-011` (new), `REQ-IN-006` (new), `REQ-SPRITE-007`, `REQ-SPRITE-010`, `REQ-IN-001`, `REQ-IN-003`, `REQ-DOC-001`, `REQ-DOC-002`
- Open questions resolved: `OQ-180` (text drawing); raised: none
- Supersedes / superseded by: none; the key capture of Neon Rally described in [ADR-0104](0104-showcase-module-and-neon-rally.md) decision 6 (bindings with one action per key code, the capture starting once every key is released) is replaced in the game by `InputState.getPressedCode()`, recorded in [ADR-0111](0111-pearl-puff-and-the-shared-showcase-package.md)

## Context

Neon Rally (ADR-0104) carried its own bitmap font, a class drawing one render command per character, and its own key capture for the menu: it swapped in bindings with one action per key code and waited for every key to be released. `OQ-180` asked for a bitmap font in `graphics`. The second showcase game, Pearl Puff (ADR-0111), needs both again. Asked whether to copy them, to share them between the games, or to add them to the engine first, the owner chose the engine first.

## Decision

1. **Bitmap font (`graphics`).** `BitmapFont(SpriteSheet sheet, String characters, int advance)`: one glyph per cell of the sheet, the characters given in cell order (cell `0` shows the first one), at most one per cell, each once, the advance in pixels at scale `1`, positive. The font is monospaced; a line is as high as a cell (`getLineHeight()`). `getGlyph(char)` returns the cell drawn for a character: its own, else the one of its upper-case form, else the one of `?`, else `BitmapFont.NO_GLYPH` (`-1`); a space is never drawn and only advances. `getWidth(text, scale)` is the number of characters times the advance, times the scale. `draw(commands, text, x, y, align, scale, tint)` adds one render command per drawn character: the texture of the sheet image, the source rectangle of its cell, the position of its top-left corner, the scale (a whole factor, positive), the tint, and the layer of the font (`setLayer`, `0` by default). The position is the top edge of the text and, by `TextAlign`, its left edge, its center (`x - floor(width / 2)`) or its right edge. The text is a `CharSequence` read and never copied, so a game draws numbers from a reused `StringBuilder` without allocation. One line only. Refusals are `IllegalArgumentException` (a `null` argument, no character, more characters than cells, a character listed twice, an advance or a scale below `1`, a position that is not finite), nothing added; a released sheet image is an `IllegalStateException`. The font holds no image and releases nothing. The characters come from code; a font section in the sheet definition file can come later if a game needs it.
2. **Key capture (`input-api`).** `InputState.getPressedCode()` returns the code of the first button pressed in the current step, in delivery order, whether or not an action is bound to it: a key, a pointer button or a gamepad button, never an axis; `InputState.NO_CODE` (`-1`) when none. Like an edge it belongs to the first step after the press arrived, so the step that starts a capture has already seen the press that started it; a press of a held code (key repeat) is ignored. A step advanced from a recorded frame (`advance(ActionFrame)`) takes it from the devices, as the pointer positions. Nothing allocated.
3. **Examples and verification.** `BitmapFontExample` (a display drawn with a font, a reused buffer for the score) and `KeyCaptureExample` (a menu binding the next key pressed to an action), with their tests and API-index rows; unit tests `BitmapFontTest` and `InputStatePressedCodeTest`; device tests `GraphicsTest.testBitmapFont` and `InputTest.testPressedCode` on API 21.
4. **Neon Rally** uses both: its text drawer (the shared `GameText` of [ADR-0111](0111-pearl-puff-and-the-shared-showcase-package.md)) keeps only the number and time formatting over a `BitmapFont`, and its key capture reads `getPressedCode()` instead of swapping in capture bindings (the capture no longer waits for the release of every key).

## Options considered

- Text as a sprite-like object holding its own text, scale, tint and alignment (`BitmapText`): rejected, more types and setter calls for the same commands; one font draws any number of texts.
- The layer as a parameter of `draw`: rejected, it makes eight parameters (Sonar S107) for a value that is the same for all the text of a game.
- Proportional advances per glyph: not needed by the games; a later extension of the same class.
- A list of every code pressed in the step, or a device listener: rejected, a capture needs the first press only, and the per-step edges of ADR-0035 already give the model.

## Consequences

- Positive consequences: no game carries a font renderer or a capture mechanism any more; text drawing allocates nothing; `OQ-180` is resolved.
- Costs / constraints: two public types in `graphics` and two members in `InputState` to maintain; a font is monospaced and one line.
- Impact on modules and APIs: `graphics` gains `BitmapFont` and `TextAlign`; `input-api` gains `InputState.getPressedCode()` and `InputState.NO_CODE`; no new dependency; both shared modules keep to the Java APIs already used on Android (ADR-0044).
- Impact on tests and documentation (including Android/DEX compatibility): the tests and examples of decision 3; `requirements.md`, `traceability.md`, [`../features/sprite.md`](../features/sprite.md) batch 5, [`../features/input.md`](../features/input.md) batch 6, `features/README.md`, `api-index.md`, `engine-features.md`, `architecture/interfaces.md`, `open-questions.md`.

## Validation

Owner answer of 2026-11-30; the shape under the owner's delegation. Unit, example and headless game tests above; the device tests run in the CI `android` job.
