# Feature: camera

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 3, see `roadmap.md`
- Affected modules: `camera`, `core`, `test-support`, `examples`; the follow adapter over the world lives in `composition` (ADR-0031)
- Requirements: `REQ-CAM-001` to `REQ-CAM-010`
- Applicable ADRs: [`ADR-0010`](../decisions/0010-camera-system-in-camera.md), [`ADR-0013`](../decisions/0013-world-coordinates-and-angles.md), [`ADR-0014`](../decisions/0014-meters-to-pixels-numeric-type-and-rotation.md), [`ADR-0017`](../decisions/0017-fixed-step-game-loop.md), [`ADR-0029`](../decisions/0029-camera-details-view-transform-follow-shake-zoom.md), [`ADR-0034`](../decisions/0034-camera-and-ecs-defaults-noise-clamp-slots-capacities-events-shapes.md), [`ADR-0091`](../decisions/0091-camera-view-rectangle-view-transform-translation-and-zoom-clamp.md), [`ADR-0092`](../decisions/0092-camera-follow-and-smoothing.md), [`ADR-0093`](../decisions/0093-camera-zoom-animation.md), [`ADR-0094`](../decisions/0094-camera-shake.md), [`ADR-0095`](../decisions/0095-camera-bounds-dead-zone-follow-offset-and-camera-follow.md), [`ADR-0351`](../decisions/0351-zoomed-world-view-mouse-wheel-and-zoom-keys.md) (the zoomed world view drawn from the camera, no camera change), [`ADR-0484`](../decisions/0484-one-reader-of-the-camera-per-frame-and-the-parts-of-camera.md) (one reader sampled per frame, the parts of `Camera`)
- Open questions involved: none

## Objective

A headless camera representing the visible area of the world: view rectangle and view transform, zoom, translation, follow by object ID, smoothing, bounds and shake.

## Out of scope

Rotation (deferred); parallax (a background-layer feature reading the camera position); split screen and multi-camera need no camera code (several instances, views in `composition`).

## Expected behavior

- **Scale:** the game sets the view width in meters; `pixelsPerMeter = logical frame width in pixels / view width in meters × zoom` (ADR-0014). For pixel art, 1 tile = 1 m and `pixelsPerMeter` equals the tile size.
- **View rectangle** in meters: the logical frame size converted with `pixelsPerMeter` (zoom included).
- **View transform** per frame, from the state interpolated with `alpha`: `scale`, `offsetX`, `offsetY`; `screenX = x * scale + offsetX`, `screenY = offsetY - y * scale`. The reader `CameraView` samples the camera once per frame and keeps these numbers until its next sample; rendering receives only this reader or the derived pixel rectangle (for `tilemap`), never the camera (ADR-0484).
- **Zoom:** multiplier, default 1.0, clamped to `[0.25, 4.0]` by default (configurable); animated over a duration with an `Easing` curve that stays in its range (`SMOOTHSTEP` default, `LINEAR`, `QUAD_IN`, `QUAD_OUT`, ...; `BACK_OUT` and `BOUNCE_OUT` refused, ADR-0194); immediate requests apply at the next frame; pivot on the center or on a world anchor, ignored while following.
- **Translation:** absolute and relative, in meters.
- **Follow:** a lookup contract `long key → position` (or "absent"); the key is the ECS object ID; an absent target stops the follow and the camera keeps its last position, never an exception. Smoothing: exponential, time constant in seconds, default 0 (rigid), frame-rate independent; target switch moves smoothly; explicit `snap`; optional snap distance, off by default. The target is sampled at the end of the update step, after the world's systems and flush.
- **Bounds, dead zone, offset:** optional bounds rectangle in meters applied after follow and smoothing, before shake, centering the view on an axis where it is larger than the bounds; dead zone as a fraction of the view (default 0); follow offset in meters (default 0).
- **Shake:** amplitude in meters, frequency in Hz, duration in seconds, linear decay; fixed-point value noise from the MurmurHash3 finalizer (ADR-0034), bit-exact; per-camera seed (default `0x4C494F4E`) and `reseed`; the strongest of overlapping shakes wins; the logical position never changes.
- **Conversions:** `toScreenX/Y` and `toWorldX/Y` include the shake, as drawn; those of a pointer, `toPickingX/Y`, ignore it (ADR-0484).

## Envisaged APIs / contracts

