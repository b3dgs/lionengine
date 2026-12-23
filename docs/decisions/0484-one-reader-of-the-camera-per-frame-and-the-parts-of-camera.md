# ADR-0484 — One reader of the camera of a frame, sampled once, and the zoom, the bounds and the shake as parts of `Camera`

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of the question below) and agent (the details the batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-CAM-001`, `REQ-CAM-007`, `REQ-CAM-009`; kept: `REQ-CAM-002`, `REQ-CAM-006`, `REQ-CAM-008`, `REQ-CAM-010`, `REQ-DEPTH-001`, `REQ-EDIT-004`, `REQ-DEBUG-004`, `REQ-RT-006`
- Open questions resolved: `OQ-288` (option A)
- Supersedes / superseded by: supersedes [ADR-0156](0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md) decisions 5 to 7 (`Camera.getView()` and its reads with `alpha`, the records kept, no check of the overflow, the transform handed by `composition`) and [ADR-0461](0461-images-texts-and-scenery-drawn-through-one-shape.md) decision 13 (the conversions with the presentation factor, `getViewTransform` for tools); supersedes in part [ADR-0029](0029-camera-details-view-transform-follow-shake-zoom.md) decisions 2 and 5 (the immutable value per frame, the option `includeShake`), [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 4 (the name `ViewTransform`), [ADR-0091](0091-camera-view-rectangle-view-transform-translation-and-zoom-clamp.md) decisions 1 to 3, 5, 7 and 8 (the two records, the frame reads of `Camera`, the place of the zoom), [ADR-0149](0149-views-split-layouts-and-the-view-frame.md) decisions 1 and 3 (`ViewFrame.getTransform`, one record per view and frame), [ADR-0151](0151-world-scene-game-wiring-and-the-platformer-demonstrator.md) decision 8 (the same record in `WorldScene`), [ADR-0251](0251-two-and-a-half-d-batch-1-projection-signatures-and-details.md) decision 5 (which cameras `setCamera` refuses) and [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) decision 5 with [ADR-0377](0377-circles-and-rigid-bodies-in-the-debug-drawing.md) decision 2 (the type of the view they take); supersedes, for the names and their place only, [ADR-0093](0093-camera-zoom-animation.md) decisions 1, 2, 4, 6 and 7, [ADR-0094](0094-camera-shake.md) decisions 1, 6 and 8 and [ADR-0095](0095-camera-bounds-dead-zone-follow-offset-and-camera-follow.md) decisions 1 and 10. Every formula of these records holds: the interpolation, the center weighted by the zoom, the noise of the shake, the clamp

## Context

- The numbers of a frame were read in three ways: the records `ViewTransform` and `ViewRectangle`, one allocated per call; `CameraView`, primitives only; and `getPixelX`, `getPixelY` of `Camera`. Each call took an `alpha` that had to be the same one, which nothing checked, and interpolated again (finding GFX-4). `composition` still allocated one record per view and frame.
- The zoom, the bounds and the shake were 22 methods of `Camera` over classes that already existed inside the package, where the follow is an object of its own (finding GFX-21).
- Both touch the same callers, so they are done together.

## Decision

1. **`CameraView` is the one reader of a camera.** The code that draws creates one, keeps it, and calls `sample(camera, alpha)` once at the start of each frame. Every read is then of that instant, without an `alpha`, until the next sample: the scale, the offsets, the area in meters, the whole-pixel rectangle and the conversions. The records `ViewTransform` and `ViewRectangle`, `Camera.getView()` and the frame reads of `Camera` are removed, with no compatibility, since version 11 is not released.
2. **Drawing includes the shake, picking does not.** `toWorldX`, `toWorldY` give the point the frame shows; `toPickingX`, `toPickingY` ignore the shake, in place of the parameter `includeShake`.
3. **The render code still receives no `Camera`.** It receives a `CameraView` already sampled, reads it during the call and does not keep it.
4. **`Camera.getZoom()`, `getBounds()` and `getShake()` each give an object**, `CameraZoom`, `CameraBounds` and `CameraShake`, created with the camera and the same for its life, as `getFollow()` does. `Camera` keeps its frame, view width, position, `capture`, `update`, `snap`, `getPixelsPerMeter` and its four parts: 17 public methods instead of 42.
5. **`ViewFrame.getCameraView()` replaces `getTransform()`** in `composition`: each view has one reader, sampled by `View.render`. A frame of `View`, `Views` and `WorldScene` allocates nothing.
6. **The other callers take the reader**: `WorldDrawing.draw(commands, view, frameWidth, frameHeight, alpha)` of `debug`, `LiveEditor.update(input, view, seconds)` and `LiveEditor.render(commands, view, layer)` of `edit-live`. The game samples the reader before the call.
7. **`Projection.setCamera(Camera, alpha, z)` keeps its signature** ([ADR-0471](0471-shared-helpers-adopted-and-the-file-header-declared-once.md) decision 11, [ADR-0481](0481-a-saved-document-parameters-that-write-and-a-scene-of-a-whole-level.md) decision 13): it samples a reader of its own.

### What a game changes: the reader

`view` is a field of the caller, `private final CameraView view = new CameraView();`, read after one `view.sample(camera, alpha)` per frame.

| Before | Now |
|---|---|
| `camera.getView()` | `new CameraView()`, kept by the caller |
| `camera.getViewTransform(alpha)`, `getViewTransform(alpha, true)`, `getViewRectangle(alpha)` | `view.sample(camera, alpha)`, then the reads below |
| `transform.scale()`, `offsetX()`, `offsetY()` | `view.getScale()`, `getOffsetX()`, `getOffsetY()` |
| `transform.toScreenX(x)`, `toScreenY(y)`, `toWorldX(x)`, `toWorldY(y)` | the same names on `view` |
| `camera.getViewTransform(alpha, false).toWorldX(x)`, `toWorldY(y)` | `view.toPickingX(x)`, `toPickingY(y)` |
| `camera.getViewTransform(alpha, false).offsetX()`, `offsetY()` | `view.getPickingOffsetX()`, `getPickingOffsetY()` |
| `rectangle.x()`, `y()`, `width()`, `height()` | `view.getLeft()`, `getBottom()`, `getWidth()`, `getHeight()` |
| `camera.getPixelX(alpha)`, `getPixelY(alpha)` | `view.getPixelX()`, `getPixelY()` |
| any read or conversion of `CameraView` with an `alpha` | the same method without it |
| `frame.getTransform()` of a `ViewFrame` | `frame.getCameraView()` |
| a `ViewTransform` given to `WorldDrawing.draw`, `LiveEditor.update`, `LiveEditor.render` | the `CameraView` |
| `new ViewTransform(scale, offsetX, offsetY)`, a view without a camera | a camera that does not move, sampled once: `new Camera(width, height, width / scale)`, `setPosition((width / 2.0 - offsetX) / scale, (offsetY - height / 2.0) / scale)`, `view.sample(camera, 1.0)` |
| `new ViewRectangle(...)` | none |

### What a game changes: the parts of `Camera`

| Before | Now |
|---|---|
| `camera.getZoom()`, a `double` | `camera.getZoom().getValue()` |
| `setZoom(zoom)` | `getZoom().set(zoom)` |
| `zoomTo(...)`, its three forms | `getZoom().animate(...)`, the same arguments |
| `isZooming()`, `getZoomTarget()` | `getZoom().isRunning()`, `getTarget()` |
| `setZoomRange(min, max)`, `getZoomMin()`, `getZoomMax()` | `getZoom().setRange(min, max)`, `getMin()`, `getMax()` |
| `setBounds(minX, minY, maxX, maxY)`, `clearBounds()`, `hasBounds()` | `getBounds().set(minX, minY, maxX, maxY)`, `clear()`, `isSet()` |
| `getBoundsMinX()`, `getBoundsMinY()`, `getBoundsMaxX()`, `getBoundsMaxY()` | `getBounds().getMinX()`, `getMinY()`, `getMaxX()`, `getMaxY()` |
| `shake(amplitude, frequency, duration)`, `isShaking()`, `getShakeAmplitude()` | `getShake().start(amplitude, frequency, duration)`, `isRunning()`, `getAmplitude()` |
| `reseed(seed)`, `getShakeSeed()` | `getShake().reseed(seed)`, `getSeed()` |
| `Camera.DEFAULT_ZOOM`, `DEFAULT_ZOOM_MIN`, `DEFAULT_ZOOM_MAX`, `DEFAULT_ZOOM_CURVE` | `CameraZoom.DEFAULT_VALUE`, `DEFAULT_MIN`, `DEFAULT_MAX`, `DEFAULT_CURVE`, the same values |
| `Camera.DEFAULT_SHAKE_SEED` | `CameraShake.DEFAULT_SEED`, the same value |

## Details chosen by the batch

- `CameraView` is reshaped rather than joined by a new type, and the caller creates it: the camera does not keep one, which the update phase (picking) and the rendering would sample at two different `alpha`.
- A read before the first sample throws an `IllegalStateException` (`Camera view not sampled`), rather than giving neutral values that would draw a wrong frame without an error.
- `sample` refuses with an `IllegalArgumentException` a `null` camera, an `alpha` outside `[0, 1]` and a view that overflows `double` (its scale, its size, its offsets or its edges), and keeps the values of the previous sample. The reads of ADR-0156 gave infinity or NaN there. A finite view beyond the `int` range still saturates `getPixelX` and `getPixelY`.
- `Projection.setCamera` refuses such a view too, where it accepted a camera whose center and scale only were finite.
- No setter takes raw numbers: a view without a camera uses a camera that does not move (`StillView` of the examples).
- The name `getCameraView()` on `ViewFrame`: `getView()` would name the `View` that owns the frame.
- `WorldDrawing.draw` keeps its frame size and its `alpha`, which interpolates the bodies.
- The names of the parts: `getValue`, `set`, `animate`, `setRange`, `getTarget`, `start`, `isRunning`, `getAmplitude`, `getSeed`, `isSet`, `clear`; `reseed` and the picking names are kept. The default values moved to the parts, as those of `CameraFollow`.
- The in-game editor still picks with the shake included, as before (`toWorldX`, `toWorldY`).

## Options considered

- **Keep the present shape, the records for tools and tests** (`OQ-288`, B). Not chosen: three ways to read the same numbers, and one `alpha` to repeat at each call.
- **A new type beside `CameraView`.** Rejected: one type more for the same role.
- **The reader in `ViewFrame` only.** Rejected: a game without `composition` needs it too.
- **One reader kept by the camera.** Rejected for the reason given above.

## Consequences

- **Positive consequences:** one way to read a camera, one `alpha` per frame; a frame of `composition`, and a frame of Fox Hop, allocate nothing; `Camera` reads as its concepts.
- **Costs / constraints:**
  - every game that reads a camera changes its calls, by the two tables above;
  - the reader changes at each sample: code that kept a `ViewTransform` from a frame to another keeps the numbers instead;
  - a reader that was never sampled, and a view that overflows, are errors at run time.
- **Impact on modules and APIs:** `camera` (`CameraZoom` new; `CameraBounds`, `CameraShake` public; `ViewTransform`, `ViewRectangle` removed), `composition`, `debug`, `edit-live`, and the callers in `editor`, the examples and the showcase. No dependency changes.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `CameraViewTest` rewritten, with the cases of `ViewTransformTest` and `ViewRectangleTest`, removed; `CameraTest.testParts` new; `CameraAllocationTest` samples and reads in its loops; the allocation tests of `composition` (`ViewsTest`, `WorldSceneTest`, `WorldSceneLevelTest`) and `RasterTest` of the showcase no longer allow the bytes of a record;
  - examples `CameraExample`, `CameraZoomExample`, `CameraShakeExample`, `CameraBoundsExample`, `ZoomedViewExample`, `DepthCameraExample`;
  - Android: `double` and `int` arithmetic, no new JDK API; the device tests `CameraTest` and `DebugTest` follow the new calls.

## Validation

The option is decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. `mvn verify` passed on the batch.

- Not done: the overload of `ParticleEmitter.render` that takes the reader, asked by the finding GFX-19. `graphics` no longer depends on `camera` ([ADR-0483](0483-the-scenery-of-a-level-in-a-module-of-its-own.md) decision 2), so it cannot name the type: a game passes `view.getScale()`, `getOffsetX()` and `getOffsetY()`.
- Not checked: the device tests on an emulator (their classes were compiled and run on the JVM), a game on a screen, Sonar.
