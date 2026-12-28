# Camera and composition

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Translate and zoom a camera, and convert between world and screen positions

- Module: `camera`
- Types: `Camera`, `CameraView`, `CameraZoom`
- Example: `CameraExample`
- Since: 11.0.0

`new Camera(frameWidth, frameHeight, viewWidth)`: the logical frame in pixels and the view width in meters at zoom 1, so `getPixelsPerMeter()` is `frameWidth / viewWidth * zoom` (1 tile = 1 m for pixel art); the position is the view center, in meters, Y up; in the update phase: `capture()` at the step start, then `setPosition(x, y)` or `translate(dx, dy)` (a teleport calls `capture()` again), `getZoom().set(zoom)` immediate, clamped to `getZoom().setRange(min, max)` (default `0.25` to `4.0`), pivot on the center; keep one `new CameraView()` in the code that draws; each frame, with the loop's `alpha` in `[0, 1]` (the position, and an animated zoom, are interpolated): `view.sample(camera, alpha)` once, then every read is of that instant: `toScreenX(x)`, `toScreenY(y)`, `toWorldX(x)` and `toWorldY(y)` as drawn, the shake included, `toPickingX(x)`, `toPickingY(y)` for a pointer, without it, and `map.render(commands, view.getPixelX(), view.getPixelY(), camera.getFrameWidth(), camera.getFrameHeight())` for a map at the world origin at the camera scale (edges rounded down); nothing allocated; the view also gives `getScale()`, `getOffsetX()`, `getOffsetY()` (`screenX = x * scale + offsetX`, `screenY = offsetY - y * scale`, shake included; `getPickingOffsetX()` and `getPickingOffsetY()` without the shake) and `getLeft()`, `getBottom()`, `getWidth()`, `getHeight()` in meters, for culling; code that receives a view reads it during the call and does not keep it; a picking step samples a view of its own with the `alpha` `1`; a read before the first sample is an `IllegalStateException`; refusals, a view that overflows `double` among them, are `IllegalArgumentException`, nothing changed (REQ-CAM-001, REQ-CAM-003, REQ-CAM-007, REQ-CAM-009, ADR-0091, ADR-0484)

## Show several views of the world, each with its own camera: split screen (two side by side, two stacked, four quarters) or a picture in picture

- Module: `composition`, `camera`, `render-api`
- Types: `View`, `Views`, `SplitLayout`, `ViewRenderer`, `ViewFrame`
- Example: `SplitScreenExample`
- Since: 11.0.0

`Views.split(SplitLayout.SIDE_BY_SIDE, frameWidth, frameHeight, List.of(camera1, camera2))` (one camera per view, all different; the odd pixel to the right or bottom view), or `new Views(List.of(new View(camera, viewport), ...))` in render order; each view sets its camera's frame size to its viewport (`view.setViewport(viewport)` too), the view width in meters kept: set `camera.setViewWidth(viewportWidth / pixelsPerMeter)` for the same scale in every view. Update phase: capture, move and update each `view.getCamera()` as usual. Frame: `commands.clear()`, then `views.render(commands, alpha, (buffer, frame) -> ...)` calls the renderer once per view with its viewport set: positions relative to the viewport from `frame.getCameraView()`, already sampled (`toScreenX`, `toScreenY`), a tile map with `map.render(buffer, frame.getPixelX(), frame.getPixelY(), frame.getWidth(), frame.getHeight())`, `frame.getIndex()` the rank of the view (its player), `frame.getAlpha()` to interpolate; the frame is valid during the call only; the viewport is reset to the whole frame after the last view, for a HUD. One view alone: `view.render(commands, alpha, renderer)`. Nothing allocated; runtime thread only (REQ-MP-001, REQ-CAM-009, ADR-0031, ADR-0146, ADR-0149, ADR-0484)

## Follow an object with a camera, smoothly or rigidly, and snap on a teleport

- Module: `camera`, `composition`
- Types: `Camera`, `CameraFollow`, `FollowLookup`, `WorldFollowLookup`
- Example: `CameraFollowExample`
- Since: 11.0.0

