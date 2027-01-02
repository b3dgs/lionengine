# Platform and rendering

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Test a game without a window: run frames, post platform events, read the display state

- Module: `test-support` (test scope), `platform-api`
- Types: `HeadlessGame`, `HeadlessPlatform`, `RecordingBackend`, `RecordedCommand`, `Platform`, `PlatformEvent`, `CloseListener`, `FocusListener`, `LifecycleListener`, `PresentationGeometry`, `EffectiveResult`
- Example: `HeadlessGameTest`, `MovingRectangleTest`
- Since: 11.0.0

`HeadlessGame game = new HeadlessGame(width, height, scenes, scenes)` (or with a `LoopConfig`) wires the platform, a `RecordingBackend` and a loop on a controllable clock; `game.start()` runs the first frame, which updates nothing, then `game.run(n)` gives exactly `n` updates and `n` renders; `getPlatform()`, `getLoop()`, `getClock()`, `getBackend()`. By hand: `new HeadlessPlatform(width, height)`, started with the loop and its inbox, then `iterate()` one frame at a time. `post(kind)` and `resize(width, height)` act as the threads of a platform: background, foreground, focus, a close request. The `RecordingBackend` keeps every presented frame (`keepLastFrames(count)` for a test that plays for minutes) and refuses a filter with `refuse(filter)`, as a graphics driver does

## Draw with render commands: textures, positions, layers, viewports

- Module: `render-api`
- Types: `CommandBuffer`, `RenderBackend`, `TextureStore`, `Viewport`
- Example: `MovingRectangle`
- Since: 11.0.0

The application attaches the backend to the platform before the start; textures are created from `int[]` ARGB pixels through the backend's `TextureStore` and released by their owner; each frame the render callback clears the buffer, renders the scenes (`add(texture, source rectangle)` then `position`, `scale`, `rotation`, `pivot`, `tint`, `alpha`, `layer` on that entry) and presents it; positions are logical-frame pixels of the pivot, rotation in degrees counter-clockwise; scale, then rotation, then translation about the pivot; presented by layer then submission order; every backend applies the tint and the alpha; no allocation once the buffer fits the busiest frame

## Capture the frame presented last, for a screenshot or a test

- Module: `render-api` (`render-awt`, `render-opengl`)
- Types: `RenderBackend`, `FrameSource`
- Example: `ScreenshotExample`, `ScreenshotDesktop`
- Since: 11.0.0

In the render callback, after `present` and before the next one: `backend.capture(FrameSource.LOGICAL, pixels)` (the logical frame) or `FrameSource.SURFACE` (the surface as presented, with the bars and filters). The caller's `int[]` of at least width × height receives opaque `0xAARRGGBB`, row by row from the top-left. Before the first present it is an `IllegalStateException`; the recording backend has no pixels (`UnsupportedOperationException`). A GPU capture waits for the frame: capture on a request, not every frame

## Record a take of a game played without a window, for a trailer: its frames as a lossless video, its sound and marks of what happened

- Module: `test-support` (test scope; `render-api`, `audio-mixer`)
- Types: `TakeRecorder`, `TakeFormat`, `TakeEncoder`, `FfmpegEncoder`
- Example: `TakeRecordingTest`
- Since: 11.0.0

Step the game yourself at a fixed rate. `TakeFormat format = new TakeFormat(width, height, 60, 48_000)`; a `SoftwareMixer` with `format.getSoundFrames()` frames per buffer, so that one `mix(mixed)` is the sound of one step; `try (TakeRecorder take = new TakeRecorder(format, folder.resolve("ride")))`: per step, update, `mixer.mix(mixed)`, and for the steps kept render, `backend.present(commands)`, `backend.capture(FrameSource.LOGICAL, pixels)`, `take.addFrame(pixels)`, `take.addSound(mixed, mixed.length)`; `take.mark(step, name, detail)` at any step. Writes `ride.mkv` (lossless, by the `ffmpeg` of the machine, or another `TakeEncoder`), `ride.wav` and `ride.tsv`, which `scripts/trailer.py` reads

