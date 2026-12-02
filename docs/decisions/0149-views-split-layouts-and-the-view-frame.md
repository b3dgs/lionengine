# ADR-0149 — Composition batch 2: `View`, `Views`, `SplitLayout` and the view frame

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (question round of 2026-12-02 of composition batch 2, the recommended option of each point taken); agent, under the delegation of the batch, for the details marked "agent", reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-MP-001` (views), `REQ-CAM-009`, `REQ-RT-006`
- Open questions resolved: none
- Supersedes / superseded by: none. It applies [ADR-0031](0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) section 3 and [ADR-0146](0146-composition-feature-page-lifecycle-listener-android-background-order-and-batches.md) decision 5, and fixes the signatures they left to the batch

## Context

ADR-0031 section 3 puts `View`, a camera paired with a viewport, in `composition`, and gives the render order of a view: set the viewport, take the camera's view transform with `alpha`, emit the layers. ADR-0146 decision 5 fixes the split layouts: two views side by side, two stacked, four quarters, each an integer division of the logical frame, the odd pixel to the right or bottom view. The feature page ([`features/composition.md`](../features/composition.md), "Views and split screen") adds that the camera's frame size is the viewport's size and that per-frame paths allocate nothing in steady state (`REQ-RT-006`). They leave open how the view hands the frame to the game's render code without giving it a camera (`REQ-CAM-009`), the names of the layouts and of the group of views, and how "allocates nothing" reads against `Camera.getViewTransform`, which creates one value per call, accepted by [ADR-0091](0091-camera-view-rectangle-view-transform-translation-and-zoom-clamp.md) decision 2.

## Decision

1. **Render call (owner: the recommended option).** `View.render(CommandBuffer commands, double alpha, ViewRenderer renderer)` reads the camera state interpolated with `alpha` into the view's `ViewFrame`, sets the viewport on the buffer, calls `ViewRenderer.render(CommandBuffer commands, ViewFrame frame)`, then resets the viewport to the whole logical frame. `ViewRenderer` is a functional interface. `ViewFrame` is a public final class, one per view, rewritten before each call and read during it only: `getIndex()` (the rank of the view among the views rendered, `0` for a view rendered alone), `getAlpha()`, `getViewport()`, `getTransform()` (the `ViewTransform` of `Camera.getViewTransform(alpha)`, shake included), `getPixelX()` and `getPixelY()` (`Camera.getPixelX(alpha)`, `getPixelY(alpha)`), `getWidth()` and `getHeight()` (the viewport size): the rectangle `TileMap.render` takes. The renderer never sees the camera.
2. **Names (owner: the recommended option).** `enum SplitLayout { SIDE_BY_SIDE, STACKED, QUARTERS }` with `getViewCount()` and `Viewport getViewport(int index, int frameWidth, int frameHeight)`; `final class Views`, an ordered group: `new Views(List<View>)`, `static Views split(SplitLayout layout, int frameWidth, int frameHeight, List<Camera> cameras)`, `getCount()`, `get(int index)`, and `render(CommandBuffer, double alpha, ViewRenderer)`, which renders each view in order, rank `0` first, then resets the viewport once, after the last view, so the commands added next (a heads-up display) cover the whole frame.
3. **Allocation (owner: the recommended option).** The view path adds no allocation of its own: a frame allocates the one `ViewTransform` per view that the camera creates (ADR-0091 decision 2) and nothing else. `ViewsTest.testNoAllocation` measures 1,000 frames of four views with `AllocationMeasure.steadyState` and checks that they allocate no more than 1,000 times four `getViewTransform` calls alone, within the 1 KiB tolerance. No camera API changes.
4. **Example (owner: the recommended option).** `examples.composition.SplitScreenExample`: `SIDE_BY_SIDE` over a 320 by 180 frame, two `Player`s on the two halves of one keyboard (two devices, as the `Player` Javadoc describes), each walker followed by the camera of its view through a small `FollowLookup` over the walkers (the world adapter is batch 3), one frame per step presented to the `RenderBackend` the caller gives; `lionengine-examples` gains the `composition` dependency.
5. **Details of the code (agent).**
   - `View(Camera camera, Viewport viewport)`, `getCamera()`, `getViewport()`, `setViewport(Viewport)`: the constructor and `setViewport` call `Camera.setFrameSize(width, height)` with the viewport size, shown from the next frame; the camera keeps its view width in meters, so a game wanting the same pixels per meter in every view sets the view width itself (`Camera.setViewWidth`). The game does not change the frame size of a view's camera itself.
   - Refusals, all `IllegalArgumentException`, leaving the state unchanged: a `null` camera, viewport, buffer or renderer; an `alpha` outside [0, 1] (refused by the camera before the viewport is set, so nothing is added); a split layout index outside the layout, or a frame narrower than its columns or lower than its rows (each view at least one pixel); `Views` with a `null` or empty list, a `null` view, or two views sharing a camera (its frame size would follow only the last viewport); `split` with a camera count different from the layout's, a `null` camera or one given twice, no camera changed by a refusal; `get` with an index outside the group.
   - Views are numbered row by row from the top-left; column `c` starts at `c * (frameWidth / columns)` and the last column takes what is left, the same for rows: the viewports cover the frame without gap or overlap (`SplitLayoutTest.testCoverage`, every size from 2 by 2 to 9 by 9).
   - A view renders nothing outside its viewport: the backend clips each entry to the viewport recorded with it (`CommandBuffer`, ADR-0021); `ViewTest` and `ViewsTest` check on a `RecordingBackend` that every entry of a view carries its viewport and a position relative to it.

## Options considered

### Render call (decision 1)

- **A (taken): a callback with a reused `ViewFrame`** — allocation-free, gives the tile-map rectangle with the transform, and extends to the scene content of batch 4 (background scroll, tile map) without a new signature.
- B: a callback `render(int index, CommandBuffer, ViewTransform)` — no frame type, but a tile map then needs the camera's pixel rectangle from elsewhere, so the game keeps reaching the camera from render code.
- C: `begin(CommandBuffer, alpha)` returning the transform and a static `end(CommandBuffer)` — the game writes its own loop over the views and can forget the reset.

### Names (decision 2)

- **A (taken): `SplitLayout` and `Views`** — the group also serves views that are not a split (a picture in picture).
- B: `SplitLayout` and `SplitScreen`, a group built from a layout only.
- C: static helpers only, no group class.

### Allocation (decision 3)

- **A (taken): nothing beyond the transforms ADR-0091 accepts** — no camera change.
- B: strictly zero bytes — needs an allocation-free transform read on `Camera`, a public camera API change superseding part of ADR-0091.

## Consequences

- Positive consequences: a game renders split screen or any set of views with one call per frame, each view clipped to its viewport with its own camera, and its render code receives values only (`REQ-CAM-009`); the views of `REQ-MP-001` exist, with a two-player demonstrator.
- Costs / constraints: one `ViewTransform` per view and per frame, as before for a single camera; the frame of a view is valid during its renderer call only.
- Impact on modules and APIs: `composition` gains `View`, `Views`, `ViewFrame`, `ViewRenderer` and `SplitLayout`; `lionengine-examples` depends on `composition`; no other module changes.
- Impact on tests and documentation (including Android/DEX compatibility): `SplitLayoutTest`, `ViewTest`, `ViewsTest`, `SplitScreenExampleTest`; the API index, traceability, feature page and engine features updated. `composition` is a shared module compiled at the Android level; the new types use only `java.util.List` and arrays, available at API 21, checked by the lint `NewApi` of the `android` CI job.

## Validation

Decisions 1 to 4 take the recommended option of the question round of composition batch 2, answered by the owner on 2026-12-02; the details marked "agent" and the signatures are reviewed in the pull request of the batch.
