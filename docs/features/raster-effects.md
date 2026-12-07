# Feature: raster effects (a palette per line, line programs and a line scroll)

**Status: VALIDATED** (written on 2026-12-07 at the owner's request: three effects the Amiga games drew with their Copper, a color gradient by bands of lines, a palette split at a moving line and a horizontal shift per line, with the same pixels on every renderer; decided the same day by the owner's answer to `OQ-235`, "Apply all recommended, keeping in mind performance first, and usability on game development side", option A of each of its 14 points, recorded in [ADR-0245](../decisions/0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) with `REQ-RASTER-001` to `REQ-RASTER-005`). The point numbers below are those of `OQ-235` and the decision numbers those of ADR-0245.

- Owner: project owner
- Roadmap phase: before Phase 6, driven by the first game's needs ([`../roadmap.md`](../roadmap.md))
- Affected modules: `graphics`, `render-api`, `render-awt`, `render-opengl` (desktop and Android), `test-support` (the recording backend), `tilemap`, `examples`; the tests of `render-awt`, `render-opengl`, `platform-lwjgl`, `examples` and `android/verification`
- Requirements: `REQ-RASTER-001` to `REQ-RASTER-005`; keeps `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-SPRITE-017`, `REQ-FILTER-009`, `REQ-MAP-005`, `REQ-ATLAS-002` and `REQ-PERF-001`
- Applicable ADRs: [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md) (render commands, the image cache), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md) (pixel layout, the shader dialect), [`ADR-0047`](../decisions/0047-render-api-texture-pixel-data-and-shader-resource-keys.md) (textures shared read-only), [`ADR-0056`](../decisions/0056-sprite-color-transforms-mask-grading-capability-and-bake.md) and [`ADR-0057`](../decisions/0057-template-color-mapping-exact-argb-keys-first-in-the-transform.md) (bakes and their cache keys), [`ADR-0256`](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) (the line table of the line scroll, shared with the perspective floor, and the order of the batches), [`ADR-0079`](../decisions/0079-ecs-benchmark-harness-stand-in-scene-and-trend-job.md) (benchmarks and their trend job), [`ADR-0131`](../decisions/0131-shader-filter-parameters-vertex-stage-frame-count-and-tunable-crt.md) (shader precision), [`ADR-0158`](../decisions/0158-cached-tile-map-chunks-baked-into-textures.md) (tile map chunks), [`ADR-0162`](../decisions/0162-android-minimum-api-26.md) (Android minimum), [`ADR-0196`](../decisions/0196-blend-modes-of-render-command-entries.md) (blend formulas, the parity tolerance), [`ADR-0209`](../decisions/0209-lights-normal-maps-and-effects-after-a-layer.md) (stages after a layer), [`ADR-0223`](../decisions/0223-normal-maps-batch-3-signatures-light-height-and-backend-details.md) and [`ADR-0226`](../decisions/0226-normal-maps-batch-4-helpers-and-the-lights-example.md) (a second texture per entry, its helpers), [`ADR-0228`](../decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md) (packed images); [ADR-0245](../decisions/0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) (this feature)
- Open questions involved: none open; `OQ-235` (points 1 to 14) resolved on 2026-12-07, option A of each point
- Reserved identifiers of the whole feature (dispatch check of 2026-12-07; the decision 0239 and the question 228 were then the highest numbers taken by an open pull request): the decision numbers 0245 to 0249 (ADR-0245 is the decision of this page) and the question numbers 235 to 237 (`OQ-235` is this proposal)

## Objective

Give a game three building blocks driven by data, so that the look of a frame changes line by line without one more image in memory:

1. **A palette per line.** The art of an object uses a few colors. For each line of the logical frame, those colors are replaced by another set: the same tiles take a vertical gradient (one set of colors every 16 lines, for example), and below a line that moves every frame (a water surface) every object takes its underwater colors. Each object has its own palette: the gradient of the tiles does not touch the hero, and the hero changes color only under the water line.
2. **A line program.** A few segments say which set of colors each line uses: bands for a gradient, a split at a line, nothing for the lines left as drawn. The game rewrites them every frame from its camera and its water level.
3. **A line scroll.** After a chosen layer, each line of the frame composed so far is shifted by a few pixels (and may show another line, for a reflection): everything drawn below that layer moves, the heads-up display drawn after it does not.