Responsibilities in [`../architecture/contracts.md`](../architecture/contracts.md) (Camera); canonical type names in [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md); the public types: `Camera` with its parts `CameraZoom`, `CameraBounds`, `CameraShake` and `CameraFollow`, the reader `CameraView`, `FollowLookup`, and `Projection` ([`two-and-a-half-d.md`](two-and-a-half-d.md)); the zoom curves are `Easing` of `core`.

## Batches (order)

1. View rectangle, view transform, translation, zoom clamp (`REQ-CAM-001`, `REQ-CAM-003`, `REQ-CAM-007`, `REQ-CAM-009`).
2. Follow and smoothing (`REQ-CAM-004`, `REQ-CAM-005`).
3. Zoom animation (`REQ-CAM-002`).
4. Shake (`REQ-CAM-006`).
5. Bounds clamp, then dead zone and follow offset (`REQ-CAM-010`).
6. Primitive reads of the view (`REQ-CAM-001`, `REQ-CAM-007`, [ADR-0156](../decisions/0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md)).

## State (2026-12-23)

Batches 1 to 6 are done; the feature is complete. Rotation stays deferred (ADR-0029).

**Names since 2026-12-23** ([ADR-0484](../decisions/0484-one-reader-of-the-camera-per-frame-and-the-parts-of-camera.md)): the notes of the batches below keep the calls of their date. The zoom, the bounds and the shake are now on `camera.getZoom()`, `getBounds()` and `getShake()`, and the frame is read with a `CameraView` sampled once; `ViewTransform`, `ViewRectangle`, `Camera.getView()` and every frame read with an `alpha` are removed. The two tables of ADR-0484 give the new call of each old one; the rules and the values below are unchanged, except that a view that overflows `double` is now refused.

Batch 1 (2026-11-29), view rectangle, view transform, translation and zoom clamp, with the example `CameraExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0091`](../decisions/0091-camera-view-rectangle-view-transform-translation-and-zoom-clamp.md) (owner answers and delegation of the batch):

- `Camera`, a final class: `new Camera(int frameWidth, int frameHeight, double viewWidth)`, the logical frame size in pixels (from `1`) and the view width in meters at zoom `1` (positive, finite); `setFrameSize`, `setViewWidth` and their getters; `getPixelsPerMeter()` is `frameWidth / viewWidth * zoom`. The position is the center of the view, in meters, Y up, `(0, 0)` for a new camera.
- Translation: `setPosition(x, y)` (absolute) and `translate(dx, dy)` (relative); a position that is not finite, given or reached, is refused.
- Interpolation: `capture()` at the start of each step stores the position; the frame reads take `alpha` in `[0, 1]` (anything else refused) and show `previous + (current - previous) * alpha`; a teleport calls `capture()` after the move. The zoom, the frame size and the view width are not interpolated: a change shows from the next frame.
- Values: `getViewTransform(alpha)` gives the record `ViewTransform(scale, offsetX, offsetY)` with `toScreenX`, `toScreenY`, `toWorldX`, `toWorldY`; `getViewRectangle(alpha)` gives the record `ViewRectangle(x, y, width, height)` in meters, left and bottom edges; one value per call. The whole-pixel rectangle of `TileMap.render` is `getPixelX(alpha)`, `getPixelY(alpha)` (the view edges at the camera scale from the world origin, rounded down, saturated to `int`) and the frame size; it allocates nothing.
- Zoom: `setZoom(zoom)` immediate, clamped to `[getZoomMin(), getZoomMax()]`, `Camera.DEFAULT_ZOOM_MIN` (`0.25`) to `Camera.DEFAULT_ZOOM_MAX` (`4.0`) by default; `setZoomRange(min, max)` re-clamps the current zoom; a zoom or a bound that is not positive and finite, and `min > max`, are refused. Pivot on the center only.
- Every refusal is an `IllegalArgumentException` and changes nothing. No shake yet: world to screen and screen to world use the same transform; the `includeShake` choice comes with batch 4.
- Tests: `CameraTest` (scale, transform and rectangle at five zoom values and five `alpha` values, the zoom, frame size and view width not interpolated, teleport, translation and overflow, zoom clamp, range and refusals, the pixel rectangle rounded down and saturated, the reads changing nothing), `ViewTransformTest` (conversions both ways, the Y flip, round trips, refusals), `ViewRectangleTest`, `CameraAllocationTest` (10,000 steps and frames, 1 KiB tolerance), `CameraExampleTest`; device test `CameraTest` on API 21.

