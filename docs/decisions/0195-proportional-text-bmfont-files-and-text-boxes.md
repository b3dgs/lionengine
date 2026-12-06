# ADR-0195 — Proportional text: glyph metrics in `BitmapFont`, BMFont text files and text boxes in `graphics`

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answer of 2026-12-06 to `OQ-209`: option A of each of the nine points); proposal written by the agent at the owner's request, rank 4 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-TEXT-001` to `REQ-TEXT-003` (VALIDATED on 2026-12-06); keeps `REQ-SPRITE-011` (true of a font built from a grid), `REQ-SPRITE-010`, `REQ-DEF-001`, `REQ-DET-003` and `REQ-PERF-001`
- Open questions resolved: `OQ-209` (points 1 to 9)
- Supersedes / superseded by: supersedes in part decision 1 of [ADR-0111](0111-bitmap-font-and-key-capture.md): "the font is monospaced" now holds for a font built from a grid only; the width of a text is the sum of the advances and the kerning amounts (the same value for a grid font); `getAdvance()` becomes `getAdvance(char)`; the characters of a font come from code or from a BMFont file (ADR-0111 left a file form for later). The rest of ADR-0111 decision 1 is kept (fallbacks, the space never drawn, one command per drawn glyph, the layer of the font, a whole-factor scale, the font holding no image, the refusals)

## Context

`BitmapFont` (ADR-0111) draws one monospaced line from the cells of a sprite sheet. A game needs more: fonts whose glyphs have their own widths, as drawn by the usual bitmap font tools, and text wrapped, aligned and paged in a box (dialogue, descriptions, menus); the inventory tooltip and the showcase menus lay out their lines by hand, and the debug overlay (rank 11) and the widgets (rank 6) of the gap analysis wait for text. The proposal is [`../features/text.md`](../features/text.md), which holds every rule and value; the options are those of `OQ-209`.

## Decision

1. **Placement.** Everything in `graphics`, beside `BitmapFont`: no new module, no new dependency.
2. **Font type.** `BitmapFont` gains per-glyph metrics (source rectangle, offset, advance) and kerning over the image of one sheet. The grid constructor stays as the monospaced case and adds exactly the commands it added before. `getSheet()` stays: the sheet of the grid, or a sheet of one cell over the page image of a font read from a file. `getAdvance()` becomes `getAdvance(char)`; `getGlyph(char)` returns a glyph index (the cell index for a grid font). No backward compatibility is kept.
3. **File.** The BMFont text format (`.fnt`, written by BMFont, Hiero and Littera), read by `FontLoader.load(group, key)`: one page, kerning pairs read; the XML and binary forms and several pages are refused with a `DefinitionException`. Unknown tags and keys are ignored; the file is read whole with a limit of 1 MiB; the page image is added to the group as a sheet of one cell under the key of the font file.
4. **Characters.** `char` values (the Basic Multilingual Plane), with the fallbacks of ADR-0111 kept; a supplementary character counts as one character drawn as a missing one; file ids outside `0` to `65535` (BMFont's `-1` glyph included) are skipped.
5. **Layout.** A reusable `TextBox` (a font, a box width and height, a horizontal alignment, a vertical alignment `VerticalAlign` `TOP`/`MIDDLE`/`BOTTOM`, a line spacing, a scale and a tint) that measures (line count, text width and height) and draws, with a line capacity fixed at construction; nothing is allocated per call. Each call lays the text out again.
6. **Wrapping.** Breaks after spaces only; `\n` forces a break; a word wider than the box is broken after its last character that fits, a line always holding at least one character; trailing spaces are not measured; lines past the box height or the capacity are not drawn, at least one line is, and `getEnd()` returns the index where the next line would start, so a dialogue box pages through a long text.
7. **Scale.** A whole factor only; every offset is a whole number of pixels computed in `int`, so the layout is the same on every platform.
8. **Callers.** `Tooltip` (`inventory-ui`) and the showcase games keep their code (their monospaced fonts keep working); an optional last batch moves them to a proportional font.
9. **Example font.** A proportional pixel font drawn by a deterministic script (Pillow, no AI model, no third-party material, as ADR-0179 decision 7), its `.fnt` written by the same script, with its `provenance.json`.

## Options considered

- **A (taken) for each point**, see `OQ-209`.
- Point 1, B: a module `text`. One more module for three types that read `SpriteSheet`, `ImageCache` and `CommandBuffer`, all in `graphics`.
- Point 2, B: a second font type and an interface shared by both. Two types to maintain for one drawing rule, and every caller (`Tooltip`, `GameText`) would move to the interface; ADR-0111 already named the per-glyph advance "a later extension of the same class".
- Point 3, B: an engine JSON format `lionengine.font` with a conversion script, consistent with the other definition files but one more step between the tools and the game. C, both: two readers for one need.
- Point 4, B: code points. Every lookup and every loop handles surrogates for characters a pixel font does not draw.
- Point 5, B: a stateless wrapped draw on the font, recomputing the breaks each frame: no measure for a box sized from its text, and more than seven parameters (Sonar S107).
- Point 6, B: the same with an ellipsis on the last line. Paging needs the index of the rest, not an ellipsis; a game can draw one after the last line.
- Point 7, B: any positive scale. Blurred or uneven pixel fonts, and fractional positions that differ between platforms.
- Point 8, B: the callers moved within the feature. Larger batches for no new capability.
- Point 9, B: an existing CC0 font. A third-party asset to record and check, for a font that a script draws in a few lines.

## Consequences

- Positive consequences: text of any width, wrapped, aligned and paged in a box, from the files of the usual tools, without allocation per frame; the debug overlay and the widgets of the gap analysis can build on it.
- Costs / constraints: a public method of `BitmapFont` changes (`getAdvance()`); only one page per font (a font with many glyphs must fit one image); no runtime TrueType, no right-to-left text, no inline markup.
- Impact on modules and APIs: `graphics` gains `FontLoader`, `TextBox` and `VerticalAlign` and changes `BitmapFont`; no other module changes until the optional batch 4.
- Impact on tests and documentation (including Android/DEX compatibility): the tests of each batch of the page (`BitmapFontTest` extended, `FontLoaderTest`, `TextBoxTest`, allocation tests, two examples and their tests, device tests in `GraphicsTest`); `requirements.md`, `traceability.md`, `api-index.md`, `engine-features.md`; `.fnt` counted as an asset by `check-provenance.py`. Only `java.lang`, `java.nio.charset` and `java.util.Arrays`, available at API 26.

## Validation

Owner answer of 2026-12-06 to `OQ-209` (option A of each point). Checked by the tests of each batch of [`../features/text.md`](../features/text.md) and by the device tests on the Android emulator.