## Show a debug overlay: frame times and rate, draw calls, memory and allocation per frame, collision shapes, the last log lines

- Module: `debug` (`render-api`, `render-awt`, `render-opengl`)
- Types: `DebugOverlay`, `FrameStats`, `LogConsole`, `DebugLine`, `WorldDrawing`, `CollisionBoxes`, `BodyOutlines`, `AllocationCounter`, `RenderBackend`
- Example: `DebugOverlayExample`, `DebugOverlayDesktop`
- Since: 11.0.0

`stats.step()` in each update and `stats.frame(unscaledDeltaSeconds)` in the render callback; `log.setSink(console = new LogConsole(log.getSink()))`, restored with `log.setSink(console.getNext())`. `new DebugOverlay(font, shapes, stats, console)` (`console` may be `null`), `overlay.draw(commands, backend)` last in the frame; the game shows and hides it (`setVisible`: no engine key). `overlay.addLine(target -> target.append("state ").append(state))` adds a line of the game; `setAllocationCounter` with a counter of the game (`JdkAllocationCounter` in the desktop example, none on Android). In `debug.drawing`, `new CollisionBoxes(world, transformables, collidables, shapes)` and `new BodyOutlines(world, transformables, bodies, shapes)`, created once: `draw(commands, view, frameWidth, frameHeight, alpha)`, `setFamilies(SOLIDS | TRIGGERS)`, `setColor(family, argb)`

## Find what takes the time of a frame: a profiler of the systems and of the parts of a frame

- Module: `debug`, `ecs`, `composition`
- Types: `Profiler`, `DebugOverlay`, `SystemListener`, `World`, `LoopHook`
- Example: `DebugOverlayDesktop`
- Since: 11.0.0

`profiler = new Profiler()`; `world.setSystemListener(profiler)` measures each system, named after its class or by `profiler.setName(system, name)`; `profiler.begin("ai")` and `profiler.end()` around a part of the game, in the section that is open, the name a constant; the parts of a frame from a `LoopHook`: begin and end the update in `beforeStep` and `afterStep`, begin the drawing in `beforeRender`, end it and begin the present in `beforePresent`, end it then call `profiler.frame()` in `afterRender`; `overlay.setProfiler(profiler)` shows the sections as a tree, mean and longest time over the last 60 frames and calls of the last one, or `profiler.write(builder)` for a log; `setEnabled(false)` from the next frame; a section left open throws `IllegalStateException`; the time that passed, so a present waiting for the screen counts

## Draw over the game what the collision sees of a tile map and what a level holds: solid sides, floors, cell marks, areas, paths, entries, checkpoints, exits, with their names

- Module: `debug` (`tilemap`, `level`, `physics`, `render-api`, `camera`)
- Types: `WorldDrawing`, `TileCollisionDrawing`, `LevelMarkersDrawing`, `TileMap`, `TileMarks`, `Level`, `CameraView`, `Shapes`, `CommandBuffer`
- Example: `DebugTilesExample`
- Since: 11.0.0

`new TileCollisionDrawing(map, marks, shapes, font)` (`marks` a `TileMarks` or `null`; or `(tiles, tileSize, marks, shapes, font)` with a `TileShapes` of the game) and `new LevelMarkersDrawing(level, shapes, font)` (or `(level, offsetX, offsetY, shapes, font)` for a level placed elsewhere). `setFamilies(mask)`: `SIDES`, `FLOORS`, `PLATFORMS`, `MARKS`, `NAMES` for a map, `AREAS`, `PATHS`, `ENTRIES`, `CHECKPOINTS`, `EXITS`, `NAMES` for a level, all on by default, `0` for nothing; `setColor(family, argb)`, `setMarkColor(mark, argb)`, `setMarkNames(String[])`. Each frame, after the world, `drawing.draw(commands, view, frameWidth, frameHeight, alpha)` with the `CameraView` sampled for the frame