Batch 2 (2026-11-29), follow and smoothing, with the example `CameraFollowExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0092`](../decisions/0092-camera-follow-and-smoothing.md) (owner answers and delegation of the batch):

- `FollowLookup`, a functional interface: `boolean locate(long key, double[] position)` writes the object center (meters, Y up) at index `0` and `1` of the camera's array and returns `true`, or returns `false` and writes nothing when the object is absent; never throws for an unknown key; no allocation. A position that is not finite is refused with `IllegalStateException`.
- Set-up (moved to `CameraFollow` by batch 5, same behavior: `getFollow().setLookup`, `start`, `stop`, `isActive`, `getKey`, `CameraFollow.NO_TARGET`): `setFollowLookup(lookup)` once; `follow(key)` starts or switches from the next update (the invalid key `Camera.NO_TARGET`, `0`, refused; without a lookup, `IllegalStateException`); `stopFollow()`, `isFollowing()`, `getFollowKey()`.
- Step: `capture()`, the world update (systems, then flush), then `update(stepSeconds)`: the target is sampled there; absent, the follow stops and the camera keeps its position, never an exception, and the object coming back does not restart it.
- Smoothing: `center += (target - center) * (1 - exp(-step / timeConstant))` with `-StrictMath.expm1` (the same bits on every platform), `setTimeConstant(seconds)` zero or positive, `Camera.DEFAULT_TIME_CONSTANT` `0` (rigid); a switch moves from the current center. `snap()` samples the target, moves onto it and captures (no sweep); `setSnapDistance(meters)` positive, `Camera.DEFAULT_SNAP_DISTANCE` `Double.POSITIVE_INFINITY` (off): a target strictly farther is snapped to instead of smoothed.
- Fake `FakeFollowLookup` in the `camera` test JAR; adapter `WorldFollowLookup` over a world (`World.isAlive` and the `Transformable` storage), in `examples.camera` until composition batch 3 moved it to `composition` (ADR-0150).
- Tests: `CameraFollowTest` (rigid follow, a missing and a removed object, stop, smoothing at 30, 60 and 120 steps per second against the closed form with a target switch, snap and snap distance, lookup change, refusals, a non-finite target and an overflow), `CameraAllocationTest` (10,000 following steps with snaps), `CameraFollowExampleTest`; device test `CameraTest` on API 21.

Batch 3 (2026-11-29), zoom animation, with the example `CameraZoomExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0093`](../decisions/0093-camera-zoom-animation.md) (owner answers and delegation of the batch):

- The curve (replaced by `Easing` of `core` in 2026-12-06, ADR-0194; `QUAD_IN` and `QUAD_OUT` are the old `EASE_IN` and `EASE_OUT`, `isMonotone()` is the check that refuses `BACK_OUT` and `BOUNCE_OUT`), at the time an enum `ZoomCurve`: `LINEAR` (`t`), `SMOOTHSTEP` (`t * t * (3 - 2 * t)`), `EASE_IN` (`t * t`), `EASE_OUT` (`t * (2 - t)`), `apply(t)` with `t` in `[0, 1]` (anything else refused); `Camera.DEFAULT_ZOOM_CURVE` is `SMOOTHSTEP`.
- Requests: `zoomTo(target, durationSeconds)`, `zoomTo(target, durationSeconds, curve)` and `zoomTo(target, durationSeconds, curve, anchorX, anchorY)`, advanced by `update(stepSeconds)` after the follow: the zoom is `start + (target - start) * curve(elapsed / duration)`, exactly the target on the step where the elapsed time reaches the duration (one nanosecond of margin); a new request replaces the running one from the current zoom; `setZoom` stops it; `isZooming()`, `getZoomTarget()`. A duration of `0` applies at once, shown whole from the next frame. The target is clamped to the range at the request; a new range during an animation continues it from the clamped zoom over the remaining time.
- Presentation: `capture()` stores the zoom with the position and the frames show the zoom interpolated with `alpha`; while the zoom changes, the frame center is weighted by the zoom (`lerp(center * zoom) / lerp(zoom)`), so every world point moves in a straight line on the screen and an anchor keeps its pixel in every frame; at a constant zoom the frame center is the batch 1 value. `snap()` captures the position only.
- Anchor: at each step from zoom `z` to `z'`, the center becomes `anchor + (center - anchor) * z / z'`; ignored while following (checked at each step); an immediate anchored request also moves the center of the step start.
- Refusals: target not positive and finite, duration negative or not finite, `null` curve, anchor not finite, an anchored zoom overflowing the position; `IllegalArgumentException`, nothing changed.
- Tests: `ZoomCurveTest` (moved to `EasingTest` of `core`), `CameraZoomTest` (default curve, the same end at 30, 60 and 120 steps per second for each curve, the zoom interpolated with `alpha`, immediate requests, the anchor keeping its pixel in every frame, the immediate anchor, the anchor ignored while following and resumed when the follow stops, replacement, target clamp and new range, snap keeping the zoom interpolation, refusals and overflow), `CameraAllocationTest` (10,000 anchored animation steps with each curve and replacements), `CameraZoomExampleTest`; device test `CameraTest` on API 21.