The engine knows nothing of water or gradients: a game configures the three blocks. Today a game can only bake one recolored copy of an image per set of colors (`ImageCache.bake`, ADR-0056): a gradient of 34 sets costs 34 copies of the tileset and cannot follow a line that moves by one pixel, and no stage shifts the lines of the frame.

## Out of scope

Pre-baked recolored copies of an image per set of colors, and recoloring the frame composed so far by its colors (options C and B of point 1); palette animation over time (color cycling: a game writes another row in its program, or keeps several palettes); matching colors with a tolerance or by a mask image (exact colors only, as the templates of ADR-0057); more than 255 source colors per palette; a palette per column or per pixel; sub-pixel shifts and filtering of the line scroll; a line scroll of one layer alone (it shifts the frame composed so far, as the effects of ADR-0209); shifting the normal image of ADR-0209 with the colors (a lighting stage after a line scroll reads the normals where the entries drew them); palettes or line scrolls in world units (the game converts with its camera, as for every render command); pixels drawn by the recording backend of `test-support` (it records, it draws nothing).

## Expected behavior

### Units and conventions

- A **line** is a row of pixels of the logical frame, `0` at the top, counted downward (Y down, as the positions of the render commands), whatever the viewport: line `y` is the same row for every entry and every stage of a frame.
- Colors are `0xRRGGBB`; a palette never changes the alpha of a texel.
- Offsets of the line scroll are whole pixels, positive to the right.
- A **row** of a palette is one set of colors: row `0` holds the source colors, the colors of the art; rows `1` to `N` hold their replacements.

### Raster palette (`graphics`, batch 1)

- `RasterPalette` is an immutable value: `K` source colors (`1` to `255`), all different and opaque, and `N` replacement rows (`N ≥ 1`) of `K` colors each. `getColorCount()`, `getRowCount()`, `getSource(color)`, `getColor(row, color)` with `row` in `[0, N]` (row `0` gives the source colors).
- **File format.** A small image, as the palette files of the earlier engine line: its width is `K`, its row `0` the source colors as they appear in the art, its rows `1` to `N` the replacement colors, so its height is `N + 1`. `RasterPalette.of(pixels)` builds a palette from a `PixelBuffer`; `RasterPaletteLoader.load(resources, key)` reads a PNG file with the built-in decoder.
- **Errors.** A width above `255`, a height below `2`, a pixel that is not opaque, or a source color given twice is refused: by `of` with an `IllegalArgumentException` naming the row and the column, by the loader with a `DefinitionException` giving the key of the file, the row as its line and the column (both from `1`); a missing or unreadable file is a `ResourceException`, an invalid image an `ImageDecodingException`, as for every image.
- **Slots.** `RasterPalette.index(pixels)` gives one byte per pixel of an image, its **slot**: `0` for a pixel that is fully transparent or whose color is not a source color, `s + 1` for a pixel whose red, green and blue are those of the source color `s`, whatever its alpha (point 7). The result depends on the source colors only: two palettes with the same source colors in the same order give the same slots, and `getSourceKey()` gives the text that names them in a cache key.

### Line program (`graphics`, batch 1)

- `LineProgram(lines)` holds one row number per line of the logical frame, `0` (none: the source colors) at creation and after `clear()`. It is written by segments, each overriding what the earlier ones wrote on its lines:
  - `bands(startLine, bandHeight, firstRow, rowCount)`: `rowCount` bands of `bandHeight` lines from `startLine`, band `i` taking the row `firstRow + i` (a gradient);
  - `split(line, row)`: `row` from `line` down to the last line (a water line);
  - `none(fromLine, toLine)`: no row on the lines `fromLine` (included) to `toLine` (excluded);
  - `fill(fromLine, toLine, row)` and `set(line, row)`: raw rows, for any other pattern (point 3).
- A segment may start or end outside the frame: only its lines inside `[0, lines)` are written, so a gradient anchored to the world scrolls through the frame.
- **Anchoring** (point 4). The lines of a segment are frame lines. `setCameraY(cameraY)` makes the segments written after it world lines (pixels, Y down): each is placed at its line minus `cameraY`, the world line shown by line `0` of the frame; `clear()` sets it back to `0`. A game anchors its gradient to the world and its heads-up display rows to the screen in one program.
- Refusals: `lines`, `bandHeight` or `rowCount` not positive, a negative row, bands whose last row would pass the largest `int`: `IllegalArgumentException`, nothing written. The program allocates nothing after its creation, and the same calls give the same rows on every platform (`int` and `long` arithmetic only).