## Add light or darken with an image: glows, fire, sparks, shadows, light maps

- Module: `render-api`
- Types: `BlendMode`, `CommandBuffer`, `RenderCommand`
- Example: `GlowExample`
- Since: 11.0.0

After `add(...)` and its other setters, `blend(BlendMode.ADDITIVE)` adds the color of the entry times its opacity to the frame: it brightens, and overlapping glows add up; `blend(BlendMode.MULTIPLY)` darkens it: white leaves the frame unchanged, black at full opacity makes it black. Without `blend` an entry is `BlendMode.NORMAL`. Tint the glow image for the color of the light and fade it with `alpha`. The mode never changes the drawing order (layer, then the order added), and every renderer draws the same

## Draw one sprite with a shader of the game: a hit flash, a dissolve, an outline, a distortion

- Module: `render-api`, `graphics` (`render-awt`, `render-opengl`; tests: `test-support`)
- Types: `CustomShader`, `CpuShader`, `ShaderInput`, `Material`, `FilterParameter`, `Sprite`, `Skeleton`, `RenderBackend`
- Example: `DissolveExample`
- Since: 11.0.0

Implement `CustomShader`: `getFragmentShader()` the key of a file with one function `vec4 shade(vec2 pixel, vec4 color)` (straight alpha; it may call `texel(pixel)`, `pictureSize()` and `detail(coord)`, and read each parameter by its name; neither `#version`, `main` nor precision line), `getCpuShader()` the same in Java for `render-awt`, `getParameters()`. Give the files with `LaunchOptions.withShaders(resources)`, then once `context.getRenderer().registerShader(shader)`; `prepareShader(shader)` compiles it while loading and is `false` when the entries are drawn without it. `Material material = new Material(shader)`; each frame `material.setValue(name, value)`, then `sprite.setMaterial(material)`, `skeleton.setMaterial(material)` or `commands.add(...).material(material)`, which copies the values; `setDetail(texture)` a second texture (a noise, a mask). The tint, the opacity and the blend mode apply after the shader; the time is a parameter of the game. An outline needs an empty border in the picture

## Bend a picture: a flag, a cape, water, a rope, a road, a ground in perspective with a palette per line

- Module: `render-api`
- Types: `Mesh`, `CommandBuffer`, `WrapMode`
- Example: `FlagExample`, `GroundExample`
- Since: 11.0.0

`Mesh mesh = Mesh.grid(columns, rows, width, height)`, or `new Mesh(vertices, triangles)` with `addVertex(x, y, u, v)` and `addTriangle(a, b, c)`: places and points of the picture in pixels from the top left corner of the source rectangle. Each frame, before the entries, `mesh.setPosition(vertex, x, y)`, `setPicture(vertex, u, v)`, `setColor(vertex, argb)`; then `commands.add(...).position(x, y).mesh(mesh, WrapMode.CLAMP)` (`REPEAT` to repeat the picture), with the pivot, the scale, the rotation, the tint and a material as any entry. The buffer keeps the reference until `clear()`: one mesh for each shape of a frame. With `raster(indexMap, linePalette)`, each pixel takes its color on its line of the frame: a mesh of one strip per line is a whole ground in perspective in one entry. No normal map on a mesh

## Draw into a texture and show it: a minimap, a baked background, a mirror, tracks on the ground

- Module: `render-api`
- Types: `TextureStore`, `RenderBackend`, `CommandBuffer`, `TargetCommands`
- Example: `MinimapExample`
- Since: 11.0.0

`int target = renderer.getTextureStore().createTarget(width, height)`, transparent; a `CommandBuffer` of that logical size; in the render callback before the present, `renderer.draw(target, drawing)` when the content changed or `renderer.isDrawn(target)` is `false` (`isDrawn` is `false` again after a phone took the graphics context away), `drawOver` to add to what it holds; then `commands.add(target, 0, 0, width, height)` as any texture; `release(target)` at the end. Refused in the drawing: stages, guard band, rasters, line tables