Batch 4 (2026-11-30), shake, with the example `CameraShakeExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0094`](../decisions/0094-camera-shake.md) (owner answers and delegation of the batch):

- Request: `shake(amplitudeMeters, frequencyHz, durationSeconds)`, each value positive and finite, advanced by `update(stepSeconds)` after the follow and the zoom; `isShaking()`, `getShakeAmplitude()` (the current, decayed amplitude, `0` when none runs). A shake asked while another runs replaces it when its amplitude is at least the current amplitude of the running one (equality restarts it), else it is ignored; shakes never add up.
- Noise: per axis (`0` horizontal, `1` vertical), the lattice value `fmix32(seed + axis * 0x632BE5AB + index * 0x9E3779B9) >> 8`, the lattice coordinate `(long) (n * step * frequency * 65536)` from the `n` steps elapsed since the shake started, the smoothstep weight `f * f * (3 * 2^16 - 2 * f) >> 32` and the noise `a + ((b - a) * w >> 16)` in integer arithmetic; the offset `amplitude * (noise * 2^-23) * (1 - n * step / duration)` in meters, the only `double` step; bit-exact, with reference values tested on the JVM and on API 21.
- End: on the first step where `n * step` reaches the duration minus one nanosecond, with an offset and an amplitude of exactly `0` (0.5 s ends on step 15, 30 and 60 at 30, 60 and 120 steps per second).
- Seed: `Camera.DEFAULT_SHAKE_SEED` (`0x4C494F4E`); `reseed(int)` applies from the next shake, a running shake keeps its seed; `getShakeSeed()`.
- Presentation: `capture()` stores the offset with the position and the zoom; the frames show it interpolated with `alpha`, added to the frame center. The view transform, the view rectangle and the pixel rectangle of the tile map include it; `getX()`, `getY()` and `getPixelsPerMeter()` never do. Picking: `getViewTransform(alpha, false)` ignores the shake (`includeShake`); `getViewTransform(alpha)` is `getViewTransform(alpha, true)`.
- The shake state lives in the package-private `CameraShake`, the shared checks in the package-private `CameraMath`, which keeps `Camera` within the Sonar method limit (50 methods, reached).
- Tests: `CameraShakeTest` (hash, lattice and noise reference values, the 29 reference offsets bit for bit, decay to zero at the duration at 30, 60 and 120 steps per second, strongest wins, reseed at the next shake, logical position unchanged while following and zooming, offset interpolated with `alpha`, frame reads including the shake, picking with and without it, refusals), `CameraAllocationTest` (10,000 shaking steps with replacements and reseeds), `CameraShakeExampleTest`; device test `CameraTest` on API 21.

Batch 5 (2026-11-30), bounds clamp, dead zone and follow offset, with the example `CameraBoundsExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0095`](../decisions/0095-camera-bounds-dead-zone-follow-offset-and-camera-follow.md) (owner answers and delegation of the batch):

