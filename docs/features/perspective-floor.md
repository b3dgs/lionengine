# Feature: perspective floor (a looping plane scaled and scrolled line by line)

**Status: VALIDATED** (written on 2026-12-07 at the owner's request: a background plane shown in perspective, as the floors and cloud ceilings of the Amiga games, each line of a pre-drawn image stretched and scrolled by its own factor, exact at any speed, with the same pixels on every renderer; decided the same day by the owner's answer to `OQ-240`, "all recommended", option A of each of its 15 points, recorded in [ADR-0256](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) with `REQ-FLOOR-001` to `REQ-FLOOR-003`). The point numbers below are those of `OQ-240`.

- Owner: project owner
- Roadmap phase: before Phase 6, driven by the first game's needs ([`../roadmap.md`](../roadmap.md))
- Affected modules: `graphics`, `render-api`, `render-awt`, `render-opengl` (desktop and Android), `test-support` (the recording backend), `examples`; the tests of `render-awt`, `render-opengl`, `platform-lwjgl`, `examples` and `android/verification`
- Requirements: `REQ-FLOOR-001` to `REQ-FLOOR-003`; delivers `REQ-RASTER-002` (the line scroll of [`raster-effects.md`](raster-effects.md)) on the same mechanism; keeps `REQ-SPRITE-010`, `REQ-SPRITE-012`, `REQ-SPRITE-014` and `REQ-PERF-001`
- Applicable ADRs: [`ADR-0256`](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) (the decision of this page), [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md) (render commands and their order), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md) (pixel layout, nearest sampling, the shader dialect), [`ADR-0079`](../decisions/0079-ecs-benchmark-harness-stand-in-scene-and-trend-job.md) (benchmarks), [`ADR-0136`](../decisions/0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) (parallax layers and their conventions), [`ADR-0162`](../decisions/0162-android-minimum-api-26.md) (Android minimum), [`ADR-0196`](../decisions/0196-blend-modes-of-render-command-entries.md) (blend formulas, the parity tolerance), [`ADR-0209`](../decisions/0209-lights-normal-maps-and-effects-after-a-layer.md) (stages), [`ADR-0245`](../decisions/0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) (the line scroll this feature shares its mechanism with), [`ADR-0258`](../decisions/0258-perspective-floor-batch-1-the-line-table-its-entry-and-stage-the-model-and-the-layer.md) and [`ADR-0259`](../decisions/0259-perspective-floor-batch-2-the-line-entry-and-the-line-scroll-in-render-awt-their-contract-and-their-benchmark.md) (the details of batches 1 and 2)
- Open questions involved: none open; `OQ-240` (points 1 to 15) resolved on 2026-12-07, option A of each point
- Reserved identifiers of the whole feature (dispatch check of 2026-12-07, above the numbers reserved by [`raster-effects.md`](raster-effects.md) and by [`two-and-a-half-d.md`](two-and-a-half-d.md), and above the decision 0255 the steering batch of game AI took meanwhile): the decision numbers 0256 to 0260 (ADR-0256 is the decision of this page) and the question numbers 240 and 241 (`OQ-240` is this proposal); the decision 0257 and the question 241 were taken meanwhile by other features, see "Batches (order)"

## Objective

Show a rectangular image, already drawn in perspective, as a background plane that repeats forever: each of its rows is stretched horizontally by its own factor, narrow at the far edge and wide at the near one, around a vanishing point, and each row scrolls at the speed of its depth. A floor has its far edge at the top; the same image upside down is a ceiling of clouds. A game tunes it with a few independent values: how deep the view is, how fast the plane goes.

Today a game can only repeat an image unscaled (`ParallaxLayer`, ADR-0136). The earlier engine line resized each row once into its own image and moved the rows by accumulated increments with a reset: copies of every row in memory, a visible jump at each reset that grows with the speed (up to 3.4 pixels on the nearest row), seams of one pixel between copies, rows drifting apart between resets, and constants that tie the depth to the speed. The design below makes each of these impossible: nothing is accumulated, nothing is resized, nothing is reset.

## Out of scope