## Draw lines, rectangles, circles and polygons: debug boxes, ranges, paths, frames, bars, a field of view

- Module: `render-api`
- Types: `Shapes`, `CommandBuffer`
- Example: `DebugShapesExample`
- Since: 11.0.0

`new Shapes(backend.getTextureStore())`: keep it for the game and `close()` it at the end. The style applies to the shapes drawn after it, chained: `color(argb)`, `width(pixels)` (lines and outlines, 1), `layer(layer)`, `blend(mode)`. Then `line(commands, x1, y1, x2, y2)`, `fillRectangle(commands, x, y, width, height)`, `rectangle(...)`, `fillCircle(commands, x, y, radius)`, `circle(...)`, `fillPolygon(commands, x1, y1, x2, y2, ...)`, `polygon(...)` (convex or not, closed by itself; keep the array of a polygon that moves); outlines are drawn inside the shape. `fillRectangle` returns the commands to chain a field of its entry (`.alpha(0.5F)`), but an empty rectangle adds no entry and the field would change the one before it. A shape covers the pixels whose center is inside it: a horizontal line of width 1 at `y + 0.5` covers the row `y`

## Draw the world zoomed under a heads-up display at its own size (a strategy or hack and slash view)

- Module: `render-api`, `camera`
- Types: `Viewport`, `CommandBuffer`, `RenderCommand`, `RenderStage`, `Camera`
- Example: `ZoomedViewExample`
- Since: 11.0.0

`commands.setViewport(new Viewport(x, y, width, height, zoom))` multiplies by `zoom` the position and size of the entries added after it, from the top-left corner of the viewport, and the lights under it; the clip stays the rectangle in frame pixels, and tiles meet without seams at any zoom. Then `commands.resetViewport()` and draw the heads-up display, a menu or a cursor at their own size. The view shows `width / zoom` by `height / zoom` pixels: draw the tile map for that area, rounded up; a pointer at `(fx, fy)` is at `((fx - x) / zoom, (fy - y) / zoom)` of it. With a `Camera`, the zoom is `getScale()` of the `CameraView` over the pixels per meter at zoom 1. Create a `Viewport` only when the zoom changes. Entries drawn through a line table and the effect stages are not zoomed

## Draw detailed art smoothly under a zoom, without jagged or flickering lines

- Module: `render-api`, `graphics`
- Types: `TextureStore`, `TextureSampling`, `ImageCache`
- Example: `SmoothTextureExample`
- Since: 11.0.0

`textures.create(width, height, argb, TextureSampling.SMOOTH)`, the same last argument for `createFrom` and `createTarget`; for image files `cache.setSmooth(true)` before loading them, then `false`. Sharp by default: keep it for pixel art. Prefer sides that are powers of two (256, 512): the web and old phones reduce only those. Give a smooth normal map to a smooth picture, and do not pack in a page the images a view zooms out on. Line tables, rasters and tile map chunks stay sharp

## Launch a game in a desktop window, AWT or OpenGL, from its options and the factory of its first scene, with its devices, its sounds and its saves

- Module: `launcher-desktop`, `launcher-awt`, `launcher-lwjgl` (desktop only), `composition`
- Types: `DesktopLauncher`, `AwtLauncher`, `LwjglLauncher`, `LaunchOptions`, `GameFactory`, `GameContext`, `GameLaunch`
- Example: `MovingRectangleDesktop`, `MovingRectangleLwjgl`, `LaunchExample`
- Since: 11.0.0

