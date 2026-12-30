# Camera and composition

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Translate and zoom a camera, and convert between world and screen positions

- Module: `camera`
- Types: `Camera`, `CameraView`, `CameraZoom`
- Example: `CameraExample`
- Since: 11.0.0

`new Camera(frameWidth, frameHeight, viewWidth)`: the logical frame in pixels and the view width in meters at zoom 1 (`getPixelsPerMeter()` is `frameWidth / viewWidth * zoom`); the position is the view center, in meters, Y up. In the update phase: `capture()` at the step start, then `setPosition(x, y)` or `translate(dx, dy)` (a teleport calls `capture()` again); `getZoom().set(zoom)`, clamped to `getZoom().setRange(min, max)` (default `0.25` to `4.0`). To draw, keep one `CameraView` and call `view.sample(camera, alpha)` once per frame; every read is then of that instant: `toScreenX(x)`, `toScreenY(y)`, `toWorldX(x)`, `toWorldY(y)`, `getScale()`, `getLeft()`, `getBottom()`, `getWidth()`, `getHeight()` (meters, for culling), and `toPickingX(x)`, `toPickingY(y)` for a pointer, without the shake. For a map at the world origin: `map.render(commands, view.getPixelX(), view.getPixelY(), camera.getFrameWidth(), camera.getFrameHeight())`. A picking step samples a view of its own with the `alpha` `1`; code that receives a view does not keep it

## Show several views of the world, each with its own camera: split screen (two side by side, two stacked, four quarters) or a picture in picture

- Module: `composition`, `camera`, `render-api`
- Types: `View`, `Views`, `SplitLayout`, `ViewRenderer`, `ViewFrame`
- Example: `SplitScreenExample`
- Since: 11.0.0

`Views.split(SplitLayout.SIDE_BY_SIDE, frameWidth, frameHeight, List.of(camera1, camera2))`, one camera per view, or `new Views(List.of(new View(camera, viewport), ...))` in render order. Each view sets the frame size of its camera and keeps its view width in meters: `camera.setViewWidth(viewportWidth / pixelsPerMeter)` for the same scale in every view. Update each `view.getCamera()` as usual. Each frame, after `commands.clear()`: `views.render(commands, alpha, (buffer, frame) -> ...)` calls the renderer once per view with its viewport set: positions from `frame.getCameraView()`, already sampled, a tile map with `map.render(buffer, frame.getPixelX(), frame.getPixelY(), frame.getWidth(), frame.getHeight())`, `frame.getIndex()` the rank of the view (its player), `frame.getAlpha()`. The viewport is the whole frame again afterwards, for a HUD. One view alone: `view.render(commands, alpha, renderer)`

## Follow an object with a camera, smoothly or rigidly, and snap on a teleport

- Module: `camera`, `composition`
- Types: `Camera`, `CameraFollow`, `FollowLookup`, `WorldFollowLookup`
- Example: `CameraFollowExample`
- Since: 11.0.0

`camera.getFollow().setLookup(new WorldFollowLookup(world, transformables))` (`composition`; it gives the center of an object) and `camera.getFollow().start(objectId)`. Each step: `camera.capture()`, `world.update(step)`, `camera.update(step)`, which reads the target after the flush. `getFollow().setTimeConstant(seconds)` smooths it, the same at any step rate (`0`, the default, is rigid); `start(otherId)` glides to another object; `camera.snap()` after a teleport jumps without sweep; `getFollow().setSnapDistance(meters)` snaps a farther target by itself. A removed object stops the follow (`isActive()` is `false`) and the camera stays. For a point that is no object: `getFollow().setTarget(x, y)` at each step, without a lookup

## Build a level scene (a world, its views, a tile map with its collision, a scrolling background, music) and wire the game loop for it

- Module: `composition`, `runtime`, `ecs`, `traits`, `tilemap`, `graphics`, `audio-api`
- Types: `GameWiring`, `LoopHook`, `WorldScene`, `WorldSceneBuilder`
- Example: `PlatformGameExample`, `LevelSceneExample` (a level of the engine format)
- Since: 11.0.0

A launcher gives the wiring, `context.getWiring()`; without one, `new GameWiring(platform, backend, commandCapacity, log)` (or with a `LoopConfig` and a `Clock`), then the input adapters and loaders with `wiring.getInbox()`, `addInput(state)`, `attachAudio(new Audio(audioBackend))`, `start(firstScene)`, and `close()` once the loop stopped; `getScenes()` to switch, `stop()` to quit. The scene: `WorldScene.builder(wiring.getCommands(), world, views)`, then `tileMap(map, collisionSystem)` (drawn where it is placed, its tiles given to the system from `enter` to `exit`, its animated tiles advanced), or `level(levelMaps, "ground", collisionSystem)` for a level file: every tile layer in order, the game's layers drawn over the one named, which stops the objects; `background(parallaxLayer)` in draw order, `music(audio, longSound)`, `onStep(seconds -> ...)` (after the world update and flush, before the cameras update), `layers((buffer, frame) -> ...)` (the game's drawing, per view), `build()`. `scene.setLevel(levelMaps, "ground")` shows another level. The scene releases nothing: the game owns what it hands in

