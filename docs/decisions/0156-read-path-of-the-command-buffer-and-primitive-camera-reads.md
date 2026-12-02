# ADR-0156 — Read path of the command buffer for backends and primitive reads of the camera view

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (answers to the open question `OQ-197` on 2026-12-02: option A for each of its four points); agent, under that decision, for the names and details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-SPRITE-010`, `REQ-CAM-001`, `REQ-CAM-007`, `REQ-PERF-002`, `REQ-DOC-001`
- Open questions resolved: `OQ-197`, points 1 and 4 (points 2 and 3 are decided by the owner too and get their own ADR with their batch)
- Supersedes / superseded by: none. It completes [ADR-0026](0026-graphics-pixels-cache-transforms-animation-and-commands.md) (the command buffer read by the backends) and [ADR-0091](0091-camera-view-rectangle-view-transform-translation-and-zoom-clamp.md) (the view values of the camera)

## Context

The review of 2026-12-01 (`REVIEW_REPORT.md`, findings P4 and P9) found two per-frame costs that only a new public method can remove:

- every getter of `CommandBuffer` checks its entry index, and a backend calls about 20 of them per entry: `GlQuads`, `GlSprites` and `AwtFrame` paid about 20 range checks per quad, on frames of several thousand quads;
- `Camera.getViewTransform` and `Camera.getViewRectangle` create a record per call. The desktop JVM usually removes it; ART on API 21 does not, so a scene that reads them every frame for each view allocates every frame, against the engine's rule for the frame path.

`OQ-197` recommended to measure on the reference phone first. The owner decided on 2026-12-02 to take the four read paths now (option A of each point): the two here are small, additive, and need no measure to be correct.

## Decision

1. **`RenderCommand`** (agent: the name), a public final class of `render-api`: a holder of every value of one entry (texture, source rectangle, position, scale, rotation, pivot, tint, alpha, layer and the viewport already resolved to the whole logical frame when none was set), with one getter per value and no setter. Only `CommandBuffer` fills it.
2. **`CommandBuffer.read(int rank, RenderCommand target)`** fills the holder with the entry at a rank of the drawing order, with one check of the rank. The values are those of the existing getters for `getEntry(rank)`. A `null` holder is refused with `IllegalArgumentException`, a rank outside `[0, size())` with `IndexOutOfBoundsException`. It allocates nothing.
3. **The checked getters stay**, with their contract: tests, tools and a backend that needs one value keep using them. Nothing is deprecated.
4. **The engine's backends use the read path**: `GlSprites` and `GlQuads` (`render-opengl`, so the desktop and Android OpenGL renderers) and `AwtFrame` (`render-awt`) keep one holder and read each entry once. What they draw does not change (`DesktopRendererParityTest`, `GlQuadsTest`, `AwtRenderBackendTest` unchanged in their expectations).
5. **`CameraView`** (agent: the name and the method names), a public final class of `camera` obtained with `Camera.getView()`, the same instance for the life of the camera, as `getFollow()` gives the follow. Each method returns a `double`, takes the presentation factor `alpha` and refuses one outside `[0, 1]`:
   - `getScale(alpha)`, `getOffsetX(alpha)`, `getOffsetY(alpha)`: the components of `getViewTransform(alpha)`, shake included, for the rendering, so `screenX = worldX * scale + offsetX` and `screenY = offsetY - worldY * scale`;
   - `getPickingOffsetX(alpha)`, `getPickingOffsetY(alpha)`: the offsets of `getViewTransform(alpha, false)`, shake ignored, for picking;
   - `getLeft(alpha)`, `getBottom(alpha)`, `getWidth(alpha)`, `getHeight(alpha)`: the components of `getViewRectangle(alpha)`, shake included.
   They return the same bits as the records and allocate nothing. The reads are on their own class, not on `Camera`, because `Camera` already has 39 public methods (Sonar counts 49 with the private ones, for a limit of 50), and two names for the picking offsets avoid a boolean parameter.
6. **The records stay**, with their contract and their checks: `getViewTransform` and `getViewRectangle` still refuse a view that overflows `double` (the record constructors check it). The primitive reads do not check the overflow: such a view gives an infinite or NaN value, as `getPixelX` saturates rather than refuses. A game that wants the check reads the record.
7. **`composition` is not changed here**: `ViewFrame` hands a `ViewTransform` to the render code of a view (ADR-0149), one record per view and per frame. Replacing it is a change of that contract, left to a later decision if a measure on Android asks for it.

## Options considered

- A, a holder filled by one checked read, and primitive camera reads (chosen): additive, no existing contract changes, no object exposed that a caller could corrupt.
- B, expose the arrays of the command buffer to the backends: the cheapest read, but the buffer could no longer change its storage, and a backend could write into a frame.
- C, unchecked getters (`getXUnchecked(entry)`): twenty more public methods whose misuse reads stale entries silently.
- D, for the camera, a reused mutable value filled by the camera: one more type with the same content as the record, and a value that changes under the code that kept it.
- E, wait for the Android measure (the earlier recommendation): no API added without a number, at the price of the question staying open.

## Consequences

- Positive consequences: one range check per entry instead of about 20 in the three renderers; a frame that reads the camera through the primitive reads allocates nothing on any runtime.
- Costs / constraints: one public class and one method more in `render-api`, one public class in `camera` and one method more on `Camera`; two ways to read the same values, kept equal by tests.
- Impact on modules and APIs: `render-api` (`RenderCommand`, `CommandBuffer.read`), `render-opengl`, `render-awt`, `camera` (`CameraView`, `Camera.getView()`); no dependency between modules changes.
- Impact on tests and documentation (including Android/DEX compatibility): `CommandBufferTest` (`testRead`, the allocation measure with reads), `GlQuadsTest` on the holder, `CameraTest` (`testPrimitiveReads`, the refused `alpha`), `CameraAllocationTest`; the examples `RenderCommandExample` and `CameraExample`; `api-index.md`, `features/platform-and-rendering.md`, `features/camera.md`, `traceability.md`, `open-questions.md`. Android: plain fields and arithmetic only.

## Validation

Owner decision of 2026-12-02 on `OQ-197` (option A of points 1 and 4). Tests: `CommandBufferTest`, `GlQuadsTest`, `GlRenderBackendTest` and the renderer tests of `render-opengl` and `render-awt` (with the platform tests, `DesktopRendererParityTest`), `CameraTest`, `CameraAllocationTest`, `RenderCommandExampleTest`, `CameraExampleTest`. The gain on the reference phone is read from the frame benchmark of ADR-0145 at the owner's next run; no number is claimed here.