A plane seen from above drawn from a top-down texture, with forward motion or rotation (a later feature, point 5); filtering (nearest sampling only, point 7); a vertical stretch of the rows (each destination row is one source row); curved or tilted planes; a raster palette on the plane (point 13); the fog or fade of the far rows (a game draws a gradient over it); pixels drawn by the recording backend of `test-support`.

## Expected behavior

### Units and conventions

- Pixels of the logical frame, X to the right, Y down on screen; the scroll is the position of the view, X to the right and Y up, as for `ParallaxLayer` (ADR-0136).
- A **texel** is a pixel of the source image; its rows are counted from the top. The image is `W` texels wide and `H` rows high.
- A scale is the number of frame pixels one texel covers horizontally. Fixed-point positions and steps are in 1/4096 of a texel.

### Model (`REQ-FLOOR-001`)

For a flat plane, the on-screen scale and the on-screen speed of a row are both proportional to the inverse of its depth, which is linear in the distance from the horizon.

- **Scale.** The row `i` of the plane (`0` at its far edge) has the scale `scale_i = scaleTop + (scaleBottom - scaleTop) * (i + 0.5) / H`. The ratio `scaleBottom / scaleTop` is the depth of the view: `1` is flat, larger is deeper. The horizon lies `scaleTop * H / (scaleBottom - scaleTop)` rows beyond the far edge.
- **Phase.** In texels: `phase = frac((scrollX * nearFactor + drift) / (W * scaleBottom)) * W`. It is computed from the absolute scroll at each frame, never accumulated. The drift is the distance a plane moves by itself (clouds), advanced by the game at a speed in pixels per second and kept wrapped modulo `W * scaleBottom`.
- **Sampling.** At the pixel `x` of a row, `x` counted from the left edge of the plane, the position in the image is `u = ((x + 0.5 - cx) / scale_i + phase) mod W`, and the pixel shows the texel `floor(u)` of its source row; `cx` is the vanishing point, the center of the width of the plane by default.
- **Consequences**, each checked by a test:
  - the row `i` moves on screen at `nearFactor * scale_i / scaleBottom` times the scroll, so the near edge moves at `nearFactor` times the scroll;
  - every row comes back to its start together after the scroll travels `W * scaleBottom / nearFactor` pixels: the loop distance;
  - there is no reset, no copy to place and no seam: the pattern repeats modulo `W` texels on every row, at any scroll, negative or huge;
  - changing the depth while keeping `scaleBottom` leaves the near edge and its speed unchanged; `scaleTop = scaleBottom` is a plane repeated at one scale.
- **Orientation** (point 6). `FLOOR`: the row `i` is the destination row `i` from the top and shows the source row `i`. `CEILING`: the plane is upside down, the destination row `j` from the top is the row `H - 1 - j` of the plane and shows the source row `H - 1 - j`: the wide rows are at the top.
- **Vertical placement** (point 8). The top row of the plane is drawn at `floor(offsetY + scrollY * factorY)`, Y down, as a parallax layer; its left edge at `floor(offsetX)`. The plane is `H` rows high and as wide as the frame unless the game gives it a width.

### Exact walk (point 10)

The walk along a row is done in whole numbers, the same in every renderer: for each row the layer computes, from the model in `double`, a start `floor(u_0 * 4096)` (`u_0` the position at the first pixel of the row, wrapped into `[0, W)`) and a step `round(4096 / scale_i)`; the pixel `x` shows the texel `floor((start + x * step) / 4096)` modulo `W`. Every renderer decides each pixel from the same two integers, so they cannot disagree, and the walk on the CPU is one addition, one shift and one comparison per pixel. The step being rounded, the position at the far end of a row is off by at most its width over 8192 of a texel (0.08 texel across 640 pixels): below what a nearest sampling shows.

### Line transform: one mechanism, two sources (`REQ-FLOOR-002`, `REQ-RASTER-002`, points 1, 2 and 11)

The plane and the line scroll of [`raster-effects.md`](raster-effects.md) are one mechanism: a **line table** says, for each line drawn, which row of a source it shows, from which position and with which step.