Create `new WorldFollowLookup(world, transformables)` of `composition` (the storage of `world.register(Transformable.TYPE)`; `locate(key, position)` writes the object center, meters, into `position[0]` and `position[1]` and returns `true`; `false` and nothing written for an absent, removed, stale, unknown or `Transformable`-less object; ADR-0150), then `camera.getFollow().setLookup(lookup)` and `camera.getFollow().start(objectId)` (not `CameraFollow.NO_TARGET`, `0`); each step: `camera.capture()`, `world.update(step)`, `camera.update(step)`, which samples the target after the flush; `getFollow().setTimeConstant(seconds)` for an exponential delay the same at any step rate (`0`, the default, is rigid); `start(otherId)` glides to another object; `camera.snap()` after a teleport jumps without sweep; `getFollow().setSnapDistance(meters)` snaps a farther target automatically (off by default, `Double.POSITIVE_INFINITY`); a removed object stops the follow (`getFollow().isActive()` false) and the camera stays where it was; `getFollow().stop()`; to follow a point that is no object, `getFollow().setTarget(x, y)` at each step, without a lookup (ADR-0461; `CameraBoundsExample`); nothing allocated (REQ-CAM-004, REQ-CAM-005, ADR-0092, ADR-0095, ADR-0150)

## Build a level scene (a world, its views, a tile map with its collision, a scrolling background, music) and wire the game loop for it

- Module: `composition`, `runtime`, `ecs`, `traits`, `tilemap`, `graphics`, `audio-api`
- Types: `GameWiring`, `LoopHook`, `WorldScene`, `WorldSceneBuilder`
- Example: `PlatformGameExample`, `LevelSceneExample` (a level of the engine format)
- Since: 11.0.0

Wiring: a launcher creates it, `context.getWiring()` (ADR-0487); without one, create the platform, then `new GameWiring(platform, backend, commandCapacity, log)` (or with a `LoopConfig` and a `Clock` of `core`): it attaches the backend and creates the loop, the scene manager and the command buffer of the logical frame; create the input adapters, the audio backend and the loaders with `wiring.getInbox()`, `addInput(state)` for each input state (advanced before the scenes at each step), `attachAudio(new Audio(audioBackend))` (paused in the background), optionally `setLoopHook(hook)` (a `LoopHook`: `beforeStep()` before the input states advance, `afterStep()` once the scenes updated, `beforeRender()` and `afterRender()` around each render, for frame timing or input the game derives itself, or a quit key read whatever the scene, as escape in the example, ADR-0153), then `start(firstScene)`, refused when the scene manager already has a first scene, or `start()` when a scene flow gave it (ADR-0487); `getScenes()` to switch, `stop()` to quit (any thread), and `close()` once the loop stopped (leaves the scenes, detaches the pause; releases nothing of the game). Scene: `WorldScene.builder(wiring.getCommands(), world, views)`, then `tileMap(map, collisionSystem)` (the map drawn where it is placed, the camera with as many pixels per meter as a tile has pixels per tile size; the map becomes the tiles of the system, whole, slopes and sided cells included, from `enter` to `exit`, and its animated tiles are advanced by the scene; a world without `Movable` refused), or `level(levelMaps, "ground", collisionSystem)` for a level of the engine format: every tile layer in the order of the level, the game's layers over the one named, which stops the objects with its marks, and under those that follow it; `scene.setLevel(levelMaps, "ground")` shows another level between two steps, the maps replaced being closed by the game; `background(parallaxLayer)` in draw order, `music(audio, longSound)` (prepared and looping as the game wants; played on `enter`, stopped on `exit`), `onStep(seconds -> ...)` (after the world update and flush, before the cameras update), `layers((buffer, frame) -> ...)` (the game's drawing per view, after the tile map), `build()`. Step: cameras capture, world update, step hook, cameras update, background and animated tiles of the map advanced; frame per view: background, tile map, game layers. The game adds its objects and systems to the world (input and intent below slot 1000) and owns everything it hands in; nothing allocated per step and frame; runtime thread only (REQ-SCENE-001, REQ-MAP-005, REQ-MAP-008, ADR-0040, ADR-0151, ADR-0462, ADR-0463, ADR-0467, ADR-0481)

## Animate the zoom of a camera, on its center or towards a point

- Module: `camera`
- Types: `Camera`, `CameraZoom`, `Easing`
- Example: `CameraZoomExample`
- Since: 11.0.0