### Line palette (`graphics`, batches 1 and 4)

- `LinePalette` is a program resolved into colors: `K` colors for each of its lines, line by line, in one `int` array of `K × lines` values (16 colors × 240 lines: 15 KB). A line with no row holds the source colors themselves, so a renderer needs no test for it.
- `resolve(program)` writes the colors of the lines whose row changed since the last call, and tells whether a line changed; a program of another line count, or a row above `N`, is refused with `IllegalArgumentException` before anything is written. It allocates nothing.
- Batch 1 delivers the table alone, `LinePalette(palette, lines)`. Batch 4 binds it to the texture store: its constructor then takes the store, creates the line palette of the backend over the same array, `resolve` tells the store when a line changed, and `close()` releases it.

### Raster palette of an entry (`render-api`, batch 2, `REQ-RASTER-001`)

- **Resources.** The texture store of a backend holds two more kinds of resources, in the handle space of its textures (`prepare` and `release` apply to them):
  - an **index map**, `createIndexMap(x, y, width, height, colors, slots)`: the slots of the rectangle `(x, y, width, height)` of a texture, one byte per texel, row-major from its top-left corner, each `0` to `colors`; `x` and `y` are the place of an image in its texture (`0` for an image with its own texture, the offset of a packed image in its page, ADR-0228). The array is shared read-only, as the pixels of a texture (ADR-0047): 1 byte per texel, a quarter of the 4 bytes of the image;
  - a **line palette**, `createLinePalette(colors, lines, rgb)`: `colors × lines` values, the color `c` of line `y` at `y × colors + c`. The array stays the caller's: it rewrites it on the runtime thread, then calls `update(linePalette)`; the backend draws the new colors from the next present. A change without `update` may or may not be drawn.
  - Refusals (`IllegalArgumentException`, nothing created): a size or a count that is not positive, `colors` above `255`, a `null` or too short array, a slot above `colors`; `update` of a handle that is not a living line palette.
  - A texture store that holds no such resource (a fake of a test) keeps the default methods, which throw `UnsupportedOperationException`; `render-awt`, `render-opengl` and the recording backend implement them.
- **Entry.** `raster(indexMap, linePalette)` on the command buffer sets the raster of the last entry, as the other chained setters; each `add` starts the entry without one (`CommandBuffer.NO_RASTER`, `0`). A backend reads it with `RenderCommand.getIndexMap()` and `getLinePalette()`.
- **Drawing.** For each pixel of line `y` that an entry with a raster draws from the texel `t` of its texture:
  - the slot `s` of `t` is read from the index map (`0` for a texel outside its rectangle);
  - when `s ≥ 1`, the red, green and blue of the texel become the color `s − 1` of line `min(y, lines − 1)` of the line palette; its alpha is kept;
  - then the tint, the alpha and the blend mode of the entry apply as for every entry (the formulas of ADR-0196). A CPU backend rounds each channel half up; a GPU backend agrees within 2 units per channel, and draws an opaque texel of an untinted entry at full opacity exactly.
  - The line is the frame line of the pixel, also for a scaled or rotated entry and inside a viewport: the palette follows the screen, not the texture.
- **No raster.** An entry whose index map or line palette is not alive, or whose two resources do not have the same number of colors, is drawn without raster. The normal map of an entry (ADR-0209) is unchanged by its raster.
- **Split screen** (point 8). A palette belongs to the entries that name it: each view of a split screen binds its entries to its own line palette, written from its own camera.

### Line scroll (`render-api`, `REQ-RASTER-002`; delivered by the batches of the perspective floor)

Since [ADR-0256](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) (owner answer of 2026-12-07 to the proposal of [`perspective-floor.md`](perspective-floor.md)), the line scroll and the perspective floor are one line mechanism with two sources, the frame drawn so far and an image. The stage below is implemented by the batches 1 to 3 of that page, after batch 3 of this one; what it shows is unchanged.

