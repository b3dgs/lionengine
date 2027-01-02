# 2.5D depth

Ordinary sprites and background layers placed in a world with a depth: one shared projection gives the place, the size, the order and the parallax of each, with the same picture on every renderer.

- State: Available
- Modules: `camera`, `scenery`, `traits`, `composition`
- Requirements: `REQ-DEPTH-001` to `REQ-DEPTH-006`
- Decision records (the reasons, opened by number): ADR-0010, ADR-0013, ADR-0014, ADR-0250, ADR-0251, ADR-0252, ADR-0253, ADR-0254, ADR-0271, ADR-0299, ADR-0302, ADR-0304, ADR-0461, ADR-0481, ADR-0483, ADR-0484, ADR-0505, ADR-0506, ADR-0507

## What it does

- Turns a point `(x, y, z)` of the world into a point of the screen and a scale, true perspective, and back.
- Follows the 2D camera of a game, its zoom as that of a lens or as a distance: the camera pulls back.
- Draws sprites far to near, each scaled by its distance, those that cannot be seen left out; a fade with the distance.
- Moves a background layer by its distance.
- Draws the ground under the sprites by the same perspective ([`perspective-floor.md`](perspective-floor.md), "The floor of a projection").
- Draws the objects of a world by their `Depth` trait, interpolated between two steps.

A corridor, objects that fly toward the player, a star field, a road with its roadside, a menu with depth. A scene (`pillar` is a `Sprite`, `mountains` a `ParallaxLayer`):

```java
Projection projection = new Projection(320, 180, 20.0);   // frame in pixels; 20 m wide at the reference depth
DepthLayer scene = new DepthLayer(projection, 256);       // capacity
scene.add(pillar, -3.0, 0.0, 20.0);                       // its bottom center stands on x, y, z
scene.add(pillar, 3.0, 0.0, 26.0);
DepthFloor ground = new DepthFloor(projection, slabs, 32.0);  // texels per meter

// each frame
projection.setCamera(0.0, 1.5, cameraZ);
mountains.render(commands, projection, 400.0);            // its distance, in meters
ground.render(commands);
scene.render(commands);
```

## Rules

Units: the world in meters, `double`, X to the right, Y up, Z away from the viewer; the screen in pixels of the logical frame, Y down; `float` only in a render command.

### The model

With the camera at `(cameraX, cameraY, cameraZ)`, the vanishing point `(vx, vy)`, `pixelsPerUnit = frameWidth / viewWidth` and the reference depth `zRef`, the depth at which a sprite has its authored size:

- distance `d = z - cameraZ`; a point is visible when `near < d <= far`;
- scale `s = zoom * zRef / d`;
- screen `x' = vx + (x - cameraX) * s * pixelsPerUnit`, `y' = vy - (y - cameraY) * s * pixelsPerUnit`; the world point of a screen point at a depth is the inverse.

So the lines parallel to Z meet at the vanishing point, half the distance doubles the size, and, with the vanishing point at the center, a point at the reference depth is where the 2D camera draws it.

### Projection

- `new Projection(frameWidth, frameHeight, viewWidth)`, as a `Camera`. A game that thinks in pixels gives its frame width as the view width.
- Defaults: camera at `(0, 0, 0)`; zoom `1`; reference depth equal to the view width (a field of view of about 53 degrees); near limit `viewWidth / 16`; far limit `viewWidth * 64`; vanishing point at the center of the frame.
- `setReferenceDepth`, `setRange(near, far)` with `0 < near < far`, `setZoom`, positive and finite; `setVanishingPoint`, which may lie outside the frame. The limits do not follow the reference depth.
- `setCamera(x, y, z)`, finite, or `setCamera(camera, alpha, z)`: the center of the view of a 2D camera at `alpha`, its shake included, and its zoom, as that of a lens: every scale is multiplied by it. The camera is read during the call only; one of another frame size, or whose view is not finite, is refused. The game sets it each frame.
- `setCameraDolly(camera, alpha, z)`: the same center, shake and refusals, but the zoom is a distance (ADR-0507). `z` is the depth of the camera at a zoom of `1`, where both calls do the same; the camera goes to `z + (zRef - zRef / zoom)` and the zoom of the projection is `1`:
  - the plane at the depth `z + zRef` is `zRef / zoom` away, drawn at the scale `zoom` and at the same place as with `setCamera`;
  - a point behind that plane, `D` away at a zoom of `1`, has the scale `zRef / (D + zRef / zoom - zRef)`: it changes less than the plane, all the less as it is far; a point before the plane changes more;
  - a zoom above `1` moves the camera forward, toward the plane and never beyond it;
  - the vanishing point, the reference depth and the limits do not change. The limits are distances from the camera: pulled back, it loses what passes the far limit; moved forward, what comes under the near limit. The plane is visible while `near < zRef / zoom <= far`, by default for a zoom from `1 / 64` to less than `16`;
  - a depth that is not finite is refused.