- Bounds: `setBounds(minX, minY, maxX, maxY)` in meters, finite, `min <= max` (`min == max` centers the view there); `clearBounds()`, `hasBounds()`, `getBoundsMinX()`, `getBoundsMinY()`, `getBoundsMaxX()`, `getBoundsMaxY()`, infinite without bounds; none by default.
- Clamp: in `update(stepSeconds)`, at each step, following or not, after the follow and the zoom animation, with the view at the zoom the step reached, before the shake; per axis the center is `min(max(center, min + half), max - half)`, or `min / 2 + max / 2` when the view is at least as large as the bounds. `snap()` clamps before it captures; `setPosition`, `translate` and the view size setters stay exact until the next `update`. The shake may show outside the bounds; `getX()` and `getY()` never do after an `update`. An anchored zoom drifts from its anchor where the bounds push the center.
- Follow API: moved from `Camera` to the public `CameraFollow`, reached by `Camera.getFollow()` (`setLookup`, `start(key)`, `stop()`, `isActive()`, `getKey()`, `setTimeConstant`, `setSnapDistance` and their getters, the constants `NO_TARGET`, `DEFAULT_TIME_CONSTANT`, `DEFAULT_SNAP_DISTANCE`), same behavior; `snap()` stays on `Camera`. This keeps `Camera` under the Sonar method limit (49 methods).
- Dead zone: `getFollow().setDeadZone(width, height)`, fractions of the view in `[0, 1]`, `CameraFollow.DEFAULT_DEAD_ZONE` `0`, sized on the view of the step start; while the point stays inside the camera does not move, when it leaves the desired center moves just enough to bring it back to the zone edge, then the smoothing applies; `0` is the batch 2 follow bit for bit.
- Follow offset: `getFollow().setOffset(x, y)` in meters, finite, `CameraFollow.DEFAULT_OFFSET` `0`, added to the target before the dead zone; the snap distance is measured to `target + offset`, and a snap centers on it, ignoring the dead zone.
- Refusals: an edge not finite or unordered, a dead zone fraction outside `[0, 1]` or `NaN`, an offset not finite; an offset overflowing the position at an `update` or a `snap`; `IllegalArgumentException`, nothing changed.
- Tests: `CameraBoundsTest` (each edge at five zoom values, centering on a larger view on one or both axes and on degenerate bounds, the clamp at the next update, view size changes, following with smoothing, a zoom animation with and without an anchor, frames inside while zooming, snaps, the shake outside, refusals, huge bounds), `CameraDeadZoneTest` (no zone, the zone edge at three fractions, one axis, the zone with the zoom and with smoothing, the offset, the snap and the snap distance on the offset point, refusals, overflow), `CameraAllocationTest` (10,000 steps following with a dead zone, an offset and smoothing inside bounds while zooming and shaking, with snaps), `CameraBoundsExampleTest`; the batch 2 tests moved to `CameraFollow`; device test `CameraTest` on API 21.

Batch 6 (2026-12-02), primitive reads of the view, from the owner's answer to `OQ-197` point 4 ([`ADR-0156`](../decisions/0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md)); the example `CameraExample` draws with them.

- `Camera.getView()` gives the `CameraView` of the camera, the same instance for its life.
- `getScale(alpha)`, `getOffsetX(alpha)` and `getOffsetY(alpha)` give the components of `getViewTransform(alpha)`, shake included: `screenX = worldX * scale + offsetX`, `screenY = offsetY - worldY * scale`. `getPickingOffsetX(alpha)` and `getPickingOffsetY(alpha)` give the offsets of `getViewTransform(alpha, false)`, shake ignored.
- `getLeft(alpha)`, `getBottom(alpha)`, `getWidth(alpha)` and `getHeight(alpha)` give the components of `getViewRectangle(alpha)`, in meters, shake included. `getWidth(alpha)` is the width shown by the frame, zoom included; `Camera.getViewWidth()` stays the width at zoom `1`.
- Each is a `double`, the same bits as the record, and allocates nothing: the read for code that runs every frame, since a record per call is an allocation on Android. An `alpha` outside `[0, 1]` is refused. Unlike the records, they do not refuse a view that overflows `double`: the value is then infinite or NaN.
- The records keep their contract. `composition` still hands a `ViewTransform` to the render code of a view (ADR-0149).
- Tests: `CameraTest` (`testPrimitiveReads` at five `alpha` values while scrolling, zooming and shaking, with and without the shake; the refused `alpha`), `CameraAllocationTest` (the primitive reads in the 10,000 steps and frames), `CameraExampleTest`.

