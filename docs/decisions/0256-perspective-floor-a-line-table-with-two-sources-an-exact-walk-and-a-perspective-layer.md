# ADR-0256 — Perspective floor: a line table with two sources, an exact walk in whole numbers and a perspective layer

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (answer of 2026-12-07 to `OQ-240`: "all recommended", so option A of each of the 15 points); decisions 16 to 20 are the details written by the agent in the proposal, reviewed in its pull request
- Related requirements: `REQ-FLOOR-001` to `REQ-FLOOR-003` (new, VALIDATED on 2026-12-07); delivers `REQ-RASTER-002` on the same mechanism; keeps `REQ-SPRITE-010`, `REQ-SPRITE-012`, `REQ-SPRITE-014` and `REQ-PERF-001`
- Open questions resolved: `OQ-240` (points 1 to 15)
- Supersedes / superseded by: none; extends [ADR-0026](0026-graphics-pixels-cache-transforms-animation-and-commands.md) (an entry may be drawn through a line table), [ADR-0136](0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) (a second kind of background layer, with the conventions of the parallax layer) and [ADR-0245](0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) (the tables of its line-scroll stage, decisions 9 and 12, are given as one line table; the result of the stage, decision 18, is unchanged); applies decision 10 of [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) (the floor of a projection)

## Context

The games of the Amiga drew floors and cloud ceilings in perspective from one image already drawn in perspective: each row stretched horizontally by its own factor and scrolled at the speed of its depth. The engine can only repeat an image unscaled (`ParallaxLayer`, ADR-0136). The earlier engine line resized each row once into its own image and moved the rows by accumulated increments with a reset: copies of every row in memory, a visible jump at each reset that grows with the speed, seams of one pixel between copies, rows drifting apart between resets, and constants tying the depth to the speed.

The owner asked for a plane that is exact at any speed and any scroll, tuned by independent values, with the same pixels on every renderer of version 11 and no resized copy, and for one line mechanism shared with the line scroll of raster effects (ADR-0245) instead of two. The proposal is [`../features/perspective-floor.md`](../features/perspective-floor.md), which holds every rule and value; the options are those of `OQ-240`.

## Decision

1. **One mechanism, two sources** (point 1). A line table says, for each line drawn, which row of a source it shows, from which position and with which step. Its first source is the frame drawn so far: the line-scroll stage of ADR-0245. Its second source is an image: the plane of this feature.
2. **The image source is an entry** (point 2). A render command entry given a line table is ordered, clipped to its viewport, tinted, faded and blended as every entry.
3. **Depth** (point 3). Two scales, `scaleTop` at the far edge and `scaleBottom` at the near edge, in frame pixels per texel; their ratio is the depth of the view.
4. **Speed** (point 4). `nearFactor`, the speed of the near edge relative to the scroll; the speed of every other row follows from its scale.
5. **Source image** (point 5). An image drawn in perspective: the row `i` of the plane shows the row `i` of the image. A plane drawn from a top-down texture is a later feature.
6. **Ceiling** (point 6). An orientation, floor or ceiling: the ceiling is the same plane upside down.
7. **Sampling** (point 7). Nearest only.
8. **Vertical motion** (point 8). The plane moves vertically by a factor of the vertical scroll, as a parallax layer.
9. **Name** (point 9). `PerspectiveLayer`, in `graphics`, beside `ParallaxLayer`.
10. **Exact walk** (point 10). The walk along a row is done in whole numbers: a start and a step in 1/4096 of a texel, computed from the model in `double` at each frame; the pixel `x` shows the texel `floor((start + x * step) / 4096)`. Every renderer decides each pixel from the same two integers.
11. **One table** (point 11). `LineTable`, public in `render-api`, for both sources. The line-scroll stage takes it in place of its array of offsets and its optional array of rows: a whole-pixel shift is a step of one pixel per pixel and a whole start, and stays exact.
12. **Order of the batches** (point 12). One pull request at a time: raster-effects batch 2 (the raster of an entry) and batch 3 (its OpenGL part), then the batches 1 to 3 of this feature, which deliver the line scroll with the line table, then raster-effects batch 4 and batch 4 of this feature (the examples).
13. **No raster on a plane** (point 13). An entry drawn through a line table ignores its raster, for now.
14. **No horizontal scale of the frame lines in `LineScroll`** (point 14). The helper keeps writing whole-pixel offsets and source rows; the mechanism would allow a step, later.
15. **Projection of 2.5D depth** (point 15). The page states now how a plane agrees with a projection (decision 10 of ADR-0250): with the horizon at the line `vy`, a camera at the height `h` above the floor and an image whose texel is `k` pixels of the reference plane wide, `scaleTop = k * (top - vy) / (h * pixelsPerUnit)`, `scaleBottom = k * (top + H - vy) / (h * pixelsPerUnit)`, `nearFactor = scaleBottom / k` and the vanishing point of the projection. The layer keeps its own parameters; a method setting them from a `Projection` and a floor height is added after the batch of 2.5D depth that gives `graphics` its dependency on `camera`, neither feature waiting for the other.
16. **Model.** The row `i` of the `H` rows of the plane has the scale `scaleTop + (scaleBottom - scaleTop) * (i + 0.5) / H`. Every row is read from the phase `frac((scrollX * nearFactor + drift) / (W * scaleBottom)) * W` texels, computed from the absolute scroll at each frame and never accumulated; at the pixel `x` the position is `((x + 0.5 - cx) / scale_i + phase) mod W`, `cx` the vanishing point. The row `i` thus moves at `nearFactor * scale_i / scaleBottom` times the scroll, and every row comes back to its start together after `W * scaleBottom / nearFactor` pixels.
17. **Line entry.** `add(texture, x, y, width, height).position(left, top).lines(table, width, wrap)`: `width` pixels from `left`, one row per line of the table from `top`, each line walked from its start with its step over its source row, wrapped modulo the width of the source rectangle (`WrapMode.REPEAT`) or clamped to its ends (`WrapMode.CLAMP`). The scale, the rotation, the pivot, the normal map and the raster of such an entry are not used.
18. **Backends.** `render-awt` draws both sources by a loop over the pixels of the logical frame, and keeps the in-place shift of ADR-0245 for the frame lines whose step is one. `render-opengl` draws each line as quads of one pixel row, split where the walk wraps or reaches an edge, their texture coordinates computed on the CPU from the same integers and shifted by half a step of the grid, in the batch and with the program of the sprites: no new shader, one draw call for a plane, nothing uploaded. The recording backend records the table of each entry and stage. There is no capability query.
19. **Budgets.** On `render-awt` a plane of 96 rows at 640 by 360 pixels costs at most 0.2 ms as a median, and no more than the same image drawn unscaled over the same rows; on `render-opengl` one draw call, no upload and nothing allocated; in memory the image only; nothing allocated in steady state.
20. **Requirements and batches.** `REQ-FLOOR-001` (the model and the layer), `REQ-FLOOR-002` (the line table and its two sources), `REQ-FLOOR-003` (the budgets), all *Should*. Four batches: the line table, the model and the layer; `render-awt`; `render-opengl` on the desktop and on Android; the example and its documentation. Reserved: the decisions 0257 to 0260 for them in that order and the question 241 for a gap. Where a detail is left to a batch, the order of the request applies: exact first (no seam, no jump, no drift, the same pixels on every renderer), then no copy and no allocation, then the ease of tuning for a game.