- `setCamera(x, y, z)` after either call keeps its zoom: a game gives the eye another height that way.
- `setFrame(width, height, viewWidth)` follows a frame that changes; the vanishing point stays at the center unless it was set.
- `getScale(z)` is `0` for a point that is not visible, `toScreenX` and `toScreenY` are then the vanishing point, and `toWorldX` and `toWorldY` are refused. `getScaleAtDistance(distance)` ignores the limits.
- A pointer read by `toWorldX` and `toWorldY` moves with the shake of the 2D camera: a game that picks in depth during a shake gives `setCamera(x, y, z)` the center without the shake (ADR-0271).
- A refusal is an `IllegalArgumentException` and changes nothing.

### Depth layer

- `new DepthLayer(projection, capacity)`; several layers may share a projection. When full, an `add` doubles the capacity.
- `add(sprite, x, y, z)` returns the handle of an object. `remove(handle)` frees it: it is refused until another object takes it. `clear()` removes all.
- Per object: its position; its sprite; a scale, `1`, a negative one mirroring; an anchor, fractions of the frame from its top-left corner, `(0.5, 1.0)`, the bottom center; a tint, none; an alpha, `1`; visible or not. The scale, the tint and the alpha multiply those of the sprite.
- The sprite is read when the layer is drawn: frame, scale, rotation, pivot, tint, alpha, normal map, palette per line ([`raster-effects.md`](raster-effects.md)). Several objects may share one; two that show different frames need two.
- `render(commands)` writes one command per object drawn, from the farthest to the nearest, in the order of addition at the same `z`, all at the layer of the depth layer (`setLayer`, `0`). The anchor of the scaled frame is at `(x', y')`; a rotated sprite turns about its own pivot from there.
- Not drawn: an object hidden, beyond a limit, empty, with a scale of zero, whose larger side is under the minimum size (`setMinimumSize`, `DepthLayer.DEFAULT_MINIMUM_SIZE`, `0.5` pixel), or wholly outside the frame (a rotated sprite by the circle about its pivot that holds it, so no visible pixel is lost). `getDrawn()` counts the commands of the last frame.
- `setScaleStep(step)` rounds the scale of the depth to a multiple of the step, never under one; `0`, the default, is continuous. The position stays exact. No image is resized.
- `setDepthCue(start, end, tint, alpha)` fades the objects with the distance: unchanged up to `start`, the tint and the alpha from `end`, linear between; `0 <= start < end`. `clearDepthCue()` removes it; none by default.

### Parallax layer by its distance

- `ParallaxLayer.render(commands, projection, distance)` moves the layer with the camera by the factor `f = zoom * zRef / distance` on both axes, the distance positive and finite. Its top-left corner is at `offsetX + (vx - frameWidth / 2) - cameraX * pixelsPerUnit * f + driftX` and `offsetY + (vy - frameHeight / 2) + cameraY * pixelsPerUnit * f - driftY`, rounded down to a whole pixel.
- It keeps its authored size, its repeats and its drift. The factors of `setFactor` and the bands are for the other `render`.
- A layer and a sprite at the same distance move together. The distance is from the camera and constant: a far background does not come nearer, and a camera that pulls back does not move it. A layer that stands at a world depth is drawn at `projection.getDistance(depth)` and moves as a sprite at that depth.

### Objects of a world

- `Depth`: the depth of the object, `0`; its previous depth, captured at the start of each step by `DepthCaptureSystem`; the anchor of its sprite, `(0.5, 0.5)`, since the position of a `Transformable` is its center. `place(z)` sets both depths. The game moves `z`: no system does.
- `new DepthObjects(world, transformables, depths, layer)` feeds one layer from one world. `attach(objectId, sprite)` returns the handle of the object in the layer, for its scale, tint and alpha; attaching the same object again changes its sprite and keeps the handle; `detach(objectId)` takes it out, never `remove` of the layer.
- `update(alpha)`, each frame before the layer is drawn, writes the interpolated position and the anchor of each attached object. An object that is no longer alive, or that lost one of the two traits, leaves the layer.
- An object may be attached as soon as it is created: it is hidden until the first update that finds it alive with both traits. An ID that names no object leaves at the first update.
- The feed is cleared before the layer. It registers nothing in the world.

### Renderers

- A depth layer writes ordinary commands with a scale: a pixel shows the texel that holds the inverse image of its center.
- `render-awt` and `render-opengl`, on the desktop and on Android, give the same pixels within 2 units per component, but for a pixel center that falls on a boundary of a texel or an edge of the sprite, where each may take either side. Such a tie is the same at every frame of a scene at rest.
- `render-awt` draws every command whose scale and rotation are finite with a pixel loop of its own, without Java2D and without allocation.

### Agreement with a perspective floor