In the update phase: `camera.getZoom().animate(target, seconds)` (curve `CameraZoom.DEFAULT_CURVE`, `Easing.SMOOTHSTEP`), `animate(target, seconds, Easing.LINEAR / SMOOTHSTEP / QUAD_IN / QUAD_OUT)` (any curve with `isMonotone()`; `BACK_OUT` and `BOUNCE_OUT` throw `IllegalArgumentException`), or `animate(target, seconds, curve, anchorX, anchorY)` to zoom towards a world point that keeps its pixel (ignored while the camera follows, which pivots on the center); each step: `camera.capture()`, then `camera.update(step)` advances the follow and then the zoom, which reaches the target exactly on the step where the duration elapses, at any step rate; the frames show the zoom interpolated with `alpha`; the target is clamped to `getZoom().setRange` at the request; a new request replaces the running one from the current zoom, `getZoom().set` and a duration of `0` apply at once (shown whole from the next frame); `getZoom().isRunning()`, `getTarget()`, `getValue()`; nothing allocated (REQ-CAM-002, ADR-0093, ADR-0194, ADR-0484)

## Turn the view of a camera: a car seen from above that always points up, a tilt, a spin

- Module: `camera`, `composition`, `render-api`
- Types: `Camera`, `CameraRotation`, `CameraView`, `Views`, `CommandBuffer`, `TileMap`, `ParallaxLayer`
- Example: `TurnedViewExample`
- Since: 11.0.0

In the update phase: `camera.getRotation().set(degrees)` at once, `turn(degrees)` or `turnTo(heading)` (the shorter way) in a step, interpolated by the frames, or `animate(target, seconds[, easing])` (`getNearest(degrees)` for the shorter way), advanced by `camera.update(step)`; degrees counter-clockwise, the camera turns, so the world turns the other way on the screen. A `View` or `Views` give the angle to the viewport of each camera; without them, `commands.setViewport(viewport, view.getRotation())`. Draw as without rotation, with `toScreenX(x)` and `toScreenY(y)`, and give the corners to what fills the frame: `map.render(commands, x, y, width, height, view.getMarginX(), view.getMarginY())`, the same for `TileMapChunks`, `ParallaxLayer` and `Background`. What is drawn over the view, after the viewport is reset, and a pointer take the conversions of two coordinates: `view.toScreenX(x, y)`, `toScreenY(x, y)`, `toPickingX(px, py)`, `toPickingY(px, py)`, from the corner of the viewport. The bounds, the dead zone and the framing follow the turned view. Planes in perspective, line tables and effects by line do not turn. Nothing allocated (REQ-CAM-012, REQ-SPRITE-019, ADR-0557)

## Keep several points in view with a camera, zooming out when they go apart and back in when they come close (two fighters, several players on one screen, a boss)

- Module: `camera`
- Types: `Camera`, `CameraFraming`
- Example: `CameraFramingExample`
- Since: 11.0.0

Once: `final CameraFraming framing = camera.getFraming()`, `setMargin(x, y)` (meters on each side of the points: half the size of an object and the room beside it), `setZoomRange(lowest, highest)` (default `0.25` to `1`, clamped to `getZoom().setRange`), `setCenterTimeConstant(seconds)` and `setZoomTimeConstant(seconds)` (smoothed, the same at any step rate; `0`, the default, is rigid), `setOffset(x, y)` in meters, then `start()`, the first points and `camera.snap()`; each step: `camera.capture()`, the moves, `framing.clear()`, `framing.add(x, y)` for each point (any number; one alone is followed, none keeps the view), `camera.update(step)`; the zoom is the largest one of the range that shows the box of the points and its margin on both axes, never one at which the view is larger than the bounds as far as the range allows (give the bounds the height of the view at the lowest zoom); the last start wins: `start()` stops the follow and a zoom animation, `getFollow().start` or `setTarget` stops the framing (`isActive()`), `stop()` keeps the view; `getZoom().animate` plays to its end, then the framing takes the zoom back; a `Projection` set by `setCamera(camera, alpha, z)` follows with its depth; nothing allocated (REQ-CAM-011, ADR-0502)

## Shake a camera, and pick without the shake

- Module: `camera`
- Types: `Camera`, `CameraShake`, `CameraView`
- Example: `CameraShakeExample`
- Since: 11.0.0