- **`LineTable`** (`render-api`): for each of its lines, a source row, a start and a step, the last two in 1/4096 of a texel (`LineTable.ONE`); preallocated for a number of lines, rewritten by its owner every frame without allocation, read by the backend at the present. A whole-pixel shift by `o` pixels is the start `-o * ONE` with the step `ONE`.
- **Source 1, the frame drawn so far**: the line-scroll stage of ADR-0245, `lineScroll(layer, table)`: the table is indexed by frame line, positions are frame columns, and both are clamped to the viewport of the stage (the edge pixel is repeated). The line scroll of raster effects is the case of a step of `ONE` and whole starts, shifted in place on the CPU as specified there; `LineScroll` (`graphics`) writes such a table.
- **Source 2, an image**: a render command entry given a line table, `add(texture, x, y, width, height).position(left, top).lines(table, width, wrap)`: the destination is `width` pixels wide from `left` and one row per line of the table from `top` (both rounded down); the line `r` shows the row `table.getSourceRow(r)` of the source rectangle of the entry, walked from its start with its step, wrapped modulo the width of the source rectangle (`WrapMode.REPEAT`) or clamped to its ends (`WrapMode.CLAMP`); a line whose source row is outside the source rectangle draws nothing. The entry is ordered, clipped to its viewport, tinted, faded and blended as every entry (ADR-0026, ADR-0196); its scale, rotation, pivot, normal map and raster are not used.
- **Backends.** Every backend draws both sources; there is no capability query.
  - `render-awt`: a loop over the pixels of the logical frame, one read per pixel, an opaque untinted entry written directly and the others blended by the formulas of ADR-0196; the frame source keeps the in-place shift of ADR-0245 for the lines whose step is `ONE`.
    - Done in batch 2 (ADR-0259). The entry is offset by its viewport and clipped to it, its position rounded down; a texel of its source rectangle outside its texture is transparent. An entry without tint, at full opacity, in the `NORMAL` mode is drawn in whole numbers; repeated, with its source rectangle inside its texture, it takes the direct loop: its walk goes by the step nearest to zero that shows the same columns, forward or backward, and is cut where it passes an end of the source rectangle (one addition and one shift per pixel, no comparison for the wrap), or, when it passes an end every few pixels, kept inside by one comparison per pixel. Every other entry takes a general loop, with the formulas in `double` when it is tinted, faded or blended. In a frame with normal maps and a lighting, the entry writes "no normal" where it covers the frame at half its opacity or more, as an entry without normal map, and stays in the loop it would take without normals. A line of the frame source walked with a step of `ONE` is shifted by `floor(start / ONE)` pixels; one walked with another step is written pixel by pixel from a copy of the line, the column kept inside the viewport of the stage.
  - `render-opengl`: each line is drawn as quads of one pixel row, split where the walk wraps or reaches an edge, their texture coordinates computed on the CPU from the same integers and shifted by half a step of the grid, so that the texel a fragment reads is the one the CPU chose wherever texture coordinates are interpolated with 24 bits (every desktop, the devices with high precision in their fragment stage), for a source up to 512 texels wide; the quads of an image go into the batch of the sprite pass with its program (no new shader, one draw call for a plane, nothing uploaded); those of the frame source are drawn from the frame into the second target of the effects and back.
  - The recording backend records the table of each entry and stage.
- **Parity.** The same pixels on `render-awt` and `render-opengl`: exactly for an opaque untinted plane, within 2 units per channel for a tinted, faded or blended one (the tolerance of ADR-0196). On a device that interpolates texture coordinates with less precision, a pixel may show the neighbouring texel where its position is within the stated margin (1/8192 of a texel) of a texel boundary; the parity tests count such pixels and expect none.

### Agreement with the projection of 2.5D depth (point 15)

[ADR-0250](../decisions/0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) (decision 10) fixes how a floor and the objects of a depth layer agree: under a camera at the height `h` above the floor, the row `r` pixels below the horizon line `y = vy` shows the floor at the scale `r / (h * pixelsPerUnit)`. The model above is that law: its scale is linear in the row and is `0` on the horizon. A plane whose top row is at the screen line `top`, drawn from an image whose texel is `k` pixels of the reference plane wide, agrees with a projection when:

- `scaleTop = k * (top - vy) / (h * pixelsPerUnit)` and `scaleBottom = k * (top + H - vy) / (h * pixelsPerUnit)` (the plane lies below the horizon: `top > vy`);
- the scroll is the camera X in pixels and `nearFactor = scaleBottom / k`, so that the row of a distance moves as a sprite standing at that distance;
- the vanishing point is the one of the projection: `cx = vx - left`.

The layer keeps its own independent parameters, which a game without a projection tunes by eye. A method that sets them from a `Projection` and a floor height comes after the batch of 2.5D depth that gives `graphics` its dependency on `camera` (its batch 2), in the batch of this page then running, so that neither feature waits for the other.

### Layer (`graphics`, `REQ-FLOOR-001`)

`PerspectiveLayer` (point 9), beside `ParallaxLayer` and with its conventions: created over an image the caller keeps loaded; `setScale(scaleTop, scaleBottom)` (point 3; finite and positive, `1` and `1` by default), `setFactor(nearFactor, factorY)` (point 4; `1` and `1` by default), `setOffset(x, y)`, `setDrift(pixelsPerSecond)` with `advance(seconds)`, `setVanishingX(x)` (the center of the width by default), `setOrientation(FLOOR or CEILING)`, `setWidth(pixels)` (the frame width by default), `setLayer(layer)`; `render(commands, scrollX, scrollY, width, height)` computes the table of its rows and adds one entry. It allocates nothing after its creation. `getRowScale(row)`, `getRowStart(row)` and `getRowStep(row)` give the values of the last render, for the tests and for a game that places objects on the plane.

### Example (batch 4)

`PerspectiveFloorExample` (`examples`, headless core, with an AWT and an LWJGL launcher): a floor, a ceiling of clouds drifting by itself and an ordinary `ParallaxLayer` of mountains between them; keys change `scaleTop`, `scaleBottom` and `nearFactor` while it runs, their values drawn on screen, so that a deeper or a flatter view is tuned by eye. Its images are drawn by a deterministic script recorded in a `provenance.json` (no generated art).

## Envisaged APIs / contracts

Proposals, reviewed in the pull request of each batch:

- `render-api`: `LineTable`, `WrapMode`; `CommandBuffer.lines(table, width, wrap)` and `lineScroll(layer, table)`; `RenderCommand.getLineTable()`, `getLineWidth()` and `getLineWrap()`; `StageKind.LINE_SCROLL` and `RenderStage.getLineTable()`. No AWT, OpenGL or Android type (`REQ-DISPLAY-006`).
- `test-support`: the line table of `RecordedCommand` and of `RecordedStage`, copied at the present.
- `graphics`: `PerspectiveLayer`; `LineScroll.render(commands, layer)` writing a `LineTable`.

## Batches (order)

The batches of this page and those of [`raster-effects.md`](raster-effects.md) run in one sequence, one pull request each (point 12, decision 12): raster-effects batch 2 (the raster of an entry) and batch 3 (its OpenGL part), then batches 1 to 3 below, which also deliver the line scroll of raster effects, then raster-effects batch 4 and batch 4 below (the examples). Reserved identifiers: ADR-0256 for this page, ADR-0258 for batch 1, the decisions 0259 and 0260 for the batches 2 and 3, `OQ-240` for this proposal. The decision 0257 and the question 241, which ADR-0256 reserved for batch 1 and for a gap, were taken meanwhile by other features: batch 4, and a gap a batch finds, take the next free number when they need one. The batches of [`two-and-a-half-d.md`](two-and-a-half-d.md) run beside them: its batch 3 (a pixel loop of `render-awt` for scaled entries) starts after raster-effects batches 2 and 3, as its page states, and nothing below waits for it (point 15).