- A floor at the height `floorY`, `h = cameraY - floorY` under the camera, shows on the row `r` pixels under the horizon `y = vy` its points at the distance `d = h * zoom * zRef * pixelsPerUnit / r`, at the scale `s = r / (h * pixelsPerUnit)`. An object whose anchor is at `floorY` stands on the row of its distance.
- `DepthFloor` draws that floor by itself, at every place of the camera. `PerspectiveLayer` has its own parameters: [`perspective-floor.md`](perspective-floor.md) gives those that agree with a projection.
- For a road drawn by a line scroll ([`raster-effects.md`](raster-effects.md)), the shift of the row is `(roadX(d) - cameraX) * s * pixelsPerUnit`.

## API

Signatures: [`lionengine-camera.txt`](../agent-pack/api/lionengine-camera.txt), [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt), [`lionengine-traits.txt`](../agent-pack/api/lionengine-traits.txt), [`lionengine-composition.txt`](../agent-pack/api/lionengine-composition.txt).

| Type | Module | Example |
|---|---|---|
| `Projection` | `camera` | `ProjectionExample`, `DepthCameraExample` (with the camera of a 2D game), `DepthDollyExample` (with a camera that pulls back) |
| `DepthLayer`, `ParallaxLayer` | `scenery` | `DepthSceneExample` |
| `DepthFloor` | `scenery` | `DepthFloorExample` |
| `Depth`, `DepthCaptureSystem` | `traits` | `DepthCorridorExample`, `DepthFlightExample` |
| `DepthObjects` | `composition` | the same two |

- The scene, the corridor and the flight have launchers for AWT and for LWJGL (`DepthSceneDesktop`, `DepthSceneLwjgl` and the others): [the scene](../images/example-depth-scene-desktop.png), the corridor [at its entrance](../images/example-depth-corridor-entrance-desktop.png), [halfway](../images/example-depth-corridor-desktop.png) and [at the door](../images/example-depth-corridor-door-desktop.png), [the flight](../images/example-depth-flight-desktop.png).
- A larger scene is the demo `Moonlit Colonnade` of the technical demos of the showcase (`demos.colonnade`), an endless walk between two rows of columns ([a frame](../images/showcase-moonlit-colonnade.png)). In the showcase too, Crimson Fell frames its two soldiers with `setCameraDolly`.

## Files and formats

In an object definition file, `lionengine:depth` has `z` (`0`), `anchorX` and `anchorY` (`0.5`).

## Lifecycle and threads

- Plain objects with nothing to close. A layer refers to sprites, whose images belong to who acquired them.
- Runtime thread only: the projection is set, the feed updated and the layers drawn in the render phase.
- Drawing, the setters and `DepthObjects.update` allocate nothing in steady state.
- No `Camera` reaches `scenery`, and `graphics` does not depend on `camera`; `traits` does not depend on `graphics`.

## Platforms

`double` and `int` arithmetic, the same results on the desktop and on Android. The pixels are drawn by the renderers.

## Editor impact

The parameters of `lionengine:depth` are in its schema, shown and checked in the panels of an object ([`object-editors.md`](object-editors.md)). A scene in depth is made by code: no other data file.

## Tests

- `ProjectionTest`, `ProjectionAllocationTest`: the formulas, the limits, the inverse, each refusal.
- `ProjectionDollyTest`: the zoom as a distance, against the lens and the 2D camera. `DepthDollyTest`: the feet of a sprite on the line of the floor at both ends of a zoom range, a background moving with a sprite.
- `DepthLayerTest`, `DepthLayerEdgeTest`, `DepthLayerSheetTest`, `DepthOrderTest`, `ParallaxLayerDepthTest`: the order, the anchor, each reason not to draw, a layer and a sprite moving together.
- `DepthTest`, `DepthFactoryContractTest`, `DepthCaptureSystemTest`, `DepthObjectsTest`: the trait and the feed.
- `DepthLayerAllocationTest`, `DepthObjectsAllocationTest`: no allocation. `DepthLayerBenchmarkTest` (tag `benchmark`): 2,000 objects in 0.5 ms; `AwtScaledBenchmarkTest`: 200 scaled sprites on `render-awt` in 2 ms; the measures are in [`../testing.md`](../testing.md).
- `DepthCorridorExampleTest`: at each frame, the pillars of a side on two lines through the vanishing point. The other examples have a test each.
- With a display: `DepthRendererParityTest` (tags `platform`, `lwjgl`), the two desktop renderers compared; `DepthDesktopTest`, `DepthLwjglTest`, the launchers.
- On an Android device or emulator: `DepthTest` and `AndroidDepthParityTest` of `android/verification`.

## Not done

- Looking up, down or sideways, and the roll of the view: it always looks along Z.
- Meshes, a depth buffer, sprites that cross each other, sorting the objects of two layers together.
- A collision or a velocity along Z: a game compares and moves the depths.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 385
-->