## Animate the zoom of a camera, on its center or towards a point

- Module: `camera`
- Types: `Camera`, `CameraZoom`, `Easing`
- Example: `CameraZoomExample`
- Since: 11.0.0

In the update phase: `camera.getZoom().animate(target, seconds)`, with an `Easing` that is monotone (`SMOOTHSTEP` by default; `BACK_OUT` and `BOUNCE_OUT` are refused), or `animate(target, seconds, curve, anchorX, anchorY)` towards a world point that keeps its pixel (ignored while the camera follows). Each step: `camera.capture()`, then `camera.update(step)`. The target is clamped to `getZoom().setRange`; a new request replaces the running one from the current zoom; `getZoom().set` applies at once. `getZoom().isRunning()`, `getTarget()`, `getValue()`

## Turn the view of a camera: a car seen from above that always points up, a tilt, a spin

- Module: `camera`, `composition`, `render-api`
- Types: `Camera`, `CameraRotation`, `CameraView`, `Views`, `CommandBuffer`, `TileMap`, `ParallaxLayer`
- Example: `TurnedViewExample`
- Since: 11.0.0

In the update phase: `camera.getRotation().set(degrees)`, `turn(degrees)` or `turnTo(heading)` (the shorter way), or `animate(target, seconds[, easing])`, advanced by `camera.update(step)`; degrees counter-clockwise: the camera turns, so the world turns the other way on the screen. A `View` or `Views` give the angle to the viewport; without them, `commands.setViewport(viewport, view.getRotation())`. Draw as without rotation, and give the margin of the corners to what fills the frame: `map.render(commands, x, y, width, height, view.getMarginX(), view.getMarginY())`, the same for `TileMapChunks`, `ParallaxLayer` and `Background`. What is drawn after the viewport is reset, and a pointer, take the conversions of two coordinates: `view.toScreenX(x, y)`, `toPickingX(px, py)` and the like. Planes in perspective, line tables and effects by line do not turn

## Keep several points in view with a camera, zooming out when they go apart and back in when they come close (two fighters, several players on one screen, a boss)

- Module: `camera`
- Types: `Camera`, `CameraFraming`
- Example: `CameraFramingExample`
- Since: 11.0.0

Once: `CameraFraming framing = camera.getFraming()`, `setMargin(x, y)` (meters around the points: half the size of an object and some room), `setZoomRange(lowest, highest)` (default `0.25` to `1`), `setCenterTimeConstant(seconds)`, `setZoomTimeConstant(seconds)` (`0`, the default, is rigid), `setOffset(x, y)`, then `start()`, the first points and `camera.snap()`. Each step: `camera.capture()`, the moves, `framing.clear()`, `framing.add(x, y)` per point, `camera.update(step)`. The zoom is the largest of the range that shows every point and its margin; give the bounds of the camera at least the height of the view at the lowest zoom. The last start wins: `start()` stops the follow, `getFollow().start` stops the framing (`isActive()`)

## Shake a camera, and pick without the shake

- Module: `camera`
- Types: `Camera`, `CameraShake`, `CameraView`
- Example: `CameraShakeExample`
- Since: 11.0.0

In the update phase: `camera.getShake().start(amplitudeMeters, frequencyHz, durationSeconds)`; each step `camera.capture()`, then `camera.update(step)`: the offset decays to `0` over the duration, and the position of the camera never changes. A shake replaces a running one only if it is at least as strong as what is left of it. `getShake().isRunning()`, `getShake().reseed(seed)`. The conversions of a `CameraView` include the shake; `toPickingX(screenX)` and `toPickingY(screenY)` do not: use them for a pointer

## Keep a camera in bounds, with a dead zone and a follow offset

- Module: `camera`
- Types: `Camera`, `CameraBounds`, `CameraFollow`
- Example: `CameraBoundsExample`
- Since: 11.0.0

`camera.getBounds().set(minX, minY, maxX, maxY)` in meters (`clear()`): each `camera.update(step)` keeps the view inside, centered on an axis where the view is larger than the bounds; a shake may show a little outside. `setPosition` and `translate` are clamped at the next `update`, `camera.snap()` at once. `camera.getFollow().setDeadZone(width, height)`, fractions of the view in `[0, 1]`: the target moves freely inside the zone, the camera moving just enough to keep it on the edge. `getFollow().setOffset(x, y)` in meters follows `target + offset`, for example a look-ahead; a snap centers on it, ignoring the zone