1. **The line table, the model and the layer** (`REQ-FLOOR-001`; the contract of `REQ-FLOOR-002` and `REQ-RASTER-002`; ADR-0258; done). `LineTable`, `WrapMode`, the line entry and the line-scroll stage of `CommandBuffer` with their read path; the recording backend; `PerspectiveLayer`; `LineScroll.render`; `render-awt` and `render-opengl` skip the line entries and the line-scroll stages until batches 2 and 3. Depends on: raster-effects batches 2 and 3 (the order of decision 12; by its code, batch 2 only). Files it may edit: `lionengine-render-api/**`, `lionengine-test-support/**`, `lionengine-graphics/**`, `AwtFrame.java` and `AwtEffects.java` of `render-awt`, `GlSprites.java` and `GlStages.java` of `render-opengl`, one test case in `AwtRasterTest.java` and in `GlRenderBackendTest.java` for what they leave undrawn, the area of `docs/engine-features.md`, this page, [`raster-effects.md`](raster-effects.md), `docs/api-index/050-graphics.txt`, `docs/api-index/190-platform-and-render-extensions.txt`, `docs/traceability/386-FLOOR.txt`, `docs/traceability/383-RASTER.txt`, the decision file 0258 with its index file. Tests: the row speeds equal to `nearFactor * scale_i / scaleBottom`; the same starts after the loop distance; no discontinuity between successive steps at any speed and in both directions; negative and huge scrolls (ten million pixels) at full precision; the ceiling; `scaleTop = scaleBottom`; the depth changed with the near edge unchanged; refusals; no allocation per frame; the entry and the stage of the command buffer (fields, defaults, growth, refusals, the recording). Model Opus, effort `high`.
2. **`render-awt`** (`REQ-FLOOR-002`, `REQ-RASTER-002`, `REQ-FLOOR-003` on the CPU; ADR-0259; done). The loops of the image source and of the frame source; the contract suite of the pixels; reference images computed from the model; allocation tests; the benchmark with its budgets. Depends on: batch 1. Files it may edit: `lionengine-render-awt/**`, `lionengine-render-api/src/test/**`, `lionengine-test-support/src/test/**`, `.github/workflows/build.yml` (the benchmark job, if raster-effects batch 2 has not added the module), the area of `docs/engine-features.md`, this page, [`raster-effects.md`](raster-effects.md), `docs/traceability/386-FLOOR.txt`, `docs/traceability/383-RASTER.txt`, `docs/testing.md`, the decision file 0259 with its index file. Model Opus, effort `high`.
3. **`render-opengl`, desktop and Android** (`REQ-FLOOR-002`, `REQ-RASTER-002`, `REQ-FLOOR-003` on the GPU). The split quads of both sources; the calls over `FakeGl` (one draw call for a plane, no upload); the contract on desktop OpenGL; `DesktopRendererParityTest` (several depths, both directions, sub-pixel phases, the ceiling, a line scroll) with the count of differing pixels, expected at zero; a simulation of the interpolation margin; `AndroidRenderParityTest`. Depends on: batch 2 and raster-effects batch 3. Files it may edit: `lionengine-render-opengl/**`, `lionengine-platform-lwjgl/src/test/**`, `DesktopRendererParityTest.java` of `examples`, `android/verification/src/androidTest/**`, the area of `docs/engine-features.md`, this page, [`raster-effects.md`](raster-effects.md), `docs/traceability/386-FLOOR.txt`, `docs/traceability/383-RASTER.txt`, `docs/testing.md`, `docs/android-compatibility.md`, the decision file 0260 with its index file. Model Opus, effort `xhigh`.
4. **Example and documentation.** `PerspectiveFloorExample` with its launchers, its generated assets and their provenance, its tests; the area of [`../engine-features.md`](../engine-features.md); the API index. Depends on: batches 1 to 3. Files it may edit: the package `floor` of `lionengine-examples` (main, test and resources), `android/verification/src/androidTest/**`, this page, `docs/api-index/050-graphics.txt`, `docs/traceability/386-FLOOR.txt`, `docs/engine-features.md#perspective-floor`, `docs/game-development-guide.md`, its decision file (the next free number) with its index file. Model Sonnet, effort `medium`.

## Budgets

Measured by the benchmark tests of batches 2 and 3 (tag `benchmark`, ADR-0079) and recorded here and in [`../testing.md`](../testing.md):