- **API.** `lineScroll(layer, table)` adds a line-scroll stage (`StageKind.LINE_SCROLL`), in the viewport current when it is added, with the order rules of the stages of ADR-0209: it runs after every entry of a layer up to its own and before every entry of a higher layer, and the entries of the higher layers (a heads-up display) are drawn over the result unmoved.
  - `table` is a `LineTable` (`render-api`, [`perspective-floor.md`](perspective-floor.md)): for each line of the logical frame, the line it shows, a start and a step along it in 1/4096 of a pixel. A horizontal offset in whole pixels (`0`: unchanged, point 10) is the start of minus that many pixels with a step of one pixel per pixel; a line shows itself (point 12) unless the table names another. `LineScroll` writes such a table from its offsets and its rows.
  - The table is indexed by frame line and has at least as many lines as the logical frame; a `null` or shorter table is an `IllegalArgumentException`. It is read at the present, not copied: the game keeps it unchanged until then.
- **Result.** With `[left, right) × [top, bottom)` the viewport of the stage clipped to the frame and `s` the frame before the stage, for whole offsets, each pixel `(x, y)` of the viewport becomes `s(clamp(x − offset(y), left, right − 1), clamp(row(y), top, bottom − 1))`: the columns uncovered by a shift repeat the edge pixel of the line, and nothing is read outside the viewport, so a view of a split screen never shows its neighbour (point 11). The pixels are copies: every backend draws the same ones exactly.
- **Helper** (`graphics`, `LineScroll`, batch 1, and batch 1 of the perspective floor): the two tables of a stage, preallocated for a line count, cleared to no shift, with `setCameraY` as the line program, and filled by line ranges:
  - `wave(fromLine, toLine, amplitude, wavelength, phase, linesPerStep)`: `round(amplitude × sin(2π × (l + phase) / wavelength))`, `l` the line from `fromLine` rounded down to a multiple of `linesPerStep`, the wavelength and the phase in lines; the sine is computed by `StrictMath` on an angle reduced to an eighth of a turn, so the same on every platform and without allocation;
  - `steps(fromLine, toLine, stripHeight, strips, amplitude, step)`: strips of `stripHeight` lines whose offsets repeat every `strips` strips and climb one pixel per pass from `0` to `amplitude` and back, each strip one step later than the previous one (the shifts of 1 pixel travelling from strip to strip of the water of the earlier games);
  - `fill(fromLine, toLine, offset)` and `set(line, offset)`: raw offsets;
  - `rows(fromLine, toLine, sourceLine, step)`, `mirror(fromLine, toLine, axisLine)` and `setRow(line, row)`: source rows, for a reflection (the line under the axis shows the line above it) or a vertical squash;
  - from batch 1 of the perspective floor, `render(commands, layer)` writes its line table and adds the stage.

### Backends (batches 2 and 3; the line scroll with the batches 2 and 3 of the perspective floor)

- **`render-awt`** (CPU, batch 2).
  - An entry with a raster is drawn by a loop over the pixels of the logical frame (the `int` array of its image), in place of its Java2D drawing, never besides it.
  - Fast path: an entry that is not rotated, with a scale of `1` or `-1` on each axis (mirrored or flipped), without tint and at full opacity, in the `NORMAL` blend mode, whose source rectangle lies inside its index map: one read of the texel, one of the slot and one of the line palette per pixel, the row of the palette computed once per line; an opaque texel is written, a transparent one skipped, a translucent one blended by the formula.
  - General path: every other entry (rotated, scaled, tinted, faded, `ADDITIVE` or `MULTIPLY`) maps each pixel center to its texel by the inverse of its transform (`AwtSampler`) and applies the formulas in `double`; documented as slower.
  - The line scroll shifts each line of the viewport in place (one copy of the shifted part and the fill of the uncovered columns); a line with an offset of `0` is skipped. With source rows, the lines of the viewport are first copied once, then each line that changes is written from the copy.
