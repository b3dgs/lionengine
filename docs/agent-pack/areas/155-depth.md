# Depth

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Give a world point with a depth its place and its scale on screen (2.5D): a perspective projection for 2D sprites

- Module: `camera`
- Types: `Projection`
- Example: `ProjectionExample`, `DepthCameraExample` (the camera taken from the 2D one), `DepthDollyExample` (its zoom as a distance)
- Since: 11.0.0

`new Projection(frameWidth, frameHeight, viewWidth)`: the logical frame in pixels, and the width of the world it shows, in meters, at the reference depth. World in meters, X right, Y up, a larger `z` farther; screen in pixels, Y down. Each frame, before drawing: `setCamera(x, y, z)`; or `setCamera(camera, alpha, z)` to take the view of a 2D `Camera`, its zoom acting as a lens; or `setCameraDolly(camera, alpha, z)`, its zoom moving the camera nearer or farther (two fighters framed by a `CameraFraming`). For a point: `isVisible(z)`, `getScale(z)` (`1` at the reference depth, `2` at half of it, `0` when not visible), `toScreenX(x, z)`, `toScreenY(y, z)`; `toWorldX(screenX, z)` and `toWorldY(screenY, z)` for picking; `getDistance(z)`. Defaults: a reference depth equal to the view width, near limit a sixteenth of it, far limit 64 times, vanishing point at the center of the frame: `setReferenceDepth(depth)`, `setRange(near, far)`, `setVanishingPoint(x, y)`, `setZoom(zoom)`; `setFrame(width, height, viewWidth)` when the frame changes

## Draw 2D sprites placed in a world with depth: scaled by their distance, the far ones first, those out of sight left out (2.5D, sprite scaling)

- Module: `scenery`, `graphics`, `camera`
- Types: `DepthLayer`, `Projection`
- Example: `DepthSceneExample`, `DepthSceneWalk`, `DepthSceneDesktop`, `DepthSceneLwjgl`
- Since: 11.0.0

Once: a `Projection`, `new DepthLayer(projection, capacity)`, then `int handle = scene.add(sprite, x, y, z)` per object, in meters: the bottom center of the sprite stands on that point. Each frame: `projection.setCamera(...)`, then `scene.render(commands)`: each sprite scaled by its distance, the far ones first, those too far, too near, too small (`setMinimumSize(pixels)`) or outside the frame left out; `getDrawn()` counts them. The sprite is read at each rendering, so an `AnimatedSprite` is given by its `getSprite()`; objects showing the same frame may share one. By handle: `setPosition(handle, x, y, z)`, `setSprite`, `setScale(handle, x, y)`, `setAnchor(handle, 0.5, 0.5)` for the center, `setTint`, `setAlpha`, `setVisible`, `remove(handle)`; `clear()`. For all: `setLayer(renderLayer)`, `setScaleStep(1.0 / 16.0)` for pixel art, `setDepthCue(start, end, tint, alpha)` to fade the far objects. It owns neither the sprites nor their images

## Give a background layer a distance, so that its parallax comes from it and agrees with the sprites in depth (2.5D)

- Module: `scenery`, `camera`
- Types: `ParallaxLayer`, `Projection`
- Example: `DepthSceneExample`
- Since: 11.0.0

Each frame, after `projection.setCamera(...)`, `mountains.render(commands, projection, 400.0)`, the distance from the camera in meters: the layer follows the camera by `projection.getScaleAtDistance(depth)` in place of `setFactor`, as a sprite of a `DepthLayer` at the same distance would. It keeps its size, its repeat and its drift, and does not get nearer when the camera moves forward; for a background standing at a world depth give `projection.getDistance(depth)`

## Draw the ground under the sprites of a scene in depth, from an image seen from above, for a camera that moves sideways, up and forward or backward (2.5D)

- Module: `scenery`, `camera`, `graphics`
- Types: `DepthFloor`, `Projection`, `WrapMode`
- Example: `DepthFloorExample`
- Since: 11.0.0

`new DepthFloor(projection, image, texelsPerUnit)`, with the projection of the `DepthLayer`: the image is a map of the plane, its columns along X, its rows along Z, the bottom row the nearest. `setDensity(x, z)` for other texels per meter along Z, `setOrigin(x, z)` the world point of its bottom-left corner (`-width / 2 / densityX` centers it on `x = 0`), `setHeight(y)` (`0`; above the camera, a ceiling), `setWrap(x, z)` (`WrapMode.REPEAT`, or `CLAMP`), `setLayer(layer)`, `setTint(argb)`. Each frame, after `projection.setCamera(...)`: `ground.render(commands)`, one floor per view. A sprite stands on the texel of its point. The caller keeps the image loaded

## Draw the objects of a world in depth: each one placed, scaled and ordered by its distance, from its position and its depth trait (2.5D)

- Module: `traits`, `composition` (`scenery`, `graphics`, `camera`, `ecs`)
- Types: `Depth`, `DepthCaptureSystem`, `DepthObjects`, `DepthLayer`, `Projection`
- Example: `DepthCorridorExample`, `DepthFlightExample`, `DepthCorridorDesktop`, `DepthCorridorLwjgl`, `DepthFlightDesktop`, `DepthFlightLwjgl`
- Since: 11.0.0

In the world: `world.register(Depth.TYPE)` beside `Transformable.TYPE`, `world.addSystem(new DepthCaptureSystem(world))` beside `TransformCaptureSystem`. Per object: `transformables.add(id).place(x, y)`, `depths.add(id).place(z)` (meters, away from the viewer), and `depth.setAnchor(0.5, 1.0)` for an object placed by its feet (the center by default); in a definition file `"lionengine:depth": {"z": 40.0, "anchorY": 1.0}` with `Depth.FACTORY` registered. A tween or a system of the game moves the depth (`depth.setZ(...)`), the engine never does. To draw: once, `new DepthObjects(world, transformables, depths, scene)` over a `DepthLayer`, and `objects.attach(id, sprite)` where the object is created; each frame, `projection.setCamera(...)`, `objects.update(alpha)`, `scene.render(commands)`. A removed object leaves the layer by itself. Through the handle (`getHandle(id)`, asked again rather than kept) set the scale, tint and alpha in the layer; take an object out with `detach(id)`, never with `DepthLayer.remove`; call `clear()` before `DepthLayer.clear()`