- `render-awt`: a plane of 96 rows at the logical size of the showcase games (640 by 360 pixels) costs at most 0.2 ms as a median, and no more than the same image drawn unscaled over the same rows by `ParallaxLayer`;
  - Measured by `AwtLinesBenchmarkTest` in batch 2 (ADR-0259, decision 9; the 4-processor cloud container of the session, without coverage instrumentation, the best of 9 interleaved rounds of 400 frames, each round by its median, an image of 256 by 96 texels, scales from `0.5` to `2`, another scroll at each frame), over eight runs, the three images drawn in turn from the warm-up on. The times are those of a whole frame, of which 0.017 ms clear it, on both sides of each comparison. An opaque image: 0.062 to 0.067 ms for the plane against 0.088 to 0.093 ms for the image drawn unscaled by Java2D, 0.71 to 0.72 of it. A fifth of the texels transparent in parts 24 texels wide (clouds): 0.074 to 0.078 ms against 0.092 to 0.093 ms, 0.81 to 0.85. The same share in parts 3 texels wide, which a processor predicts badly: 0.082 to 0.090 ms against 0.082 ms, 1.00 to 1.10: under the 0.2 ms, and a small miss of "no more than the unscaled drawing", inside the 20 % beyond which the trend job reports one. The opaque plane walked backward: 0.062 to 0.069 ms; the plane of an image 16 texels wide, whose walk passes its end every few pixels: 0.073 ms; the opaque plane in a frame with normals and a lighting stage, where it also covers the normals: 0.052 to 0.061 ms more than that frame without it. A plane with a tint, drawn with the formulas in `double`: 0.61 to 0.69 ms.
- `render-opengl`: one draw call for a plane, no texture uploaded per frame, nothing allocated;
- memory: the image only, never a resized copy of a row;
- allocation: writing the table and presenting it allocates nothing in steady state (`REQ-PERF-001`).

## Lifecycle and concurrency

Runtime thread only (ADR-0018): the game advances the drift in its update, the layer writes its table in the render phase, the backend reads it in `present`. The layer refers to its image and does not own it: the caller keeps it loaded and releases it, as for `ParallaxLayer`. A `LineTable` belongs to the object that writes it; the command buffer refers to it until the next `clear()`.

## Units and Android/DEX compatibility

Pixels of the logical frame, texels of the image, scales in pixels per texel, the drift speed in pixels per second, seconds. `graphics` and `render-api` use `int`, `long` and `double` arithmetic, arrays, `Math.floor`, `Math.round` (API 1) and `Math.floorMod` on `long` (API 24): no new JDK API. `render-opengl` draws with the program, the buffers and the texture units it already has: OpenGL ES 2.0 only, no new shader.

## Dependencies

No new dependency between modules. No third-party library.

## Tests

- Unit tests: the model and the layer (batch 1); the line table; the entry and the stage of `CommandBuffer`; the split of a line into quads and its margin (batch 3).
- Contract tests: the pixels of a line entry and of a line scroll in the contract suite of the render backends, bound by `render-awt`, the recording backend, `render-opengl` over `FakeGl` (calls only) and on desktop OpenGL (platform test).
- Integration tests: the example test of batch 4 (thousands of simulated steps at several speeds and in both directions: each row moves by exactly the scroll delta times its speed; the frame after the loop distance equals the first one).
- Platform/performance tests: `DesktopRendererParityTest` and `AndroidRenderParityTest`; allocation tests; the benchmarks of "Budgets".

## State

Proposal written and decided on 2026-12-07 (`OQ-240`, [ADR-0256](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md)).