- **`render-opengl`** (GPU, desktop and Android, batch 3; OpenGL ES 2.0 and GLSL ES 1.00 only).
  - An index map is an 8-bit `LUMINANCE` texture of its rectangle; a line palette an `RGBA` texture whose sides are powers of two, uploaded when it was created or updated, or in a new context, and never otherwise.
  - The entries with a raster are drawn by their own program (the texture of the entry, its index map and its line palette on three texture units): the slot read from the index map selects the column of the line palette without arithmetic, and the line is `gl_FragCoord.y` scaled by a power of two; no band is computed in the shader. A batch of the sprite pass also breaks where the raster of the entries changes.
  - Precision. `gl_FragCoord` and the fragment stage of some devices have medium precision only (10 bits of mantissa at least): the line is then exact up to a logical height of 1,024 lines, and the color up to 127 source colors; with high precision in the fragment stage (every desktop, most phones), up to 255 colors and the largest texture of the device. A test simulates the medium precision over every line and slot at those limits.
  - The line scroll draws the lines that change as horizontal strips, one per run of lines sharing an offset and a source step, from the frame into the second target of the effects (ADR-0209), then back into the frame: no table texture, no arithmetic in a shader, nothing uploaded but vertices.
  - Until batch 3, `render-opengl` draws the entries without their raster.
- **Recording backend** (`test-support`, batch 2): records the index map and the line palette of each entry, the resources created, and the updates of each line palette; the table of each line-scroll stage with batch 1 of the perspective floor.

### Opt-in of sprites and tile maps (batch 4, `REQ-RASTER-004`)

- `ImageCache.bakeIndexMap(image, palette)` gives an `IndexMap`: the slots of an image for the source colors of a palette, baked once and shared, cached under the key and the discriminator of the image followed by the source key of the palette (the bakes of ADR-0056), created in the texture store at the place of the image in its texture, counted for 1 byte per pixel in the memory of the cache, and released with its last handle. A development reload of the image leaves it unchanged, as a baked variant.
- `Sprite.setRaster(indexMap, linePalette)` (and `AnimatedSprite`, which sets the one of its sprite) writes the raster on every entry of the sprite; `null` values clear it. The index map must be the one of an image of the size and place of the image the frames are drawn from, and have as many colors as the line palette (`IllegalArgumentException`); a released one is an `IllegalStateException`. The sprite releases nothing.
- `TileMap.setRaster(indexMap, linePalette)` writes it on every tile entry, with the index map of its tileset image. `TileMapChunks` bakes, in the same step as a chunk, an index-map chunk of the same size from the slots of its cells, turned as the cells are, created in the texture store and carried by the command of the chunk; it is released with its chunk, and every baked chunk is baked again when the raster of the map changes (as its normal chunk, ADR-0226).

### Example (batch 4)

`RasterEffectsExample` (`examples`, headless core, with an AWT and an LWJGL launcher): a tile layer with a gradient by bands, anchored to the world; a hero with a palette of his own, crossing a water line that moves every frame; the line scroll under the water line; a heads-up display drawn after the stage, unmoved. Its images and palettes are drawn by a deterministic script recorded in a `provenance.json` (no generated art).

## Envisaged APIs / contracts

Proposals, reviewed in the pull request of each batch (new signatures implementing this VALIDATED page, `AGENTS.md` section 3). Where a detail is left to a batch, performance comes first, then the ease of use for a game (decision 15):

- `render-api`: `TextureStore.createIndexMap`, `createLinePalette` and `update` (default methods); `CommandBuffer.raster`, `NO_RASTER`, `getIndexMap(entry)`, `getLinePalette(entry)`; `RenderCommand.getIndexMap()` and `getLinePalette()`; with the perspective floor, `lineScroll(layer, table)`, `LineTable`, `StageKind.LINE_SCROLL` and `RenderStage.getLineTable()`. No AWT, OpenGL or Android type (`REQ-DISPLAY-006`).
- `test-support`: `RecordedCommand.getIndexMap()` and `getLinePalette()`, the raster resources of `RecordingBackend`; the line table of `RecordedStage` with the perspective floor.
- `graphics`: `RasterPalette`, `RasterPaletteLoader`, `LineProgram`, `LinePalette`, `LineScroll` (batch 1); `IndexMap`, `ImageCache.bakeIndexMap`, `Sprite.setRaster`, `AnimatedSprite.setRaster` (batch 4).
- `tilemap`: `TileMap.setRaster`, the index-map chunks of `TileMapChunks` (batch 4).

## Batches (order)

Each batch is one pull request against `rewrite/v11`, started from the merged result of the previous one, and records its details in the ADR reserved for it. Reserved identifiers: ADR-0245 for this page, ADR-0246 and the decisions 0247 to 0249 for the batches 1 to 4 in that order, `OQ-235` for this proposal, the questions 236 and 237 for the gaps the batches find. The line scroll (`REQ-RASTER-002`) is delivered between batches 3 and 4 by the batches 1 to 3 of [`perspective-floor.md`](perspective-floor.md) ([ADR-0256](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md), decision 12): batches 2 and 3 below are the raster of an entry only.

