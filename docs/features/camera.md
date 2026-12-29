# Camera

A headless camera that says which part of the world a frame shows: position, zoom, rotation, follow of an object or a point, framing of several points, bounds and shake, and the conversions between meters and pixels of the logical frame.

- State: Available
- Modules: `camera`
- Requirements: `REQ-CAM-001` to `REQ-CAM-012`
- Decision records (the reasons, opened by number): ADR-0010, ADR-0013, ADR-0014, ADR-0029, ADR-0034, ADR-0091, ADR-0092, ADR-0093, ADR-0094, ADR-0095, ADR-0150, ADR-0194, ADR-0351, ADR-0461, ADR-0482, ADR-0484, ADR-0502, ADR-0557

## What it does

- Shows a width of the world given in meters, and turns meters (Y up) into pixels of the logical frame (Y down) and back.
- Moves by an absolute or a relative translation, smooth between two update steps, or cuts to a new place without a sweep.
- Zooms at once or over a duration with an easing curve, on the center or on a point of the world that keeps its place on the screen.
- Turns the view by any angle, at once, step by step with a vehicle, or over a duration with an easing curve.
- Follows an object by its ID, or a point the game gives, rigidly or smoothed, with a dead zone and an offset.
- Frames several points: centers on them, zooms out when they go apart and back in when they come close, for a versus game, several players on one screen or a boss.
- Stays inside the bounds of a level, and shakes what the frames show without moving.

## Rules

Units: meters, seconds, Hz; the zoom is a dimensionless multiplier. Every value is a `double`; `float` appears only when a value is written in a render command (ADR-0014).

### Scale and position

- `new Camera(frameWidth, frameHeight, viewWidth)`: the logical frame in pixels, each side at least `1`, and the width of the view in meters at zoom `1`, positive and finite.
- `getPixelsPerMeter()` is `frameWidth / viewWidth * zoom`. For pixel art, one tile is one meter and the pixels per meter equal the tile size (ADR-0014).
- The position is the center of the view and the pivot of the zoom; a new camera is at `(0, 0)`, at zoom `1`.
- `setPosition` is absolute, `translate` relative. A position that is not finite, given or reached, is refused.

### A step and a frame

- Order of a step: `Camera.capture()`, the update of the world (its systems, then its flush), then `Camera.update(stepSeconds)`, the step positive and finite. `update` runs the rotation animation, the follow or the framing, the zoom animation, the clamp to the bounds, then the shake.
- `capture()` keeps the position, the zoom, the rotation and the shake offset as those of the step start. A frame shows `previous + (current - previous) * alpha`.
- While the zoom changes, the center shown is weighted by the zoom, `lerp(center * zoom) / lerp(zoom)`: every point of the world moves in a straight line on the screen, and an anchor keeps its pixel in every frame (ADR-0093).
- A teleport that must not sweep calls `capture()` again after the move.
- The frame size (`setFrameSize`), the view width (`setViewWidth`), an immediate zoom, an immediate rotation and a new zoom range are not interpolated: the next frame shows them whole.

### Reading a frame

