# ADR-0258 — Perspective floor batch 1: the line table, its entry and its stage, the model and the layer

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: agent, under the delegation of perspective-floor batch 1 (new signatures implementing the VALIDATED [`features/perspective-floor.md`](../features/perspective-floor.md), `AGENTS.md` section 3, and the order of [ADR-0256](0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) decision 20: exact first, then no copy and no allocation, then the ease of tuning for a game), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-FLOOR-001`, the contract of `REQ-FLOOR-002` and of `REQ-RASTER-002`; keeps `REQ-SPRITE-010`, `REQ-PERF-001` and `REQ-TEST-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It takes the number 0258: the number 0257, which ADR-0256 reserved for this batch, was taken meanwhile by batch 5 of the rigid bodies. It applies decisions 1 to 4, 6, 8 to 11, 13, 14, 16 and 17 of [ADR-0256](0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md), and the line scroll of [ADR-0245](0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) as ADR-0256 restated it

## Context

The feature page states the line table, the entry and the stage that take one, the model of a plane and the layer that writes its table. It leaves to the pull request of batch 1 the signatures, and does not say what a new table holds, what the types of a start and of a step are, what a line scroll does with a frame line beyond its table, how the recording backend copies a table, how the rows of a ceiling are numbered by the getters of the layer, in which direction a drift moves, nor what the renderers do with a line entry before the batches that draw it. `CommandBuffer` was already at the size limits of the quality gate (50 methods, 25 fields).

## Decision

1. **Scope.** `render-api` gains the line table, the entry and the stage that take one, and their read path; `test-support` records them; `graphics` gains the layer and the render of `LineScroll`. `render-awt` and `render-opengl` draw nothing for them until the batches 2 and 3 of the feature (decision 10).
2. **`LineTable`.** `LineTable(lines)`, `ONE` (`4096`), `set(line, sourceRow, start, step)`, `getLineCount()`, `getSourceRow(line)`, `getStart(line)`, `getStep(line)`. A row, a start and a step are `int` values, a start and a step in `1 / ONE` of a source pixel; a renderer computes `start + x * step` in `long`. Any value is accepted: a step of `0` repeats one source pixel, a negative step mirrors the walk. A new table shows each line as it is (its own row, a start of `0`, a step of `ONE`). A table of no line is refused; a line outside the table is an `IndexOutOfBoundsException`.
3. **`WrapMode`.** `REPEAT` (a position taken modulo the width of the source rectangle) and `CLAMP` (kept between its first and its last column).
4. **Line entry.** `CommandBuffer.lines(table, width, wrap)` sets the last entry and returns the buffer, as the other setters; the table and the wrap mode must be given and the width be positive, or nothing is changed. An entry has no table by default, and `add` gives none to a new entry. The buffer refers to the table, without copy, until the next `clear()`.
5. **Line-scroll stage.** `CommandBuffer.lineScroll(layer, table)` adds a stage of the kind `StageKind.LINE_SCROLL` in the viewport of the next entries, ordered among the other stages by its layer. Its table is indexed by line of the logical frame, whatever the viewport; a frame line beyond the table is left as drawn.
6. **Read path.** `RenderCommand.getLineTable()` (`null` for an entry drawn as a quad), `getLineWidth()` (`0` then) and `getLineWrap()` (`REPEAT` then); `RenderStage.getLineTable()` (`null` for another stage). As for the raster (ADR-0247, decision 3), the buffer has no checked getter per entry for them.
7. **`CommandBuffer` within its limits.** Its viewports and its line tables move into package-private holders (`CommandViewports`, `CommandLines`) and its argument checks into `CommandChecks`: it keeps 50 methods with the two new ones and goes from 25 fields to 24. Nothing public changes, and the messages of its refusals are kept.
8. **Recording backend.** `RecordedLineTable` is an immutable copy of a table, made at the present, equal to another copy of the same values; `RecordedLineTable.of(table)` lets a test build the one it expects. `RecordedCommand.getLineTable()`, `getLineWidth()` and `getLineWrap()`; `RecordedStage` gains the component `lineTable` and keeps a constructor without it for the effects and the lightings.
9. **`PerspectiveLayer`.** `PerspectiveLayer(image)`, `setScale(top, bottom)`, `setFactor(near, y)`, `setOffset(x, y)`, `setDrift(pixelsPerSecond)`, `advance(seconds)`, `setVanishingX(x)`, `setOrientation(orientation)` with the nested `Orientation` (`FLOOR`, `CEILING`), `setWidth(pixels)`, `setLayer(layer)`, `render(commands, scrollX, scrollY, width, height)`, `getRowScale(row)`, `getRowStart(row)`, `getRowStep(row)`.
   - The three getters take a row of the plane, `0` at its far edge, for a floor and for a ceiling alike; before the first render they give a scale of `1`, a start of `0` and a step of `ONE`.
   - The vanishing point is the center of the width of the plane until one is set, and follows that width.
   - A positive drift moves the image as a scroll to the right does; `advance` keeps it wrapped into the width of the image at the near edge.
   - The start of a row lies in `[0, W * ONE]`; its step is `round(ONE / scale)`, `0` for a scale beyond `2 * ONE` pixels per texel.
   - The phase is computed in `double` from the absolute scroll. With values a `double` holds exactly (a scroll and factors that are sums of a few powers of two), the rows come back to the same starts after the loop distance at any scroll, ten million pixels included; with other values a start may differ by one position, `1 / ONE` of a texel.
   - A refused argument changes nothing and adds nothing.