1. **Palettes, programs and tables in `graphics`** (`REQ-RASTER-003`; ADR-0246; done). `RasterPalette` with its slots and source key, `RasterPaletteLoader`, `LineProgram`, `LinePalette` (the table), `LineScroll` (the tables and their fillers). Depends on: nothing. Files it may edit: `lionengine-graphics/**`, this page, `docs/api-index/050-graphics.txt`, `docs/traceability/383-RASTER.txt`, `docs/engine-features.md#raster-effects`, `docs/decisions/0246-*.md` with its index file. Read: this page ("Units and conventions" to "Line palette", "Line scroll" helper); ADR-0245; `ColorMapping`, `PixelBuffer`, `PngDecoder`, `FontLoader` and their tests. Tests: the slots (exact colors, alpha, transparent pixels), the file refusals with their row and column, the segments (overrides, clipping at both ends, the camera line, refusals), the resolution (changed lines only, refusals, determinism), the wave, the steps and the rows against values computed by hand, allocation tests of the program, the resolution and the fillers. Acceptance: the unit tests; coverage of the new classes at least 80 %. Model Opus, effort `high`.
2. **The raster of an entry in `render-api`, `test-support` and `render-awt`** (`REQ-RASTER-001`, `REQ-RASTER-005` on the CPU; decision 0247). The resources of `TextureStore`, the raster fields of `CommandBuffer`, their read path; `RecordingBackend`; `render-awt` (the fast and general paths). Depends on: batch 1 (the tests build their tables with it) and nothing else. Files it may edit: `lionengine-render-api/**`, `lionengine-test-support/**`, `lionengine-render-awt/**`, `.github/workflows/build.yml` (the benchmark job), this page, `docs/api-index/160-display-and-output-filters.txt`, `docs/api-index/190-platform-and-render-extensions.txt`, `docs/traceability/383-RASTER.txt`, `docs/testing.md`, `docs/decisions/0247-*.md` with its index file. Read: this page ("Raster palette of an entry", "Backends"); ADR-0245; `CommandBuffer`, `CommandStages`, `RenderStage`, `RenderCommand`, `TextureStore`, `RenderBackendContract`, `AwtFrame`, `AwtTextures`, `AwtEffects`, `AwtSampler`, `AwtBlend`, `AwtFrameAllocationTest`, `RecordingBackend`, `RecordedStage`. Tests: `CommandBufferTest` (fields, defaults, growth, refusals, steady state), the contract (the rules of the resources; the pixels of each formula on a backend that draws them: a gradient, a split at each line edge, a mirrored, a rotated, a tinted and a faded entry, each blend mode, an entry without raster unchanged, a dead resource), allocation tests of a frame with rasters, the AWT benchmark with its budget. Acceptance: the contract on `render-awt` and the recording backend; the budget of a raster layer in "Budgets" met and recorded here. Model Opus, effort `high`.
3. **`render-opengl`, desktop and Android** (`REQ-RASTER-001`, `REQ-RASTER-005` on the GPU; decision 0248). The index-map and line-palette textures, the raster program and its batches, the context loss. Depends on: batch 2. Files it may edit: `lionengine-render-opengl/**`, `lionengine-platform-lwjgl/src/test/**`, `lionengine-examples/src/test/java/com/b3dgs/lionengine/examples/DesktopRendererParityTest.java`, `android/verification/src/androidTest/**`, `lionengine-render-api/src/test/**` (the contract hook of batch 2 removed), this page, `docs/traceability/383-RASTER.txt`, `docs/testing.md`, `docs/android-compatibility.md`, `docs/decisions/0248-*.md` with its index file. Read: this page ("Backends"); ADR-0245 and the decision of batch 2; `GlSprites`, `GlQuads`, `GlTextures`, `GlShaders`, `GlStages`, `GlChain`, `GlTarget`, `GlNormals`, `FakeGl`, `GlRenderBackendTest`, `DesktopRendererParityTest`, `AndroidRenderParityTest`; the two pitfalls files of the engine-batch skill. Tests: the calls over `FakeGl` (formats, units, one upload per update and none otherwise, the batch breaks), the medium-precision simulation, the contract on desktop OpenGL, `DesktopRendererParityTest` (line edges, mirroring, tint and alpha), `AndroidRenderParityTest` on the emulator of the Android verification job, the shaders compiled as `#version 100` and `#version 120`. Acceptance: the same pixels as `render-awt` within 2 units, exactly for an opaque texel of an untinted entry; the time of a raster layer on desktop OpenGL reported. Model Opus, effort `xhigh` (shader precision, two bindings, the device job).
4. **Opt-in, example and documentation** (`REQ-RASTER-004`; decision 0249). `IndexMap` and `ImageCache.bakeIndexMap`, the store-bound `LinePalette`, the raster of `Sprite`, `AnimatedSprite`, `TileMap` and `TileMapChunks`; `RasterEffectsExample` with its launchers, its generated assets and their provenance; the area of [`../engine-features.md`](../engine-features.md), the API index. Depends on: batches 1 to 3 and the batches 1 to 3 of the perspective floor (the line scroll of its example). Files it may edit: `lionengine-graphics/**`, `lionengine-tilemap/**`, the package `raster` of `lionengine-examples` (main, test and resources), `android/verification/src/androidTest/**`, this page, `docs/api-index/050-graphics.txt`, `docs/api-index/130-tilemap.txt`, `docs/traceability/383-RASTER.txt`, `docs/engine-features.md#raster-effects`, `docs/game-development-guide.md`, `docs/decisions/0249-*.md` with its index file. Read: this page ("Opt-in of sprites and tile maps", "Example"); ADR-0245 and the decisions of batches 1 to 3; `ImageCache`, `ImageEntry`, `Sprite`, `AnimatedSprite`, `TileMap`, `TileMapChunks`, `SpriteNormalMapTest`, `TileMapNormalMapTest`, `LightsExample` and its test, an example with generated assets and its `provenance.json`. Tests: the cache of the index maps (sharing, keys, memory, release, a packed image), the entries of a sprite and of a tile map with and without raster, the index-map chunks against the map drawn tile by tile, the example on the recording backend and through the capture of `render-awt`, its frames on desktop OpenGL. Acceptance: the example test; the captures of the closing; every acceptance criterion below. Model Opus, effort `high`.

