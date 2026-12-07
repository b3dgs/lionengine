# ADR-0251 — 2.5D depth batch 1: projection signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) decisions 1, 2, 3, 4, 14, 16 and 17; reviewed in its pull request
- Related requirements: `REQ-DEPTH-001`
- Open questions resolved: none (opens `OQ-239`)
- Supersedes / superseded by: none

## Context

Batch 1 of [`../features/two-and-a-half-d.md`](../features/two-and-a-half-d.md) implements the projection of ADR-0250: the one law that gives a world point with a depth its place and its scale on screen. The ADR fixes the law, the defaults and the behavior of a point that is not visible, and leaves the Java signatures and the details below to this batch. Nothing was left open by the documents; the points below are the choices a signature forces, each taken within the ADR.

## Decision

1. **The class.** `public final class Projection` in `com.b3dgs.lionengine.camera`, created with `Projection(int frameWidth, int frameHeight, double viewWidth)`, the arguments and the refusals of `Camera` (a frame size below `1`, a view width that is not positive and finite). It also refuses a view width so small that the pixels per unit are not finite, or so large that the default far limit is not (below `frameWidth / Double.MAX_VALUE` or above `Double.MAX_VALUE / 64`, about `1e-306` and `1e306` meters): every value a new projection holds is then a positive finite number. The frame size, the view width and the pixels per unit (`getFrameWidth`, `getFrameHeight`, `getViewWidth`, `getPixelsPerUnit`) never change: a game whose frame changes creates another projection.
2. **One mutable instance, read as primitives.** The projection is a holder the game keeps for the life of a scene and that several layers share, not a value created per frame: a record per frame is what `CameraView` was added to avoid on Android ([ADR-0156](0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md)). Each read returns one `double` or `boolean`; the screen position is two reads, `toScreenX(x, z)` and `toScreenY(y, z)`, with no output array and no point object. No `equals`, `hashCode` or `toString` beyond those of `Object`.
3. **The defaults as constants.** `DEFAULT_ZOOM` (`1.0`), `DEFAULT_NEAR_RATIO` (`0.0625`, the part of the view width that is the near limit) and `DEFAULT_FAR_RATIO` (`64.0`, the number of view widths that is the far limit), the values of ADR-0250 decision 14. The reference depth of a new projection is its view width and its vanishing point `(frameWidth * 0.5, frameHeight * 0.5)`: for an odd frame size the vanishing point lies between two pixels.
4. **The settings.** `setReferenceDepth(double depth)` (positive, finite), `setRange(double near, double far)` (the near limit positive and finite, the far limit finite and above it; both in one call so that no order of two calls is ever refused), `setVanishingPoint(double x, double y)` (finite), `setZoom(double zoom)` (positive, finite), each with its getters (`getReferenceDepth`, `getNear`, `getFar`, `getVanishingX`, `getVanishingY`, `getZoom`). The zoom has no range of its own: the 2D camera clamps its zoom ([ADR-0029](0029-camera-details-view-transform-follow-shake-zoom.md) decision 6), the projection takes the value it is given. The limits are distances: they move neither with the reference depth nor with the zoom.
5. **The camera of the projection.** `setCamera(double x, double y, double z)`, any finite position, with `getCameraX`, `getCameraY` and `getCameraZ`. `setCamera(Camera camera, double alpha, double z)` reads, during the call only, the center of the view of the camera interpolated with `alpha` with its shake, and the scale of its view, through the package-private reads `CameraView` uses; it sets the position and **replaces the zoom** by that scale divided by the pixels per unit of the projection (a game that wants another zoom on top calls `setZoom` after it). It does not move the vanishing point and does not need the frame of the camera to be the frame of the projection: the plane at the reference depth lines up with the view transform of the camera when the vanishing point is the center of the frame of the camera, which the default gives when both have the same frame. It refuses a `null` camera, an `alpha` outside `[0, 1]`, a depth that is not finite, and a camera whose center is not finite or whose scale gives a zoom that is not positive and finite. The shake is included, as ADR-0250 decision 4 states, so a screen position converted back after that call moves with the shake, where the 2D camera gives picking a transform without it (`REQ-CAM-007`): a game that picks during a shake sets the camera of the projection by its coordinates from the center of the view without the shake. Whether the projection should take the camera without its shake itself is `OQ-239`, opened by this batch and left to the owner; the assumption is no new API.
6. **The reads.** `getDistance(double z)` (`z - cameraZ`, negative behind the camera), `isVisible(double z)` (`near < d <= far`), `getScale(double z)` (`0` when not visible), `getScaleAtDistance(double distance)` (the scale at a distance whatever the limits, for what stays at a constant distance; a distance that is not positive, or not a number, is refused; an infinite one gives `0`), `toScreenX(double x, double z)`, `toScreenY(double y, double z)`, and the inverse `toWorldX(double screenX, double z)` and `toWorldY(double screenY, double z)`, refused with an `IllegalArgumentException` when the depth is not visible (ADR-0250 decision 17).
7. **Values that are not finite.** The reads check nothing else. A depth that is not a number is not visible. A point that is not visible has a scale of `0` and is placed exactly on the vanishing point whatever its other coordinates, a value that is not a number included, so that no caller meets an undefined position for something it will not draw. For a visible point, a coordinate that is not finite, or an intermediate value beyond the range of `double`, gives a result that is infinite or not a number: nothing is clamped and nothing is refused, as for the primitive reads of `CameraView`.
8. **One order of evaluation.** The scale is `zoom * referenceDepth / d` (the product, then the division) and a screen position `vanishing + ((x - camera) * scale) * pixelsPerUnit`, in that order, in `double`, with no fused operation and no `Math` call: the same bits on the JVM and on Android (the four operations of `double` are exactly specified), exact results for dyadic values (a pixel-art scene with a view width that divides its frame). The depth layer, the parallax by depth and the feed of the later batches take their numbers from these methods and do not write the law again.
9. **Example and test support.** `ProjectionExample`, in the new package `depth` of `lionengine-examples`: a row of pillars at two camera positions, the size of a pillar on screen, a tap converted back and a pillar hidden at the near limit, headless. The module `camera` takes the test JAR of `core` in test scope for `AllocationMeasure`, as `physics` does; its row of [`../architecture/modules.md`](../architecture/modules.md) is unchanged (a test JAR of a module it already depends on).