In the update phase: `camera.getShake().start(amplitudeMeters, frequencyHz, durationSeconds)`; each step: `camera.capture()`, then `camera.update(step)` advances the follow, the zoom and then the shake, whose offset decays linearly to `0` on the step where the duration elapses; the position never changes; a shake replaces a running one only if its amplitude is at least the running one's current `getShake().getAmplitude()`; `getShake().isRunning()`; `getShake().reseed(seed)` (default `CameraShake.DEFAULT_SEED`) applies from the next shake, bit-exact on every platform; the frames draw with a `CameraView` sampled at `alpha`, its conversions and its pixel rectangle with the shake; picking converts with `toPickingX(screenX)` of the same view, without it; nothing allocated (REQ-CAM-006, REQ-CAM-007, ADR-0094, ADR-0484)

## Keep a camera in bounds, with a dead zone and a follow offset

- Module: `camera`
- Types: `Camera`, `CameraBounds`, `CameraFollow`
- Example: `CameraBoundsExample`
- Since: 11.0.0

In the update phase: `camera.getBounds().set(minX, minY, maxX, maxY)` in meters (finite, `min <= max`; `clear()`, `isSet()`, `getMinX()` and the other edges, infinite without bounds); each `camera.update(step)` runs the follow, the zoom, then clamps the center so that the view, at the zoom of the step, stays inside, centered on an axis where the view is at least as large as the bounds, then the shake, which may show a little outside; `setPosition` and `translate` are clamped at the next `update`, `camera.snap()` at once. `camera.getFollow().setDeadZone(width, height)`, fractions of the view in `[0, 1]` (default `0`): the followed point moves freely inside the zone, the camera moving just enough to keep it on the zone edge, then smoothed; `getFollow().setOffset(x, y)` in meters (default `(0, 0)`) follows `target + offset`, for example a look-ahead, before the dead zone; a snap centers on `target + offset`, ignoring the zone; nothing allocated (REQ-CAM-010, ADR-0034, ADR-0095, ADR-0484)

## Build the objects of a level in a world, as the game builds them: the object files it names with the values of each object over its file, the object kinds of the game by registry id, each placed at its position; and check their values when the level is read, a wrong value refused where the level file writes it

- Module: `composition`, `level`, `ecs`, `traits`
- Types: `LevelObjects`, `LevelObjectKind`, `Registry`, `ValuesCheck`
- Example: `LevelSceneExample`
- Since: 11.0.0

The game registers its object kinds in a `Registry<LevelObjectKind>` (`kinds.register("game:monster", schema, values -> { final String kind = KIND.read(values); return (x, y) -> createMonster(kind, x, y); })`: the factory reads the values through its schema and creates nothing, the kind creates the object at the position and returns its ID); `new LevelLoader(resources).withProperties(properties).withCheck(LevelObjects.check(resources, traits, kinds)).load(key)` checks the values at reading (an object file read with the values over it, a registry id through the schema of its factory, an unknown id refused at its `id`, a member no parameter reads refused; no factory called, so the editor passes its own registry); `new LevelObjects(resources, traits, kinds, world)` (the trait registry must register an id of `Transformable`), then `long[] ids = builder.build(level)` on the runtime thread outside an update: every definition and kind read first (a refused value creates nothing), each object file read once per build, the objects created in the order of the level (object layers from the bottom), the `Transformable` of each object of a file set at the position of the object, its center (the size of the file kept, the position of the file replaced) or added when the file names none, then the world flushed once, so its listeners see each object at its place (ADR-0463); the IDs, alive, one per object in that order, are the game's to remove (ADR-0383); the tile maps come from `LevelMaps.create(level, group, resources)`, handed to `WorldScene.builder(...).level(levelMaps, "ground", collision)` (ADR-0481); package `composition.level` (ADR-0485)

## Track the progress of a character through the checkpoints and the exits of a level: the farthest checkpoint kept, the restart point, the exit entered

- Module: `composition`, `level`, `physics`
- Types: `LevelProgress`, `LevelOffset`, `LevelCheckpoint`, `LevelExit`, `LevelEntry`, `Box`
- Example: `CheckpointExample`
- Since: 11.0.0