The zoomed world view (2026-12-10, [ADR-0351](../decisions/0351-zoomed-world-view-mouse-wheel-and-zoom-keys.md), with [`platform-and-rendering.md`](platform-and-rendering.md) batch 11), without a change to `camera`: a game drawing its world in the pixels of its map (the tile map, ADR-0087) draws it zoomed under a `Viewport` with a zoom, which the renderers apply from the top-left corner of the viewport, and its heads-up display after `resetViewport()` at its own size. The example `ZoomedViewExample` (`examples/camera`) shows the pattern: with `ppm` the pixels per meter of zoom `1` (the frame width over `getViewWidth()`), the render zoom is `view.getScale() / ppm`, `view` the `CameraView` sampled for the frame; the scroll is the whole map pixel at the top-left corner of the view, `floor(view.getLeft() × ppm)` and `floor((view.getBottom() + view.getHeight()) × ppm)`; the map is drawn for `ceil(frame / zoom)` map pixels from it, sprites are placed in map pixels from it, and a pointer at the frame pixel `(fx, fy)` is at `((fx − x) / zoom + left) / ppm` and `(top − (fy − y) / zoom) / ppm` meters. The scroll moves by steps of `zoom` frame pixels. The zoom commands are the game's (the example binds the wheel and the zoom keys of [`input.md`](input.md) batch 11, its own choice). No helper was added to `Camera`.

2026-12-22, review ([ADR-0461](../decisions/0461-images-texts-and-scenery-drawn-through-one-shape.md)): `CameraView` converts without allocation, with the presentation factor: `toScreenX`, `toScreenY`, `toWorldX`, `toWorldY` with the shake, `toPickingX`, `toPickingY` without it; `getViewTransform` is for tools and tests; `CameraFollow.setTarget(x, y)` follows a point given at each step, without a lookup.

2026-12-23, follow-up of the review ([ADR-0482](../decisions/0482-one-public-class-of-argument-checks.md)): the argument checks of `camera` are those of `Checks` of `core`, the package-private `CameraMath` keeping the interpolation; the refusals are the same, their messages have the form `Zoom duration must be finite and not negative: -0.5`.

2026-12-23, follow-up of the review ([ADR-0484](../decisions/0484-one-reader-of-the-camera-per-frame-and-the-parts-of-camera.md), owner answer to `OQ-288`): **a camera is read in one way.** The code that draws keeps a `new CameraView()`, calls `view.sample(camera, alpha)` once per frame, then reads the scale, the offsets, the area, the pixel rectangle and the conversions without an `alpha`; `toPickingX` and `toPickingY` ignore the shake. A read before the first sample is an `IllegalStateException`, and `sample` refuses a view that overflows `double`, the previous values kept. The zoom, the bounds and the shake are objects of the camera, `CameraZoom`, `CameraBounds` and `CameraShake`, as the follow is. Nothing allocates. Tests: `CameraViewTest`, `CameraTest.testParts`, `CameraAllocationTest`; examples `CameraExample`, `CameraZoomExample`, `CameraShakeExample`, `CameraBoundsExample`. Editor impact: none for a file; the views of the editor read the camera through the same reader.

## Lifecycle and concurrency

State changes in the update phase only (`REQ-LOOP-003`); rendering reads (`REQ-LOOP-006`). No singleton. Runtime thread only.

## Units and Android/DEX compatibility

Meters, seconds, Hz, dimensionless zoom; `double` everywhere, `float` only when writing commands. Pure math, no reflection, no `java.awt`, no `java.util.Random`.

## Dependencies

`core` only. The adapter implementing the lookup over a `World` is `WorldFollowLookup` of `composition` (ADR-0150).

## Tests

Unit tests with a controllable clock and a fixed seed: view rectangle and transform at several zoom and `alpha` values, zoom clamp and curves, translation, follow including a missing object, smoothing at several frame rates, bounds and dead zone, shake reference values, round-trip conversions with and without shake. Headless example required (`REQ-DOC-001`).

## Acceptance criteria

- [x] Requirements `REQ-CAM-001` to `REQ-CAM-010` verified.
- [x] Automated tests added and passing; complete Javadoc.
- [x] Example and `api-index.md` entry; no forbidden coupling; Android/DEX compatibility verified.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 170
phase: 3
modules: `camera`
requirements: REQ-CAM-*
batches: 6
done: 1 (2026-11-29, ADR-0091), 2 (2026-11-29, ADR-0092), 3 (2026-11-29, ADR-0093), 4 (2026-11-30, ADR-0094), 5 (2026-11-30, ADR-0095), 6 (2026-12-02, ADR-0156); the zoomed world view drawn from the camera, without a camera change (2026-12-10, ADR-0351)
remaining: none; rotation deferred (ADR-0029)
-->