## Options considered

### A value per frame, as `ViewTransform`

Rejected: one allocation per frame and per view on Android, which ADR-0156 removed from the 2D camera, and a second object for a game to pass around. The projection is set once per frame and read in place.

### One call returning both screen coordinates

Rejected: it needs an output array or a mutable point, an object more for the caller and a hidden contract on its content. Two primitive reads cost one more division per point (a few nanoseconds; the budget of batch 2 has room for them) and cannot be misused.

### An exception for a point that is not visible

Rejected by ADR-0250 decision 17 for the direct reads: a scene asks for the place of points that leave the visible range every frame. Only the inverse refuses, because no world point answers it.

### A zoom range, as the 2D camera has

Rejected: the camera already clamps its own zoom before the projection reads it, and a standalone projection (a title screen, a corridor) has no reason to refuse a zoom its game chose.

## Consequences

- Positive consequences: one small class gives the place and the scale of anything with a depth; a scene in depth lines up with the 2D camera by one call; nothing allocated; the same bits everywhere.
- Costs / constraints: two reads for a screen position, each with its division; the frame of a projection is fixed; `setCamera(camera, alpha, z)` replaces the zoom.
- Impact on modules and APIs: `camera` gains `Projection`; no new dependency (a test-scope test JAR of `core`); example `ProjectionExample` in the new package `com.b3dgs.lionengine.examples.depth`.
- Impact on tests and documentation (including Android/DEX compatibility): `ProjectionTest` (the law against values computed by hand, the convergence to the vanishing point, the scale doubled at half the distance, the rows and the floor at any camera height, the limits, the defaults, the inverse, huge and negative coordinates, every refusal changing nothing, the camera of a `Camera` with its shake and zoom, determinism), `ProjectionAllocationTest`, `ProjectionExampleTest`; `double` arithmetic, `Double.isFinite` and a `String` concatenation in the refusals only: nothing new for Android.

## Validation

Within ADR-0250; the signatures are reviewed in the pull request of the batch.