## Build the objects of a level in a world, as the game builds them: the object files it names with the values of each object over its file, the object kinds of the game by registry id, each placed at its position; and check their values when the level is read, a wrong value refused where the level file writes it

- Module: `composition`, `level`, `ecs`, `traits`
- Types: `LevelObjects`, `LevelObjectKind`, `Registry`, `ValuesCheck`
- Example: `LevelSceneExample`
- Since: 11.0.0

Register the object kinds of the game in a `Registry<LevelObjectKind>`: `kinds.register("game:monster", schema, values -> { final String kind = KIND.read(values); return (x, y) -> createMonster(kind, x, y); })`; the factory only reads the values, the kind creates the object and returns its ID. `new LevelLoader(resources).withProperties(properties).withCheck(LevelObjects.check(resources, traits, kinds)).load(key)` refuses a wrong value at its place in the level file. `new LevelObjects(resources, traits, kinds, world)`, then `long[] ids = builder.build(level)` between two updates: everything is read before anything is created, the objects are created in the order of the level, those of a file placed by the center of their `Transformable`, and the world is flushed. The IDs are the game's to remove. The maps come from `LevelMaps.create(level, group, resources)`, given to `WorldScene.builder(...).level(...)`

## Track the progress of a character through the checkpoints and the exits of a level: the farthest checkpoint kept, the restart point, the exit entered

- Module: `composition`, `level`, `physics`
- Types: `LevelProgress`, `LevelOffset`, `LevelCheckpoint`, `LevelExit`, `LevelEntry`, `Box`
- Example: `CheckpointExample`
- Since: 11.0.0

`new LevelProgress(level, entryName)`, or `(level, entryName, offset)` for a level placed by a `LevelChange`. Each step, after the collision, `progress.update(box)` with the box of the character; then `getReached()` is the checkpoint just reached, always one of a greater order than the one kept, and `getExit()` the exit overlapped, each `null` otherwise; the game performs the `transition()` of the exit to its `level()`, at its `entry()`. `getRestartX()`, `getRestartY()` give the restart point, the entry until a checkpoint is reached. Save `getOrder()` (`LevelProgress.NO_ORDER` before any) and restore it with `setOrder(order)`

## Change to the level preloaded in one step, at an offset (seamless where the exit and the entry meet), the old level's objects removed and its maps closed one per step

- Module: `composition`, `level`
- Types: `LevelChange`, `LevelOffset`, `LevelObjects`, `LevelPreload`, `LevelExit`, `LevelMaps`
- Example: `LevelStreamingExample`
- Since: 11.0.0

`new LevelChange(world, objects, collision, groundLayerName)` over the `LevelObjects` of the game. `change(preload, oldIds, oldMaps[, offset])`, between two steps with a `READY` `LevelPreload`, places the new maps at the offset, builds the objects there, gives the ground map to the collision, removes the old objects and returns the new IDs; a refusal leaves the old level whole. `LevelChange.seamless(exit, nextLevel[, currentOffset])` gives the offset that puts the entry on the exit: move the camera and the character by it in the same step, and give it to `LevelProgress` and `LevelMarkersDrawing`. Stop drawing the old maps at the change; `update()` closes one of them per call (`getReleasing()` counts the rest), the sheets staying in their group

## Give the window of a game its own icon, from a PNG image packaged with it

- Module: `composition`, `platform-api`, `resources`
- Types: `WindowIcons`, `WindowIcon`, `LaunchOptions`
- Example: `WindowIconExample`
- Since: 11.0.0

`LaunchOptions.of(title, width, height).withIcon(WindowIcons.load(resources, new ResourceKey("images/icon.png")))` in the desktop launcher, before the window opens; an image of 64 by 64 pixels for example; a missing image is a `ResourceException`, a broken one an `ImageDecodingException`; Android takes the icon of its manifest; to change it while running: `WindowAppearance`

## Draw over every scene of a game from one place: a debug view, a fade, a frame shown in place of the scenes

- Module: `composition`, `render-api`
- Types: `LoopHook`, `GameWiring`, `GameContext`, `CommandBuffer`
- Example: `FrameBarExample`
- Since: 11.0.0

In the factory: `context.getWiring().setLoopHook(hook)` (one hook, which replaces the one set before). `beforePresent(alpha, unscaledDeltaSeconds)` is called in each render once the scenes rendered into `getWiring().getCommands()` and before the backend presents it, with the values the scenes got: add commands on a layer above those of the scenes, or `clear()` the buffer first to show another frame. Runtime thread, every frame: allocate nothing. The other calls: `beforeStep` and `afterStep` around the input states and the scenes of a step, `beforeRender` before the buffer is cleared, `afterRender` after the present, where a screenshot reads the frame shown. `LaunchOptions.withCommandCapacity(entries)` sizes the buffer for the busiest frame, what the hook adds included.
