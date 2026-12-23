# Feature: themes of a level (sky, colors by line, tints, layers, water) and a fade between two themes

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game whose levels each have a look: a sky in a gradient, the colors of the tiles changing with the height in the level, a tint over the background, the foreground or the enemies, parallax layers in bands of lines each at its own speed, a floor in perspective and a water; the look changes from one theme to the next as the player moves through a level, and the colors may be limited to those of a machine with 4 bits per component). It builds on the background file and the water file ([`background-file.md`](background-file.md), [ADR-0355](../decisions/0355-background-file-format-loader-and-background.md), [ADR-0357](../decisions/0357-water-file-format-loader-and-water.md)) and on the raster effects ([`raster-effects.md`](raster-effects.md), [ADR-0245](../decisions/0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md)). The choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision).

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md)) for batch 1; editor phase E3 for batch 2
- Affected modules: batch 1 `scenery` (`graphics` until [ADR-0483](../decisions/0483-the-scenery-of-a-level-in-a-module-of-its-own.md)), `editor` (the format registered), `examples`; batch 2 `editor` (the generator, in `graphics` until ADR-0483), `editor-swing`
- Requirements: `REQ-RASTER-006` (the theme file and the fade), `REQ-RASTER-007` (the generator and the editor of themes) (new); kept: `REQ-RASTER-001` to `REQ-RASTER-005`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-DEF-004`, `REQ-DEF-005`, `REQ-EDIT-002`, `REQ-EDIT-003`, `REQ-SPRITE-012`, `REQ-FLOOR-001`, `REQ-PERF-001`
- Applicable ADRs: [ADR-0245](../decisions/0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) to [ADR-0249](../decisions/0249-raster-effects-batch-4-the-opt-in-of-sprites-and-tile-maps-and-the-example.md) (raster palettes, line programs, line palettes, the opt-in of tile maps), [ADR-0355](../decisions/0355-background-file-format-loader-and-background.md) (the background file), [ADR-0357](../decisions/0357-water-file-format-loader-and-water.md) (the water file), [ADR-0256](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) (the floor in perspective), [ADR-0136](../decisions/0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) (parallax layers), [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) (decision 9: a format with its schema, its files round trip through the editor), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) (schemas)
- Open questions involved: none
- Editor impact: a new engine format `lionengine.theme` with its schema, registered in the editor command line (batch 1), so that `validate` and `apply` handle it and its files round trip; the parallax groups of `lionengine.background` gain an optional list `bands` (batch 1, the same format version: an absent list reads as today); a theme tab with a preview, a fade slider and a generator (batch 2). The tab "themes" of the window of the editor (light and dark, `Themes` of `editor-swing`) is another thing: the batch names its classes so that the two are not confused.

## Objective

A theme is a file of data that gives a level its look: the colors of its sky line by line, the colors of its tiles by height, a tint per group of drawn objects, its background (parallax layers, planes in perspective) and its water. A game loads two themes and fades from one to the other, over a time or over a distance travelled by the camera, without a long frame and without allocating while it fades. A generator makes a theme from a few key colors, optionally limited to 4 bits per component, so that a designer starts from a coherent set rather than from an empty file.

Today the background and the water have files, but the sky is drawn by game code, the colors by height of the tiles are written by game code into a line program, the tints are constants of the game, and nothing fades between two looks.

## Out of scope

Reloading a theme while the game runs in the in-game editor (a live reloader may come later, as for the background, [`background-file.md`](background-file.md)); fading between more than two themes at once (a game chains the fades); a fade of the images themselves (two backgrounds of different images cross-fade by opacity, decision 2, they are not blended pixel by pixel); weather and particles; palettes of more than 255 source colors (the limit of `RasterPalette`); colors with less than 4 bits per component (only 8 and 4); light sources and normal maps (they are effects of their own).

## Expected behavior

### Units and conventions

Colors are `0xRRGGBB`, opaque. A **line** of the sky is a line of the logical frame (`0` at the top, as the line programs); a **level line** of the gradation is a row of pixels of the level from its top, Y down, as the lines of a line program anchored to the world (`LineProgram.setCameraY`). Times are seconds; distances of a fade are pixels of the world.

### The color depth

`colorDepth` is `8` (default) or `4`. At `4`, every color of the theme, read, interpolated or generated, is quantized: each component is rounded to the nearest multiple of `17` (`0x00`, `0x11`, ..., `0xFF`), so 4096 colors are possible. A color of the file that is not already quantized is accepted and quantized when read (a file need not be rewritten); the editor shows the quantized color.

### The theme file (batch 1)

A strict JSON definition file ([`REQ-DEF-001`, `REQ-DEF-002`](../requirements.md)) of `"format": "lionengine.theme"`, version `1`, one theme per file. Every member is optional with its default unless marked required.

- `colorDepth`: `8` or `4`, default `8`.
- `steps`: integer in `[2, 64]`, default `16`: the number of steps of a fade (below).
- `sky`: group, default none (nothing drawn):
  - `anchor`: `TOP` (the stops count from the top of the frame) or `HORIZON` (from the `horizon` of the background), default `TOP`;
  - `band`: integer, lines, at least `1`, default `1`: the height of the bands of one color;
  - `stops`: list of `{line, color}`, at least one, lines strictly increasing: the color of each band is interpolated linearly between the two stops around its first line, the first color above the first stop and the last color below the last. Drawn first, under every layer, as one tinted rectangle of the width of the frame per band (no texture).
- `gradation`: group, default none:
  - `palette`: resource key of a raster palette image (`RasterPalette`) whose row `0` gives the source colors of the tileset the gradation colors; required;
  - `band`: integer, pixels of the level, at least `1`, default `16`;
  - `colors`: list, one entry per source color the theme changes, `{source, stops}`: `source` one of the source colors of the palette (refused otherwise), `stops` a list of `{line, color}` in level lines, as the sky. A source color without an entry keeps its color on every line.
  The theme builds from it one raster palette (`RasterPalette.of` of a picture it fills) whose rows are the bands from level line `0` to the last stop (the color of a band is taken at its first level line), and writes the bands into a line program anchored to the world, from the camera: the same colors stay on the same rows of the level when the camera moves; the lines below the last band keep its row.
- `tints`: list of `{group, color, amount}`: `group` a name the game gives (`background`, `foreground`, `enemies`, anything), unique in the list, `1` to `32` characters; `color`; `amount` in `[0, 1]`, default `0.5`. `getTint(group)` gives the color transform of that group (`ColorTransform.withMask(color, amount)`); a group the theme does not list gets `ColorTransform.NONE`.
- `background`: resource key of a `lionengine.background` file, default none.
- `water`: resource key of a `lionengine.water` file, default none.

Every mistake is reported with the file, the line and the field (a `DefinitionException`, as the background file): stops not increasing, a source not in the palette, a group given twice, a key of a missing file (reported by its own loader, with its key).

### Bands of a parallax layer (batch 1)

A parallax group of `lionengine.background` gains an optional list `bands` of `{lines, factor}`: the image of the layer is cut into horizontal bands of `lines` rows from its top, each following `factor` of the horizontal scroll (the vertical factor stays that of the layer); the rows below the last band follow the factor of the layer. The bands are drawn as parts of the same texture (no new image). The list is checked as the other members (`lines` at least `1`, `factor` in `[0, 2]`); the format version stays `1`, a file without `bands` draws as today.

### The theme object (batch 1)

- A theme (a starting point: `Theme`, built from a `ThemeDefinition` read by `new ThemeLoader(resources).load(key)`, the image cache and the texture store) owns the background and the water it names, and the line palette of its gradation; `close()` releases them.
- `update(seconds)` advances its background and its water; `render(commands, scrollX, scrollY, width, height)` draws its sky, then its background; `apply(program, cameraY)` writes the bands of its gradation into the line program of the tiles, at the rows of its line palette; `getTint(group)`; `getLinePalette()` for the opt-in of a tile map ([ADR-0249](../decisions/0249-raster-effects-batch-4-the-opt-in-of-sprites-and-tile-maps-and-the-example.md)); `getWater()`.

### The fade between two themes (batch 1)

- A fade (a starting point: `ThemeFade`) is made of two themes of the same gradation palette (the same source colors; refused otherwise, as the line palette needs them) and gives a weight `t` in `[0, 1]`: `0` the first theme, `1` the second.
- **By time:** `start(duration)` then `update(seconds)` moves `t` from `0` to `1` in `duration` seconds. **By position:** `follow(from, to, position)` sets `t` from a position of the camera between two positions of the world (clamped; `from` greater than `to` fades the other way), so that walking back fades back.
- **Steps** (decision 3). `t` is quantized to `steps` steps (of the first theme), so the fade allocates nothing: the colors of the sky, the rows of the gradation and the tints of every step are computed once when the fade is made (colors interpolated linearly component by component, then quantized to the color depth); the gradation of the fade is one line palette whose rows are the bands of every step (`bands × (steps + 1)` rows; both themes cut into the bands of the first), and a step only changes which rows the line program writes.
- **Layers.** When both themes name the same background file, its layers are drawn once with the values of the first (the same images); otherwise the two backgrounds are drawn at opacities `1 - t` and `t` (decision 2). The water: the same, at the step `t` reaches the half, the water of the second theme replaces that of the first.
- The fade draws, applies and tints as a theme does: a game holds a fade during the change and the second theme alone after it.

### The generator (batch 2)

- The generator (a starting point: `ThemeGenerator` of `editor`) makes a theme definition from key colors: `skyTop`, `skyHorizon`, `light` (the color of the highest band of the gradation), `shade` (the color of the lowest), a `contrast` in `[0, 1]` (default `0.5`) and the `colorDepth`. The sky goes from `skyTop` to `skyHorizon`; each source color of the given palette is moved toward `light` at the top of the level and toward `shade` at the bottom, by an amount that grows with `contrast`; the tints are none. The same key colors give the same definition. Its result is a definition the editor writes as a file.
- The editor (batch 2) opens a theme file in a tab with its inspector (the generic one of the schema), a grid of its colors (the sky stops, the colors by band, quantized at 4 bits when so set), a preview of the engine drawing the theme over a level chosen by the user, a slider of a fade with a second theme, and a dialog of the generator whose result is one undoable change of the document.

## Envisaged APIs / contracts

Starting points, names proposed and settled in the ADR of each batch: in `scenery`, `ThemeDefinition`, `ThemeLoader` (`FORMAT = "lionengine.theme"`, `VERSION = 1`, `getSchema()`, `load(...)`), `ThemeSchema`, `Theme`, `ThemeFade`, `ColorDepth` (or an `int` member), the `bands` of `BackgroundParallax`; in `editor`, the format registered in `EngineExtension` and `ThemeGenerator` (batch 2); in `editor-swing`, the theme tab with its preview. No frontend type in `scenery`.

## Batches (order)

1. **Theme file and fade** (`REQ-RASTER-006`). Files to read: this page; [`background-file.md`](background-file.md) "The format"; [`raster-effects.md`](raster-effects.md) "Raster palette", "Line program", "Line palette"; `graphics` `Background`, `BackgroundLoader`, `BackgroundSchema`, `BackgroundDefinitionFile`, `BackgroundParallax`, `ParallaxLayer`, `Water`, `WaterLoader`, `RasterPalette`, `LineProgram`, `LinePalette`, `ColorTransform`; `editor` `EngineExtension`; the example `RasterEffectsExample`. Acceptance: the tests below; the example `ThemeFadeExample` (a level fading from one theme to another as the camera moves). Model: Opus, effort high.
2. **Generator and editor of themes** (`REQ-RASTER-007`). Depends on batch 1. Files to read: this page; the ADR of batch 1; `editor-swing` `PreviewTab`, `TabContents`, `ParticleTab` (a tab with a preview); `editor` `EngineExtension`. Acceptance: the tests below. Model: Sonnet, effort high.

## Lifecycle and concurrency

Themes and fades are made, advanced, drawn and closed on the runtime thread; they own the textures of their line palettes and the background and water they read; a fade owns its own line palette, not the themes it was made of. The editor runs the preview on its own view, as the other previews.

## Units and Android/DEX compatibility

Pixels, lines, seconds; integers and doubles only; the classes of `graphics` and `scenery` already on Android. No new Java API.

## Dependencies

`scenery` has the background and the water, over the raster palettes of `graphics`; `editor` depends on both, and `editor-swing` has them through it (ADR-0483).

## Tests

- Batch 1, unit: reading of the format (every member, defaults, each refusal with its line and field); quantization at 4 bits (every component a multiple of 17, a value read unquantized rounded to the nearest); the sky bands and their interpolation; the rows of the gradation by level line and their anchoring to the camera; tints by group; the bands of a parallax layer (each band at its own factor, a file without bands drawn as before); the fade by time and by position (walking back fades back), its steps, a fade of two palettes of other source colors refused, no allocation while it fades (the allocation test of the engine).
- Batch 1, frames: the frames drawn by a recording or headless backend at `t = 0`, `0.5` and `1` of a fade (sky colors, rows of the line palette, opacities of two backgrounds), compared with their expected values.
- Batch 1, round trip: a theme file read, written by the editor through its schema and read again gives the same definition (the completeness and round trip suites of the editor); a background file with `bands` the same.
- Batch 2: the generator (same key colors, same definition; at 4 bits every color quantized; the sky goes from `skyTop` to `skyHorizon`); the tab of the editor headless where the editor tests its tabs (the generator's change undone and redone, the fade slider changes the preview).

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **Background and water in a theme (decision 1).** A: the theme names a background file and a water file. B: it holds their members inline. **Recommended: A** (the existing files, their live reloaders and their editor stay as they are; a theme is the colors plus two keys).
2. **Layers of two different backgrounds during a fade (decision 2).** A: both drawn, at opacities `1 - t` and `t`. B: the second replaces the first at the half of the fade. **Recommended: A** (smooth; two backgrounds cost twice their drawing only while fading).
3. **Steps of a fade (decision 3).** A: the weight quantized to `steps` steps (default 16) whose colors, rows and tints are computed when the fade is made, so a fade allocates nothing and creates no texture. B: the colors interpolated at every frame, the sky and the gradation rebuilt when they change. **Recommended: A** (the look of a palette fade of the machines of 4 bits, and the budget of the frame kept).

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done (2026-12-17, [ADR-0439](../decisions/0439-themes-of-a-level-the-theme-file-and-the-fade.md)): the theme file `lionengine.theme` (`ThemeLoader`, `ThemeDefinition`), `Theme`, `ThemeFade`, the `bands` of a parallax layer of `lionengine.background`, the format registered in the editor, the example `ThemeFadeExample`; the ADR records the details the page left open (the number of lines of a theme, the sky layer, the clock of the water, the opacity of a sky or a tint of one theme only). Batch 2 done (2026-12-17, [ADR-0441](../decisions/0441-theme-generator-and-the-theme-tab-of-the-editor.md)): `ThemeGenerator` (key colors, contrast, 4 bits, to the bytes of a theme file), the theme tab of the editor (`LevelThemeTab`, `LevelThemePreview`: color grid, preview over a chosen level, fade slider with a second theme, a generator dialog applied as one undoable group), the example `ThemeGenerateExample`; the ADR records the details the page left open (the generator returns the file, the contrast moves the source colors at most half way toward `light` and `shade`, the bands it makes, the questions of the dialog).

2026-12-22, review ([ADR-0461](../decisions/0461-images-texts-and-scenery-drawn-through-one-shape.md)): `new ThemeLoader(resources[, reader]).load(key)` replaces the static `load`; `update(seconds)` replaces `advance`; `ThemeView` is the common type of `Theme` and `ThemeFade`, so a game keeps one field, the fade during the change and the next theme after it; a theme that cannot be built keeps nothing loaded, whatever the failure; its water draws through the shapes of its sky.

2026-12-23, follow-up of the review ([ADR-0480](../decisions/0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md)): **a change of behavior** of the theme tab of the editor: it follows the files that its theme, its level and its second theme name, such as a background or a tileset, read as edited; it followed the level and the second theme alone before (`LevelThemeTabTest.testFollow`).

2026-12-23, follow-up of the review ([ADR-0483](../decisions/0483-the-scenery-of-a-level-in-a-module-of-its-own.md)), owner answers to `OQ-287` and `OQ-314`): the theme types are in the module `scenery`; `ThemeGenerator` is in `editor`, desktop only, so a game ships the theme file it generated, on Android too; `ThemeColors` is public for it, to round as the loader does. The theme tab refuses a color with a wrong digit with its own message, and shows a wrong color of the previewed document as black. Tests: `ThemeColorsTest`, `ThemeGeneratorTest` (now of `editor`), the device test `ThemesTest.testGenerated` in place of `testGenerator`.

## Acceptance criteria

- [x] Requirements covered (`REQ-RASTER-006`, `REQ-RASTER-007`).
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing (batches 1 and 2).
- [x] Complete Javadoc (batches 1 and 2).
- [x] Headless examples `ThemeFadeExample` and `ThemeGenerateExample`, their rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Raster effects" and "Editor" areas of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling (`scripts/check-modules.py`).
- [x] Android/DEX compatibility verified: the Android verification job green (no new API used), and the device tests `ThemesTest` on the API 26 emulator (2026-12-18).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 535
phase: 6, E3
modules: batch 1 `scenery`, `editor`, `examples`; batch 2 `editor`, `editor-swing`
requirements: REQ-RASTER-006, REQ-RASTER-007
batches: 2
done: 1, 2 (2026-12-17, ADR-0439, ADR-0441)
remaining: none
-->