`new LevelProgress(level, entryName)` (an entry of the level, else `IllegalArgumentException`), or `new LevelProgress(level, entryName, offset)` for a level placed by `LevelChange.change` at a `LevelOffset`, the areas and the restart point then in the world (the example places the cave at the right end of the road): the restart point is the entry until a checkpoint is reached. Each step, after the collision, `progress.update(box)` with the box of the character (a `Box` of `physics`, strict overlap): of the checkpoints overlapped, the greatest order greater than the one kept becomes the checkpoint (`getReached()` returns it for this update, `null` otherwise; walking back keeps the farthest), and the first exit overlapped in the order of the level is returned by `getExit()` at each update while overlapped (`null` otherwise), the game performing its `transition()` to `level()` at `entry()`. `getCheckpoint()`, `getOrder()` (`LevelProgress.NO_ORDER`, `-1`, before any), `getEntry()`, `getRestartX()`, `getRestartY()`; to restore a saved progress, `setOrder(order)` (an order of the level or `NO_ORDER`). No allocation per update, runtime thread only; package `composition.level` (REQ-EDIT-014, ADR-0428, ADR-0467, ADR-0485)

## Change to the level preloaded in one step, at an offset (seamless where the exit and the entry meet), the old level's objects removed and its maps closed one per step

- Module: `composition`, `level`
- Types: `LevelChange`, `LevelOffset`, `LevelObjects`, `LevelPreload`, `LevelExit`, `LevelMaps`
- Example: `LevelStreamingExample`
- Since: 11.0.0

`new LevelChange(world, objects, collision, groundLayerName)` over the `LevelObjects` of the game and the collision system of the world; `change(preload, oldIds, oldMaps[, offset])`, on the runtime thread between two steps with a `READY` `LevelPreload`: places the new maps at the offset, builds the objects of the new level there (`LevelObjects.build(level, offsetX, offsetY)`, the position of each object plus the offset), so that an object created on its map finds it in place, sets the shape, platform, slope, side and mark queries of the collision to the ground map, removes the objects of the old level still alive and returns the new IDs; a refusal of the builder leaves the old level whole, the new maps back at the origin. Give the same offset to `LevelProgress` and to `LevelMarkersDrawing`. `LevelChange.seamless(exit, nextLevel[, currentOffset])` gives the offset that puts the entry the exit names on the bottom-left corner of the exit's area; move the camera and the character by it in the same step. `update()` closes one old map per call (`getReleasing()` counts the rest); the sheets stay in the sheet group. The game stops drawing the old maps at the change. Package `composition.level` (ADR-0485). See ADR-0443.

## Give the window of a game its own icon, from a PNG image packaged with it

- Module: `composition`, `platform-api`, `resources`
- Types: `WindowIcons`, `WindowIcon`, `LaunchOptions`
- Example: `WindowIconExample`
- Since: 11.0.0

`LaunchOptions.of(title, width, height).withIcon(WindowIcons.load(resources, new ResourceKey("images/icon.png")))` in the desktop launcher, before the window opens; an image of 64 by 64 pixels for example; a missing image is a `ResourceException`, a broken one an `ImageDecodingException`; Android takes the icon of its manifest; to change it while running: `WindowAppearance` (REQ-PLATFORM-003, ADR-0528)

## Draw over every scene of a game from one place: a debug view, a fade, a frame shown in place of the scenes

- Module: `composition`, `render-api`
- Types: `LoopHook`, `GameWiring`, `GameContext`, `CommandBuffer`
- Example: `FrameBarExample`
- Since: 11.0.0

In the factory: `context.getWiring().setLoopHook(hook)` (one hook, which replaces the one set before). `beforePresent(alpha, unscaledDeltaSeconds)` is called in each render once the scenes rendered into `getWiring().getCommands()` and before the backend presents it, with the values the scenes got: add commands on a layer above those of the scenes, or `clear()` the buffer first to show another frame. Runtime thread, every frame: allocate nothing. The other calls: `beforeStep` and `afterStep` around the input states and the scenes of a step, `beforeRender` before the buffer is cleared, `afterRender` after the present, where a screenshot reads the frame shown. `LaunchOptions.withCommandCapacity(entries)` sizes the buffer for the busiest frame, what the hook adds included. (REQ-SCENE-001, REQ-RT-006, ADR-0153, ADR-0467, ADR-0542)