10. **`LineScroll.render(commands, layer)`.** The helper owns a `LineTable` of its lines, written at each render: the line shows its source row from the start `-offset * ONE` (kept in the range of an `int`) with a step of `ONE`. It adds one stage through `lineScroll(layer, table)`.
11. **Renderers until their batches.** `render-awt` and `render-opengl` draw nothing for an entry given a line table and do not run a line-scroll stage; batch 2 draws them on the CPU, batch 3 on the GPU. Their passes of the normals still see such an entry as a quad: the batch of each renderer settles it with the drawing.
12. **Allocation.** Writing a table, giving it to an entry or to a stage, reading it, rendering the layer and the line scroll allocate nothing after the creation of the objects.

## Options considered

- **Taken**: the decisions above.
- Decision 2: `long` starts (twice the memory of a table for positions no source reaches: an image of 32,768 texels needs 27 bits); refusing a step of `0` or a negative one (the mechanism allows them, and a mirrored walk is a use).
- Decision 4: a table given at `add` (a ninth kind of `add`; the setters are how every other field of an entry is given).
- Decision 5: a table required to cover the frame (a table for a part of the frame, or for another frame height, would be refused for no gain).
- Decision 7: removing little-used checked getters of the buffer (a change of an existing public API); one more array field per value (26 fields and more).
- Decision 8: recording the table itself (it is written again at the next frame); a copy as three arrays in `RecordedCommand` (no equality for `RecordedStage`, a record compared by value in the tests).
- Decision 9: getters by line of the entry (a game that places an object on the plane thinks in rows of the plane); a phase accumulated from frame to frame (it drifts, which the page forbids).
- Decision 11: refusing a line entry or a line-scroll stage in a renderer that does not draw it yet (the recording backend and the tests of the layer need them accepted).

## Consequences

- Positive consequences: one table for the plane and for the line scroll; the model of a plane is checked without any renderer; `CommandBuffer` has room again under its limits.
- Costs / constraints: a frame that uses a `PerspectiveLayer` or a `LineScroll` shows nothing of them until batches 2 and 3; a start may differ by `1 / 4096` of a texel after the loop distance for values a `double` does not hold exactly.
- Impact on modules and APIs: `render-api` (`LineTable`, `WrapMode`, `CommandBuffer`, `RenderCommand`, `RenderStage`, `StageKind`), `test-support` (`RecordedLineTable`, `RecordedCommand`, `RecordedStage`), `graphics` (`PerspectiveLayer`, `LineScroll`); two lines each in `AwtFrame`, `AwtEffects`, `GlSprites` and `GlStages`. No new dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `LineTableTest`, `CommandBufferTest`, `RecordingBackendTest`, `PerspectiveLayerTest`, `LineScrollTest`; the feature page, the page of the raster effects, the API index, the traceability matrix. Android/DEX: `int`, `long` and `double` arithmetic, arrays, `Math.floor`, `Math.round` (API 1), `Math.floorMod` on `long` (API 24) and `Math.clamp` on `long` (verified on API 26, ADR-0044); no new JDK API.

## Validation

ACCEPTED on 2026-12-08 under the delegation stated above; reviewed in the pull request of the batch.
