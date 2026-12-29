# ADR-0608 — Pictures in a text, by the characters they stand for

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (emoji as pictures the game supplies, used for the icons of buttons too) and agent (the shape of the API)
- Related requirements: new: `REQ-TEXT-008`; kept: `REQ-TEXT-001`, `REQ-TEXT-003`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0195](0195-proportional-text-bmfont-files-and-text-boxes.md)

## Context

A help line says "press" and shows a button; a player types a heart. A font of one color has neither, and a color emoji font weighs megabytes, in formats that differ from one system to another.

## Decision

1. **The pictures are cells of a sprite sheet of the game**, given with the characters each one stands for (`TextPictures`).
2. **`BitmapFont.withPictures(pictures)` gives another font** that draws both; the first one does not change, as every font (ADR-0461).
3. **An icon of the game is a character of the private use area**, which its strings files hold as any other: no markup, no parser, and the line breaks, the caret and the selection work by themselves.
4. **The longest characters win, U+FE0F is ignored, an unknown skin tone is left out**: a game draws the emoji it wants and no more.
5. **A picture keeps its colors**: a tint gives its opacity only.

## Options considered

- **The color glyphs of a font** (`COLR`, `CBDT`, `sbix`, `SVG`). Rejected: four formats, large files, licenses to follow, for a few pictures a game would draw in its own style.
- **A markup in the text** (`{button.a}`). Rejected: a parser and an escape rule in every text, a caret inside a tag.

## Consequences

- Positive consequences: one mechanism for the emoji and the icons.
- Costs / constraints: an emoji without a picture is a missing character. The height of the line does not grow with a picture taller than it.
- Impact on modules and APIs: `graphics` only.
- Impact on tests and documentation (including Android/DEX compatibility): plain Java of the verified list.

## Validation

`GlyphLineTest`, and `ScriptTextExample` looked at on the desktop.
