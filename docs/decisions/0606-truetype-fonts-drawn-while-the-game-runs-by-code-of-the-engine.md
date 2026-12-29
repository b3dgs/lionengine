# ADR-0606 — TrueType fonts drawn while the game runs, by code of the engine

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29 to build the fonts read at run time the gap analysis reports as missing) and agent (the shape of the loader, no library, the formats read)
- Related requirements: new: `REQ-TEXT-004`, `REQ-TEXT-005`, `REQ-TEXT-006`; kept: `REQ-TEXT-001` to `REQ-TEXT-003`
- Open questions resolved: none
- Supersedes / superseded by: none; [ADR-0195](0195-proportional-text-bmfont-files-and-text-boxes.md) stays the rule of the bitmap fonts

## Context

A game bakes each font at each size into an image with a tool outside the engine, for the characters it knows then. A player may type a name, and a translation adds letters: each time, the tool runs again. The same text must be laid out the same way on the desktop, Android, iOS and in a browser, and the engine is under the GPL with a permission for the application stores.

## Decision

1. **`TrueTypeLoader` of the package `graphics.truetype` gives a `BitmapFont`.** It draws the characters asked for (`TrueTypeSettings`), at a size, once, when the font is loaded. The text boxes, the widgets, the text field and the debug overlay take it without a change, and drawing a text still allocates nothing.
2. **The file is read and drawn by code of the engine, without a library.** The font of the system or of the platform is not used either: two platforms would give two layouts.
3. **Read: a file of one font with TrueType outlines**, its Unicode map, its heights and its kerning (`GPOS`, else `kern`). The hints of the glyphs are not run.
4. **Measures are whole pixels**, rounded when the font is loaded, as every font of the engine (`REQ-TEXT-003`).
5. **The glyphs are white**, with the covered part of each pixel as alpha, or all or nothing on request.
6. **Two public doors of `graphics`**, which the loader uses and a game may use too: `BitmapFontBuilder`, a proportional font built in code, and `SheetGroup.add(id, discriminator, pixels, grid)`, a sheet on pixels of the caller.

## Options considered

- **FreeType or stb_truetype by LWJGL.** Rejected: natives on the desktop only, nothing for Android, iOS and the web.
- **`java.awt.Font`, `android.graphics.Typeface`, the canvas of the browser.** Rejected: four implementations and four results.
- **Glyphs drawn when a text first needs them.** Rejected for now: a texture never changes once made, so each renderer would need a way to change a part of one, and a frame would pay for the glyphs it discovers. Asking for a whole alphabet costs less than a second and one image.
- **A definition file for the size and the characters.** Rejected: two values and a text, that the game often makes from its strings files.

## Consequences

- Positive consequences: one font file serves every size and every language it has; no tool to run.
- Costs / constraints: a font loaded at three sizes is three images. Text enlarged by the scale of its style shows its pixels, as any image.
- Impact on modules and APIs: `graphics` only.
- Impact on tests and documentation (including Android/DEX compatibility): plain Java of the verified list; a test on an Android device. The provenance check knows `.ttf` files.

## Validation

The outlines, the advances and the kerning of eight fonts of the world (39,000 glyphs) were compared with FreeType and HarfBuzz: advances and kerning are equal, pixels differ by the rounding only, but where two contours of a glyph cross, in fonts made from variable ones. The example is drawn by the OpenGL and the AWT renderers.