## Budgets

Measured by the benchmark tests of batches 2 and 3 (tag `benchmark`, ADR-0079) and recorded here and in [`../testing.md`](../testing.md):

- `render-awt`: a tile layer with a raster costs no more than the Java2D drawing of the same layer without one (a throwaway measure of 2026-12-07 on the 4-processor cloud container of the session, 320 × 256 pixels, 416 tiles of 16 × 16 pixels, 16 colors, a fifth of the texels transparent: 0.19 ms for the Java2D drawing of `AwtFrame`, 0.15 ms for a loop with the palette lookup; 0.57 ms and 0.44 ms at 640 × 360 pixels);
- `render-awt`: a line scroll costs no more than one row copy per shifted line (and one copy of the viewport when source rows are given) (measured by batch 2 of the perspective floor);
- `render-opengl`: no CPU fallback and no pre-baked variant; a frame whose tables did not change uploads nothing, a changed line palette is one upload;
- memory: an index map holds 1 byte per texel in the store and 1 in the cache array it shares, a quarter of its image; no copy of an image per set of colors anywhere;
- allocation: writing the programs and tables, resolving them, updating and presenting them allocates nothing in steady state (`REQ-PERF-001`).

## Lifecycle and concurrency

Everything runs on the runtime thread (ADR-0018): the game writes its programs and tables in the update or render phase, resolves them before the present, and the backend reads them in `present`. The image cache owns the index maps it bakes (reference counted, released with their last handle); the code that creates a `LinePalette` closes it; the game owns its `LineProgram` and `LineScroll` objects, plain memory. The backends keep the arrays of the index maps and line palettes to upload them again after a lost context (ADR-0047, ADR-0114); their textures are made at the first frame that draws them, or at `prepare`, and released with the resource.

## Units and Android/DEX compatibility