- The code that draws keeps a `CameraView` and calls `sample(camera, alpha)` once at the start of each frame. Every value it gives is of that instant until the next sample, whatever happens to the camera (ADR-0484). Code that receives a reader reads it during the call and does not keep it.
- Code that draws receives the reader or its pixel rectangle, never the camera (`REQ-CAM-009`). Code that picks in the update phase samples a reader of its own, with `alpha` `1` for the current state.
- World to screen: `screenX = worldX * scale + offsetX`, `screenY = offsetY - worldY * scale`, with `offsetX = frameWidth / 2 - centerX * scale` and `offsetY = frameHeight / 2 + centerY * scale`. Screen to world is the inverse. These are the places of drawing: the conversions of one coordinate give them, before the [rotation](#rotation).
- The offsets, the area shown (`getLeft`, `getBottom`, `getWidth`, `getHeight`, in meters), the pixel rectangle, `toScreenX/Y` and `toWorldX/Y` include the shake. `getPickingOffsetX/Y` and `toPickingX/Y`, for a pointer, ignore it, so that the aim does not jitter.
- `getWidth()` is the width the frame shows, zoom included; `Camera.getViewWidth()` is the width at zoom `1`.
- `toScreenX/Y(worldX, worldY)`, `toWorldX/Y(screenX, screenY)` and `toPickingX/Y(screenX, screenY)`, of two coordinates, include the rotation: where the frame shows a point, for a marker drawn over the view, and what is under a pointer. Without rotation they give the same values as those of one coordinate, bit for bit.
- The area shown (`getLeft`, `getBottom`, `getWidth`, `getHeight`) is the upright box that holds the turned frame.
- The pixel rectangle of `TileMap.render` is `getPixelX()`, `getPixelY()` and the frame size: the left and bottom edges of the view in pixels from the world origin, at the scale of the frame, rounded down and saturated to `int`. It fits a map at the world origin whose tiles are drawn at the scale of the camera.
- A read before the first sample is an `IllegalStateException`, `Camera view not sampled`. `sample` refuses a `null` camera, an `alpha` outside `[0, 1]` and a view that overflows `double`, and keeps the previous values.

### Zoom

- Default `1`, range `[0.25, 4]` by default (`CameraZoom.DEFAULT_MIN`, `DEFAULT_MAX`); a zoom asked outside the range is clamped to it.
- `set(zoom)` applies at once, on the center, and stops a running animation.
- `animate(target, durationSeconds)`, with a curve and an anchor as options: the zoom is `start + (target - start) * curve(elapsed / duration)`, advanced by `Camera.update`, and exactly the target on the step where the elapsed time reaches the duration, with one nanosecond of margin. The end comes at the same time at any number of steps per second.
- The curve is an `Easing` of `core`, `SMOOTHSTEP` by default (`CameraZoom.DEFAULT_CURVE`). `BACK_OUT` and `BOUNCE_OUT`, which leave the range of their ends (`Easing.isMonotone()`), are refused (ADR-0194).
- The target is clamped at the request. A new request replaces the running one from the current zoom. A duration of `0` applies at once.
- `setRange(lowest, highest)` clamps the current zoom; a running animation goes on from the clamped zoom to its clamped target over the remaining time.
- With an anchor, a step from zoom `z` to `z'` moves the center to `anchor + (center - anchor) * z / z'`. The anchor is ignored at each step where the camera follows something or frames points. It drifts where the bounds push the center. A request of duration `0` with an anchor also moves the center of the step start.
- `isRunning()` is true until the step that reaches the target; `getTarget()` is the zoom itself when nothing runs.

### Rotation

- `camera.getRotation()`: an angle in degrees, counter-clockwise, `0` by default, finite. The camera itself turns, as a head that tilts, so the world turns the other way on the screen: at `90`, what is at the right of the center is shown under it. A camera turned to the heading of a vehicle keeps the vehicle pointing to the top.
- The angle is kept as given, never brought back in one turn. `CameraView.getRotation()` is in `[0, 360)`.
- `set(degrees)` is shown whole from the next frame. `turn(degrees)` adds an angle in the step and `turnTo(degrees)` turns to a direction by the shorter way; the frames interpolate both in a straight line from the angle of the step start.
- `animate(target, durationSeconds)`, with a curve as option (`CameraRotation.DEFAULT_CURVE`, `SMOOTHSTEP`, any `Easing` accepted), has the timing of the zoom animation. The target is taken as given: `270` from `0` makes three quarters of a turn; `getNearest(degrees)` gives the angle of a direction by the shorter way. A duration of `0` is `set`. Each request replaces the running animation.
- The pivot is the center of the view, the shake included. The position, the zoom and the pixels per meter do not change.
- The camera turns nothing itself: the viewport takes the angle, `commands.setViewport(viewport, view.getRotation())`, and the renderers turn what is drawn under it ([`platform-and-rendering.md`](platform-and-rendering.md)). The `Views` of [`composition.md`](composition.md) do it. The code that draws places everything as without rotation.
- The corners of a turned frame show the world beside the rectangle of the frame. `getMarginX()` and `getMarginY()` are the whole pixels to cover on each side, `0` without rotation: `TileMap`, `TileMapChunks`, `ParallaxLayer` and `Background` take them after the size of the frame. Code that leaves out what is outside the view compares with the area shown, or adds the margins.
- The dead zone turns with the view: its width and its height are along the sides of the frame. The framing looks for the zoom that shows its box in the turned view. The bounds hold the box of the turned view, so that no corner shows the outside of the level.
- Not turned: the planes and floors in perspective, an entry drawn through a line table, the effects by line and the line scrolls, which work by lines of the frame.

### Follow

- `camera.getFollow().setLookup(lookup)` once, then `start(key)` to follow the object of this key, the ECS object ID, or to switch to it. The key `0` (`CameraFollow.NO_TARGET`) is refused with an `IllegalArgumentException`, a start without a lookup with an `IllegalStateException`. A new lookup set during a follow is used from the next sample, with the same key.
- `setTarget(x, y)` follows a point without a lookup: the game calls it at each step while the point moves. The last call of `start`, `setTarget` and `stop` decides what is followed.
- `FollowLookup.locate(key, position)` writes the center of the object, in meters, at the indexes `0` and `1` of the array of the camera and returns `true`; for an absent object it returns `false`, writes nothing and never throws. A position written that is not finite is an `IllegalStateException`.
- The target is sampled in `Camera.update`. An absent object stops the follow and the camera keeps its position, without an exception; the object coming back does not start it again.
- The point followed is the target plus the offset (`setOffset(x, y)` in meters, finite, default `0`).
- Dead zone: `setDeadZone(width, height)`, fractions of the view in `[0, 1]`, default `0`, sized on the view at the start of the step. The camera stays still while the point is inside; when the point leaves, the desired center is the one that brings it back to the edge of the zone.
- Smoothing: each step moves the center by `(desired - center) * (1 - exp(-step / timeConstant))`, computed with `StrictMath.expm1`, so the same bits on every platform and the same motion at any number of steps per second. `setTimeConstant(seconds)` is zero or positive; the default `0` is rigid. A switch of target glides from the current center.
- `Camera.snap()` samples the target, puts the center on the point followed without a sweep, ignoring the dead zone, clamped to the bounds. It does not capture the zoom, so an animated zoom stays smooth. An absent target stops the follow; without a follow, it does nothing.
- `setSnapDistance(meters)`, positive, infinite by default (off): a point strictly farther from the center than this distance is snapped to instead of smoothed.

### Framing

- `camera.getFraming().start()` once; then, at each step before `Camera.update`, `clear()` and `add(x, y)` for each point to keep in view, in meters, finite. The framing keeps the box of the points added since the last `clear()`, so their number has no limit and one step costs the same for any number. `add` and `clear` work whether the framing runs or not.
- One point alone is allowed: a box without size, followed at the highest zoom its margin allows. Without point (`isEmpty()`), the framing keeps running and the camera keeps its position and its zoom.
- The desired center is the center of the box plus the offset (`setOffset(x, y)` in meters, finite, default `0`).
- The margin (`setMargin(x, y)`, meters of the world added on each side of the box, zero or positive, default `0`) holds the size of the objects around their points and the room left beside them. It takes fewer pixels when the view is larger.
- The desired zoom is the largest one at which the view on the desired center shows the box and its margin on both axes: the lowest of `viewWidth / (boxWidth + 2 * (marginX + |offsetX|))` and the same with the heights, the view being the one at zoom `1`. It is then raised to the zoom at which the view is no larger than the bounds, when bounds are set; then clamped to the range of the framing; then to the range of the camera, which wins.
- The range (`setZoomRange(lowest, highest)`) is `[0.25, 1]` by default (`CameraFraming.DEFAULT_MIN_ZOOM`, `DEFAULT_MAX_ZOOM`): never closer than the view width of the camera. At the lowest zoom, points farther apart leave the view, which stays centered on them. A new range applies from the next step, smoothed.
- Smoothing: the law of the follow, on the center (`setCenterTimeConstant(seconds)`) and on the zoom (`setZoomTimeConstant(seconds)`), each zero or positive; the default `0` is rigid. Still points give the same curve at any number of steps per second. A smoothed view is late on points that move away: the margin gives them room.
- The follow and the framing never run together, and the last one started wins: `start()` of the framing stops the follow; `CameraFollow.start` and `setTarget`, at each call, stop the framing. A `stop()` stops its own part only and starts nothing again. A `start()` while the framing runs does nothing.
- The start stops a running zoom animation at its current zoom. A zoom request made while the framing runs applies: `animate` plays to its end while the framing moves the center, then the framing takes the zoom back from there, smoothed; `set`, or a duration of `0`, gives the zoom the framing goes on from at the next step. `CameraZoom.isRunning()` and `getTarget()` tell of the animation only.
- `Camera.snap()` puts the center and the zoom on the desired ones without a sweep, clamped to the bounds; a running animation keeps the zoom. Without point, it does nothing.
- With bounds, the center is clamped after the framing, as after the follow: the points whose margins are inside the bounds stay in the view. Bounds smaller than the view at the highest zoom keep the highest zoom, the view centered on them. Both axes count: bounds as low as the view at zoom `1` keep the camera from zooming out, so a game gives them the height of the view at the lowest zoom.
- `capture()` and the shake are as for a follow: the frames interpolate the center and the zoom of the framing, and the shake never moves them.
- A `Projection` set from the camera at each frame follows the framing with its zoom: as a lens with `setCamera(camera, alpha, z)`, as a distance with `setCameraDolly(camera, alpha, z)`, the far layers then hardly changing ([`two-and-a-half-d.md`](two-and-a-half-d.md)).

### Bounds

- `camera.getBounds().set(left, bottom, right, top)` in meters, finite, each low edge at most its high edge; none by default. `clear()` removes them, and the getters are then infinite.
- `Camera.update` clamps the center so that the view stays inside, following, framing or not, at the zoom the step reached. On an axis where the view is at least as large as the bounds, it is centered on them.
- `setPosition`, `translate` and a change of the view size are exact until the next `update`.
- The clamp comes before the shake: a shake may show a little outside the bounds, the position stays the clamped one.

### Shake

- `camera.getShake().start(amplitudeMeters, frequencyHz, durationSeconds)`, each positive and finite. The offset is drawn only: `getX()`, `getY()` and `getPixelsPerMeter()` never change.
- Per axis, the offset is `amplitude * noise * (1 - elapsed / duration)`. It is exactly `0` from the step where the elapsed time reaches the duration, with one nanosecond of margin.
- The strongest shake wins: a shake asked while another runs replaces it when its amplitude is at least the current, decayed one (`getAmplitude()`), else it is ignored. Shakes never add up.
- The noise is bit-exact on every platform (ADR-0034). Lattice value of an axis (`0` horizontal, `1` vertical): `fmix32(seed + axis * 0x632BE5AB + index * 0x9E3779B9) >> 8`, with the MurmurHash3 finalizer. Coordinate: `(long) (steps * step * frequency * 65536)`, from the steps elapsed since the start. Between two lattice values `a` and `b`, at the 16-bit fraction `f`: `a + ((b - a) * w >> 16)` with the smoothstep weight `w = f * f * (3 * 65536 - 2 * f) >> 32`. A noise value is worth `value * 2^-23`.
- Seed per camera, `0x4C494F4E` by default (`CameraShake.DEFAULT_SEED`). `reseed(value)` applies from the next shake; a running shake keeps its seed.

### Refusals

A refused call changes nothing and throws an `IllegalArgumentException`, but the three `IllegalStateException` named above. An `update` that fails in one part keeps what the parts before it did. The usual checks are those of `Checks` of `core`: `Zoom must be finite and positive: 0.0`, `Zoom duration must be finite and not negative: -0.5`, `Frame size must be positive: 0 x 240`, `Alpha must be in [0, 1]: 1.5` (ADR-0482). The messages of the camera itself:

| Refusal | Message |
|---|---|
| zoom range | `Zoom range not positive, finite and ordered: <lowest>, <highest>` |
| zoom range of the framing | `Framing zoom range not positive, finite and ordered: <lowest>, <highest>` |
| curve | `Zoom curve leaves the range of its endpoints: <curve>` |
| key `0` | `Follow key invalid: 0` |
| no lookup | `No follow lookup set` |
| position written by a lookup | `Follow target not finite: <x>, <y>` |
| snap distance | `Snap distance not positive: <meters>` |
| dead zone | `Dead zone outside [0, 1]: <width>, <height>` |
| rotation, given or reached | `Rotation must be finite: <degrees>` |
| bounds | `Camera bounds not finite and ordered: <left>, <bottom>, <right>, <top>` |

### Zoomed pixel-art world

A game that draws its world in the pixels of its map draws it zoomed under a `Viewport` with a zoom, then its heads-up display at its own size after `resetViewport()` (ADR-0351, [`platform-and-rendering.md`](platform-and-rendering.md)). With `ppm` the pixels per meter at zoom `1` and `view` the reader of the frame:

- render zoom: `view.getScale() / ppm`;
- scroll, a whole map pixel at the top-left corner: `left = floor(view.getLeft() * ppm)`, `top = floor((view.getBottom() + view.getHeight()) * ppm)`; it moves by steps of `zoom` frame pixels;
- the map is drawn for `ceil(frame / zoom)` map pixels from that corner, and the sprites are placed in map pixels from it;
- a pointer at the frame pixel `(fx, fy)`, in a viewport at `(x, y)`, is at `((fx - x) / zoom + left) / ppm` and `(top - (fy - y) / zoom) / ppm` meters.

The keys, the wheel or the pinch that zoom are the choice of the game.

## API

Module `camera`; signatures: [`lionengine-camera.txt`](../agent-pack/api/lionengine-camera.txt).

| Type | Role | Example |
|---|---|---|
| `Camera` | position, size of the view, order of a step | `CameraExample` |
| `CameraView` | reader of one frame: scale, offsets, area, conversions | `CameraExample` |
| `CameraZoom` (`getZoom()`) | zoom, range, animation | `CameraZoomExample`, `ZoomedViewExample`, `PinchZoomExample` |
| `CameraRotation` (`getRotation()`) | rotation, animation, nearest angle | `TurnedViewExample` |
| `CameraFollow` (`getFollow()`), `FollowLookup` | follow of an object or a point | `CameraFollowExample` |
| `CameraFraming` (`getFraming()`) | center and zoom that keep several points in view | `CameraFramingExample` |
| `CameraBounds` (`getBounds()`) | bounds of the view | `CameraBoundsExample` |
| `CameraShake` (`getShake()`) | shake | `CameraShakeExample` |

In the showcase, Crimson Fell frames its two soldiers. Windfall Ridge frames the cart that plays and where it aims, then the shots, then what was hit, and shows the whole ridge on a key. The view of Star Moth is knocked to one side by a hit and turns with the last one, its display drawn straight over it.

The adapter of `FollowLookup` over a `World` is `WorldFollowLookup` of `composition` (ADR-0150). `Projection`, the perspective of the depth, is in [`two-and-a-half-d.md`](two-and-a-half-d.md).

## Lifecycle and threads

- The state changes in the update phase only (`REQ-LOOP-003`); rendering reads (`REQ-LOOP-006`). Runtime thread only.
- No singleton: a game creates as many cameras as it has views; split screen and picture in picture are the `Views` of [`composition.md`](composition.md).
- The zoom, rotation, follow, framing, bounds and shake objects are created with the camera and never replaced.
- Nothing allocates per step or per frame, but the message of a refusal.
- `camera` depends on `core` only.

## Platforms

Pure arithmetic, the same on the desktop and on Android; no `java.awt`, no reflection, no `java.util.Random`.

## Editor impact

None: the camera has no data file and no parameter schema. The views of the editor read a camera with the same `CameraView` as a game.

## Tests

- `CameraTest`, `CameraViewTest`, `CameraZoomTest`, `CameraFollowTest`, `CameraDeadZoneTest`, `CameraFramingTest`, `CameraBoundsTest` and `CameraShakeTest`: the rules above, with reference values bit for bit for the shake, and the smoothing, the framing, the zoom and the shake at 30, 60 and 120 steps per second.
- `CameraRotationTest`: the angle set, turned and animated, the nearest angle, the conversions, the area and the margins at several angles, the bounds, the dead zone and the framing of a turned view.
- `CameraAllocationTest`: less than 1 KiB allocated over 10,000 steps and frames, for each part.
- `FakeFollowLookup`, in the test JAR of `camera`, for the tests of a game or a module.
- One test per example, `CameraExampleTest` and the others, in `examples`.
- On an Android device or emulator: `CameraTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- The rotation is not smoothed by a time constant: a game that wants a late camera turns it by a part of the way at each step.
- A `Projection` ignores the rotation: a scene in depth does not turn.
- Parallax is not in this module: the layers of `scenery` do it.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 170
-->