## Options considered

- **Taken**: option A of each point of `OQ-240`.
- Point 1. B, a row-mapped image of its own beside the line scroll: two mechanisms, two contracts and two sets of renderer code for the same walk. C, ordinary scaled entries, one per copy of each row: no change of the render contract, but fractional positions and scaled Java2D drawings, so seams and no certain parity.
- Point 2. B, a stage at a layer: it could not be tinted, faded or ordered among the entries of its layer.
- Point 3. B, a depth ratio and the near scale; C, the distance of the horizon in rows and the near scale: the same plane, less direct to read on screen than the two edges.
- Point 4. B, the loop distance in pixels: it changes with the near scale, so the two values would no longer be independent.
- Point 5. B, a top-down texture now: a second source model (a source row per depth), forward motion and rotation, none of them asked.
- Point 6. B, a negative row step: the same picture, but a parameter whose sign has a meaning.
- Point 7. B, an optional linear filtering along a row: blurred pixel art, and no exact parity.
- Point 8. B, fixed on screen: a plane could not follow a level that scrolls vertically.
- Point 9. B, `FloorLayer`; C, `ParallaxFloor`: a ceiling is not a floor, and the layer is not a parallax layer.
- Point 10. B, `double` on the CPU and interpolated quads on the GPU: a pixel on a texel boundary shows either texel, a few per frame at arbitrary phases.
- Point 11. B, the stage keeps its two arrays and the image gets tables of its own: two table types for one walk.
- Point 12. B, raster effects finished first with its line scroll as first specified: the stage written twice.
- Point 13. B, a raster palette on a plane now: one more path in each renderer for a use nobody asked for.
- Point 14. B, a horizontal scale of the frame lines now: more helper API before a game needs it.
- Point 15. B, a `Projection` from the first batch: this feature would wait for two batches of 2.5D depth. C, no link: a game would derive the values from the two pages by hand.

## Consequences

- Positive consequences: a floor and a ceiling that loop without seam, jump or drift, for the memory of one image; one line mechanism for the plane and for the line scroll of raster effects; the same pixels on every renderer by construction, the integers of the walk being shared.
- Costs / constraints: the step being rounded to 1/4096 of a texel, the position at the far end of a row is off by at most its width over 8192 of a texel (0.08 texel across 640 pixels); on `render-opengl` the exactness holds where texture coordinates are interpolated with 24 bits, for a source up to 512 texels wide; the line scroll of raster effects waits for the batches of this feature; a plane takes no raster and no filtering.
- Impact on modules and APIs: `render-api` (`LineTable`, `WrapMode`, `CommandBuffer.lines`, `lineScroll(layer, table)`, `RenderCommand`, `RenderStage`, `StageKind.LINE_SCROLL`), `test-support` (the records of the tables), `graphics` (`PerspectiveLayer`; `LineScroll.render` writes a line table), `render-awt`, `render-opengl`, `examples`. No new dependency between modules.
- Impact on tests and documentation (including Android/DEX compatibility): the tests of the model, the contract of the pixels of both sources, the parity tests on the desktop and on Android, the benchmarks; the feature page, [`../features/raster-effects.md`](../features/raster-effects.md) (its line scroll), the API index, the traceability matrix. Android/DEX: `int`, `long` and `double` arithmetic and arrays, OpenGL ES 2.0 with the program, the buffers and the texture units already used; nothing new to verify beyond the device test of batch 3.

## Validation

ACCEPTED on 2026-12-07 by the owner's answer to `OQ-240`.