Lines and pixels of the logical frame, Y down; colors `0xRRGGBB`; the wavelength and the phase of a wave in lines. `graphics`, `render-api` and `tilemap` use `int`, `long` and `double` arithmetic, arrays, `System.arraycopy`, `Arrays.fill`, `Math.floorMod` and `Math.floorDiv` (API 24), `StrictMath.sin`, `StrictMath.cos` and `Math.round` (API 1): no new JDK API. `render-opengl` uses OpenGL ES 2.0 only: `GL_LUMINANCE` textures, `glPixelStorei(GL_UNPACK_ALIGNMENT, 1)`, three texture units, `gl_FragCoord`, textures whose sides are powers of two; its shaders stay GLSL ES 1.00 and compile as `#version 100` and `#version 120`. Nothing new to verify beyond the check of [`../android-compatibility.md`](../android-compatibility.md) in each batch, and the device test of batch 3.

## Dependencies

No new dependency between modules: `graphics` and `tilemap` already depend on `render-api`; `render-awt`, `render-opengl` and `test-support` implement it. No third-party library.

## Tests

- Unit tests: the palette, its slots and its file; the line program, the line palette and the line-scroll tables; the fields and the stage of `CommandBuffer`; the raster of sprites, tile maps and chunks; the calls over `FakeGl`; the medium-precision simulation.
- Contract tests: the resources of the texture store and the pixels of each formula in the contract suites of the `render-api` test JAR (the line scroll with the perspective floor), bound by `render-awt`, the recording backend, `render-opengl` over `FakeGl` (calls only) and on desktop OpenGL (platform test).
- Integration tests: the example test of batch 4.
- Platform/performance tests: `DesktopRendererParityTest` (AWT against desktop OpenGL) and `AndroidRenderParityTest` (OpenGL ES on the emulator against the formulas); allocation tests (`AllocationMeasure.steadyState`); the benchmarks of "Budgets".

## State

Proposal written and decided on 2026-12-07 (`OQ-235`, [ADR-0245](../decisions/0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md)).

- Batch 1 done on 2026-12-07 ([ADR-0246](../decisions/0246-raster-effects-batch-1-palette-program-and-table-signatures.md), `REQ-RASTER-003`), in `graphics`, plain Java without any render contract: `RasterPalette` (`of(pixels)`, the colors by row, `getSlot(argb)` and `index(pixels)` through a table of the source colors built once, `getSourceKey()`; every pixel of a palette image opaque, mistakes reported by row and column from `1`), `RasterPaletteLoader.load(resources, key)` (the built-in PNG decoder; `DefinitionException` with the key, the row as line and the column), `LineProgram` (`clear`, `setCameraY`, `bands`, `split`, `none`, `fill`, `set`, `getRow`, `NO_ROW`; an empty range and a line outside the frame write nothing; rows checked at the resolution), `LinePalette(palette, lines)` (the source colors on every line at creation; `resolve(program)` checks the whole program, then writes the changed lines and tells whether one changed), `LineScroll` (`set`, `fill`, `wave` with the wavelength and the phase in lines, `steps`, `setRow`, `rows`, `mirror`, `isMapped`). Checked by `RasterPaletteTest`, `RasterPaletteLoaderTest`, `LineProgramTest`, `LinePaletteTest` and `LineScrollTest`, with an allocation test of each per-frame path. The index maps cached by the image cache, the store-bound `LinePalette` and `LineScroll.render` come with batch 4, after the store methods of batch 2.

## Acceptance criteria

- [ ] Requirements covered: gradient bands, a moving split exact to the pixel and two palettes on screen (tiles and hero) with the same pixels on `render-awt` and `render-opengl`, line edges, mirroring, tint and alpha included; a line scroll with the same pixels, the heads-up display above it untouched.
- [ ] Entries without a raster and frames without a line-scroll stage render exactly as before (regression tests).
- [ ] Program writes, resolution, updates and presents allocate nothing (tests); the budgets are met and reported; no pre-baked color variant, index maps at a quarter of their image.
- [ ] API reviewed in the pull request of each batch.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc (units, conventions, ownership, thread).
- [ ] The example runs on desktop AWT, on LWJGL and in the Android verification application; its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified (the device test of batch 3).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 380
phase: 5–6
modules: `graphics`, `render-api`, `render-awt`, `render-opengl`, `test-support`, `tilemap`, `examples`
requirements: REQ-RASTER-001 to REQ-RASTER-005
batches: 4
done: 1 (2026-12-07, ADR-0246)
remaining: 2 to 4; next: batch 2 (the raster of an entry in `render-api`, `test-support` and `render-awt`); the line scroll with the batches 1 to 3 of the perspective floor
-->