`DesktopLauncher.launch(LaunchOptions.of("My game", 320, 180), context -> new MyScene(context), args)` is the whole `main`, on the main thread: OpenGL where it is available, else AWT, forced by the argument `--awt`; it returns once the window is closed and everything is released. For one window only: `AwtLauncher.launch(options, factory)`, or `LwjglLauncher.launch(options, factory)` (`-XstartOnFirstThread` on macOS). Options, by copies: `withIcon`, `withDisplay(request)`, `withUpdateRate(hz)`, `withLoop(config)`, `withStorage("my-game"[, limit])` (a name of `[a-z][a-z0-9_-]*`; without one the saves stay in memory; the largest save, 1 MiB by default), `withGamepads(false)`, `withCommandCapacity(entries)` (1,024: the entries of the busiest frame), `withShaders(resources)`, `withLog`. In the factory: `context.addInput(state)` attaches the keyboard, the mouse and every gamepad to an input state and advances it at each step, so no scene calls `advance()` (several players: `getDevice()`, `getGamepads()`); `getAudio()` (silent without a sound device), `getSaves()`, `getRenderer()`, `getPlatform()`, `getWiring()` (commands, scenes, loop), `onClose(task)`. Return the first scene, or `null` after `flow.start(context, wiring.getScenes(), wiring.getLoop())`. Test the whole game headless with `GameLaunch` (`LaunchExampleTest`). Import `lionengine-bom` for the versions of the modules

## Launch a game on Android from its options and its first scene, with its devices, its sounds and its saves

- Module: `launcher-android`, `composition`
- Types: `GameActivity`, `LaunchOptions`, `GameContext`
- Example: `MovingRectangleAndroid`, `DesertRunAndroid`, `SoundCheckAndroid`, `TouchTargetsAndroid`
- Since: 11.0.0

Extend `GameActivity`: `createOptions()` gives the options (`withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))`, `withLog(new Log(new AndroidLogSink()))`), `create(context)` the first scene, as the factory of the desktop does. It creates the platform, the OpenGL ES renderer, the keys, touches and gamepads, the audio backend and the saves in the private files folder (`withStorage` turns them on, with their largest size as its second argument; `withGamepads` is ignored), gives the renderer the shader files of `withShaders`, and releases everything at each `onDestroy`; an activity created again starts a new game. The title and the icon come from the manifest, which declares `android:configChanges` as in the next Android row; no `onPause` or `onResume` code

## Launch a game on iOS from its options and its first scene, with its devices, its sounds and its saves

- Module: `launcher-ios`, `platform-ios`, `input-ios`, `audio-ios`, `graphics-ios`, `composition`
- Types: `GameApplication`, `IosPlatform`, `IosLogSink`, `IosInput`, `IosAudioBackend`, `CoreGraphicsDecoder`, `LaunchOptions`, `GameContext`
- Example: `IosExamples`
- Since: 11.0.0

Extend `GameApplication`: `createOptions()` gives the options (`withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))`, `withLog(new Log(new IosLogSink()))`), `create(context)` the first scene, and `main` calls `launch(arguments, MyGame.class)`. Files come from `ClassPathProvider`; a JPEG needs `cache.setDecoder("jpg", new CoreGraphicsDecoder())`. The application is built by the Gradle build `ios/` with RoboVM, on macOS; `iosCheck` tells on any system what the class library of iOS lacks. A game that stops its loop starts again

## Launch a game in a web page from its options and its first scene, with its devices, its sounds, its files and its saves

- Module: `launcher-web`, `platform-web`, `resources-web`, `graphics-web`, `input-web`, `audio-web`, `composition`
- Types: `WebLauncher`, `WebPlatform`, `WebLogSink`, `WebFiles`, `WebSaves`, `WebInput`, `WebAudioBackend`, `BrowserImageDecoder`, `LaunchOptions`, `GameFactory`
- Example: `WebExamples`
- Since: 11.0.0

`WebLauncher.launch(options, factory)` in `main` runs the game in the canvas `game` of the page and returns once it stopped (`withLog(new Log(new WebLogSink()))` for the console). Files: `WebFiles.open("assets")` reads the index of a folder beside the page, `preload(WebLauncher::showProgress)` loads all of it, then `new Resources(files)`; a JPEG needs `cache.setDecoder("jpg", new BrowserImageDecoder())`. The saves of `withStorage` go to the storage of the browser. The application is built by the Gradle build `web/` with TeaVM, whose task `webPage` writes the page; a class or method its Java library lacks fails this build

## Create the platform of a desktop window without a launcher