- Batch 1 done on 2026-12-08 ([ADR-0258](../decisions/0258-perspective-floor-batch-1-the-line-table-its-entry-and-stage-the-model-and-the-layer.md), `REQ-FLOOR-001` and the contract of `REQ-FLOOR-002` and `REQ-RASTER-002`): `LineTable` (a source row, a start and a step per line, `int` values in 1/4096 of a source pixel, a new table showing each line as it is) and `WrapMode`; `CommandBuffer.lines(table, width, wrap)` and `lineScroll(layer, table)`, read by a backend through `RenderCommand.getLineTable()`, `getLineWidth()` and `getLineWrap()`, `RenderStage.getLineTable()` and `StageKind.LINE_SCROLL`; the recording backend copies the tables at the present (`RecordedLineTable`); `PerspectiveLayer` writes the table of a plane from the model (`Orientation.FLOOR` or `CEILING`, the getters of a row by row of the plane); `LineScroll.render(commands, layer)` writes the table of a line scroll. A layer and a line scroll have one table each, which the buffer refers to: each is rendered once per frame, one object per view of a split screen. A positive drift moves the plane to the right, as the drift of a `ParallaxLayer`. Checked by `LineTableTest`, `CommandBufferTest`, `RecordingBackendTest`, `PerspectiveLayerTest` (the model row by row, the speed of each row, the loop distance at scrolls up to ten million pixels, no jump at six speeds in both directions, the ceiling, a flat plane, the depth, the vanishing point, the drift, the refusals, no allocation) and `LineScrollTest`. `render-awt` and `render-opengl` draw nothing for a line entry or a line scroll until batches 2 and 3.
- Batch 2 done on 2026-12-08 ([ADR-0259](../decisions/0259-perspective-floor-batch-2-the-line-entry-and-the-line-scroll-in-render-awt-their-contract-and-their-benchmark.md), `REQ-FLOOR-002`, `REQ-RASTER-002` and `REQ-FLOOR-003` on the CPU): `render-awt` draws an entry given a line table (`AwtLines`: a direct loop, forward and backward, and a general loop) and runs the line-scroll stages (`AwtLineScroll`: lines moved in place, lines walked from a copy, source rows from one copy of the viewport); nothing public was added. Checked by `LineBackendContract`, the contract of the pixels in the `render-api` test JAR, with its reference drawing `LineReference`, on `render-awt` (`AwtLineContractTest`: every pixel exactly) and on the recording backend (`RecordingLineContractTest`: every frame presented): the walk at any start and step, both wrap modes, the source rows, the edges of the texture, of the frame and of a viewport, the formulas, the order, the largest values, the plane of the model flat and in perspective, floor and ceiling, at scrolls up to ten million pixels in both directions, the normals under a lighting, and the line scroll with offsets, rows, viewports, steps and several stages; by `AwtLinesTest` (the same colors in a frame with and without normals, the normals covered by the direct loop and from half the opacity, no allocation alone and beside entries drawn by Java2D) and by `AwtLinesBenchmarkTest` (the budgets above and those of the line scroll in [`raster-effects.md`](raster-effects.md)). `render-opengl` draws nothing for them until batch 3.

## Acceptance criteria

- [ ] No jump: across thousands of simulated steps, at several speeds and in both directions, the pattern of each row moves on screen by exactly the scroll delta times its speed (from the row values and from frames of `render-awt`).
- [ ] After the loop distance, the frame is identical to the first one.
- [ ] Changing the depth while keeping `scaleBottom` keeps the near edge and its speed; `scaleTop = scaleBottom` gives a flat plane at one scale.
- [ ] The same pixels on `render-awt` and `render-opengl`, floor and ceiling (no differing pixel at the logical size of the showcase games).
- [ ] The budgets are met and reported; no resized row anywhere.
- [ ] API reviewed in the pull request of each batch; automated tests added and passing; complete Javadoc (units, conventions, ownership, thread).
- [ ] The example runs on desktop AWT, on LWJGL and in the Android verification application; its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified (the device test of batch 3).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 386
phase: 5–6
modules: `graphics`, `render-api`, `render-awt`, `render-opengl`, `test-support`, `examples`
requirements: REQ-FLOOR-001 to REQ-FLOOR-003
batches: 4
done: 1 (2026-12-08, ADR-0258), 2 (2026-12-08, ADR-0259)
remaining: 3 and 4; next: batch 3 (`render-opengl`, desktop and Android: the split quads of both sources, the contract on desktop OpenGL, the parity tests)
-->