- Module: `platform-awt`, `render-awt`
- Types: `AwtPlatform`, `AwtRenderBackend`, `AwtSurface`
- Example: `DesertRunDesktop`
- Since: 11.0.0

A game first takes a launcher (row above). Create the `AwtPlatform` with the logical frame size, the display request and the log sink; create the `AwtRenderBackend` with the platform and give both to a `GameWiring` (`composition`), whose `start(scene)` calls `platform.start(loop, inbox)`: it opens the window, runs the loop on the thread `lionengine-runtime` and returns when the window is closed (a loop failure is rethrown); the request is `DisplayRequest.of(ScreenMode.WINDOWED)` with its `with` methods; sizes in device pixels; every screen mode; needs a display

## Create the platform of a desktop window drawn with OpenGL without a launcher

- Module: `platform-lwjgl`, `render-opengl`
- Types: `LwjglPlatform`, `GlRenderBackend`, `GlContext`
- Example: `InputLwjgl`, `DepthLwjgl`
- Since: 11.0.0

A game first takes `LwjglLauncher` (row above). On the main thread (macOS: the JVM option `-XstartOnFirstThread`): `LwjglPlatform.isAvailable(logSink)` tells whether the machine allows it, the reason logged; `new LwjglPlatform(width, height, request, logSink)`, `new GlRenderBackend(platform)` (or `(platform, resources)` with the shader files), both given to a `GameWiring`, whose `start(scene)` returns when the window is closed. The keyboard and mouse come from `GlfwInput`, the gamepads from `SdlGamepads`. A custom filter shader is written in the subset of GLSL ES 1.00 that `#version 100` and `#version 120` both accept. One LWJGL platform per process. JVM options: none on Java 21; on a later JDK `-Djdk.util.jar.version=21` (without it LWJGL allocates at each call) and `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` (no JDK warning)

## Run the game on Android in an activity of its own, drawn with OpenGL ES 2.0

- Module: `platform-android`, `render-opengl`
- Types: `AndroidPlatform`, `AndroidLogSink`, `GlRenderBackend`, `GlContext`, `Gl`
- Example: `DisplayModesAndroid`
- Since: 11.0.0

A game first extends `GameActivity` (row above). In `onCreate`: `new AndroidPlatform(this, width, height, request, new AndroidLogSink())`, `new GlRenderBackend(platform)` attached to it, the scenes and the loop wired as on the desktop, then `platform.start(loop, loop.getInbox())`, which returns at once; the loop runs on the GL thread. The activity forwards nothing; it declares `android:configChanges` (`orientation|screenSize|smallestScreenSize|screenLayout|density|fontScale|uiMode|colorMode|keyboard|keyboardHidden|navigation|touchscreen|locale|layoutDirection`) and releases its scenes in `onDestroy` after `super.onDestroy()`. The back key is a close request. A custom filter shader may declare `u_source`, `u_sourceSize`, `u_outputSize`, `u_time` and `v_texCoord`

## Choose the screen mode, the refresh rate and the filters on Android

- Module: `platform-android`, `render-opengl`, `platform-api`, `render-hqx` (optional)
- Types: `AndroidPlatform`, `DisplayRequest`, `DisplayMode`, `DisplayListener`, `GlRenderBackend`, `OutputFilter`
- Example: `DisplayModesAndroid`
- Since: 11.0.0

On `context.getPlatform()` in a `GameActivity`: `platform.getDisplayModes()` lists the modes of the device; `platform.apply(platform.getDisplayRequest().withScreenMode(ScreenMode.FULL_SCREEN).withDisplayMode(mode).withFilters(List.of(OutputFilter.HQ2X, OutputFilter.CRT)))` asks for the nearest one at the next frame boundary. The device may keep another mode (battery saver, heat): `getEffectiveResult()` and the display listeners tell the one in effect. `WINDOWED` shows the system bars; the surface stays clear of the display cutout. `HQ2X` needs `backend.registerHqx(new HqxTable())` of `render-hqx`
