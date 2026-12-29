# Platform and rendering

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Test a game without a window: run frames, post platform events, read the display state

- Module: `test-support` (test scope), `platform-api`
- Types: `HeadlessGame`, `HeadlessPlatform`, `RecordingBackend`, `RecordedCommand`, `Platform`, `PlatformEvent`, `CloseListener`, `FocusListener`, `LifecycleListener`, `PresentationGeometry`, `EffectiveResult`
- Example: `HeadlessGameTest`, `MovingRectangleTest`
- Since: 11.0.0

`HeadlessGame game = new HeadlessGame(width, height, scenes, scenes)` (or with a `LoopConfig`) wires the platform, a `RecordingBackend` and a loop on a controllable clock; `game.start()` runs the first frame, which updates nothing, then `game.run(n)` gives exactly `n` updates and `n` renders; `getPlatform()`, `getLoop()`, `getClock()`, `getBackend()` (ADR-0459). By hand: `new HeadlessPlatform(width, height)`, started with the loop and its inbox, then `iterate()` one frame at a time; `post(kind)` and `resize(width, height)` act as the platform's threads; background pauses and foreground resumes at the next frame boundary, then reaches the `LifecycleListener`s (`false`, then `true`; the same on every platform, on Android the background before `onPause` returns, ADR-0146); a close stops the loop unless a listener vetoes it; focus gained and lost reach the `FocusListener`s; a resize never changes the logical frame; the `RecordingBackend` attached reads each presented frame (it keeps them all; a test that plays a game for minutes calls `keepLastFrames(count)`, at least `1`, to keep the last ones only: the frames keep their indexes, `getFrameCount()` still counts every frame presented and a dropped frame is refused with `IndexOutOfBoundsException`, ADR-0396), and refuse a filter at its preparation, as a graphics driver does, with `refuse(filter)` (REQ-TEST-001, REQ-PLATFORM-002, ADR-0121, ADR-0479)

## Draw with render commands: textures, positions, layers, viewports

- Module: `render-api`
- Types: `CommandBuffer`, `RenderBackend`, `TextureStore`, `Viewport`
- Example: `MovingRectangle`
- Since: 11.0.0

The application attaches the backend to the platform before the start; textures are created from `int[]` ARGB pixels through the backend's `TextureStore` and released by their owner; each frame the render callback clears the buffer, renders the scenes (`add(texture, source rectangle)` then `position`, `scale`, `rotation`, `pivot`, `tint`, `alpha`, `layer` on that entry) and presents it; positions are logical-frame pixels of the pivot, rotation in degrees counter-clockwise; scale, then rotation, then translation about the pivot; presented by layer then submission order; every backend applies the tint and the alpha (ADR-0479); no allocation once the buffer fits the busiest frame (REQ-SPRITE-010, REQ-SPRITE-004)

## Capture the frame presented last, for a screenshot or a test

- Module: `render-api` (`render-awt`, `render-opengl`)
- Types: `RenderBackend`, `FrameSource`
- Example: `ScreenshotExample`, `ScreenshotDesktop`
- Since: 11.0.0

In the render callback, after `present` and before the next one: `backend.capture(FrameSource.LOGICAL, pixels)` (the logical frame, logical size) or `FrameSource.SURFACE` (the surface as presented, its size at the last present, with the bars and filters); the caller's `int[]` of at least width × height receives opaque `0xAARRGGBB`, row-major from the top-left, stride the width, the texture layout; `null` or a short array is an `IllegalArgumentException`, before the first present or after a lost GPU context an `IllegalStateException`; a backend without pixels (the recording backend of `test-support`) throws `UnsupportedOperationException`; nothing allocated after the first capture of a source at a size; a GPU capture waits for the frame, so capture on a request, not every frame; the contract checks are in `RenderBackendContract` of the `render-api` test JAR (REQ-FE-004, ADR-0199)

## Show a debug overlay: frame times and rate, draw calls, memory and allocation per frame, collision shapes, the last log lines

- Module: `debug` (`render-api`, `render-awt`, `render-opengl`)
- Types: `DebugOverlay`, `FrameStats`, `LogConsole`, `DebugLine`, `WorldDrawing`, `CollisionBoxes`, `BodyOutlines`, `AllocationCounter`, `RenderBackend`
- Example: `DebugOverlayExample`, `DebugOverlayDesktop`
- Since: 11.0.0

`stats.step()` in each update and `stats.frame(unscaledDeltaSeconds)` in the render callback; `log.setSink(console = new LogConsole(log.getSink()))`, restored with `log.setSink(console.getNext())`; `new DebugOverlay(font, shapes, stats, console)` (`console` may be `null`), `overlay.draw(commands, backend)` last in the frame, on the layer `Integer.MAX_VALUE`, shown and hidden by the game (`setVisible`, no engine key); `overlay.addLine(target -> target.append("state ").append(state))` adds a line of the game under the statistics (a `DebugLine`, asked at each drawing; the bounces in the example); `backend.getDrawCalls()` is `-1` when the backend does not count; `setAllocationCounter` with a counter of the game (the desktop example gives `JdkAllocationCounter`, none on Android); in the package `debug.drawing`, `new CollisionBoxes(world, transformables, collidables, shapes)` (a box as a rectangle, a circle as a circle) and `new BodyOutlines(world, transformables, bodies, shapes)` (the rigid bodies of `dynamics` around their center of mass at their angle, ADR-0377), created once, are two `WorldDrawing`s: `draw(commands, view, frameWidth, frameHeight, alpha)` returns the commands added, `setFamilies(SOLIDS | TRIGGERS)` and `setColor(family, argb)`; developer text in English, not localized; the overlay, the console and the boxes allocate nothing per frame; the console calls the next sink outside its lock, so a sink shared by threads accepts concurrent calls (ADR-0215, ADR-0467, ADR-0477)

## Find what takes the time of a frame: a profiler of the systems and of the parts of a frame

- Module: `debug`, `ecs`, `composition`
- Types: `Profiler`, `DebugOverlay`, `SystemListener`, `World`, `LoopHook`
- Example: `DebugOverlayDesktop`
- Since: 11.0.0

`profiler = new Profiler()`; `world.setSystemListener(profiler)` measures each system, named after its class or by `profiler.setName(system, name)`; `profiler.begin("ai")` and `profiler.end()` around a part of the game, in the section that is open, the name a constant; the parts of a frame from a `LoopHook`: begin and end the update in `beforeStep` and `afterStep`, begin the drawing in `beforeRender`, end it and begin the present in `beforePresent`, end it then call `profiler.frame()` in `afterRender`; `overlay.setProfiler(profiler)` shows the sections as a tree, mean and longest time over the last 60 frames and calls of the last one, or `profiler.write(builder)` for a log; `setEnabled(false)` from the next frame; a section left open throws `IllegalStateException`; the time that passed, so a present waiting for the screen counts (REQ-DEBUG-006, ADR-0587)

## Draw over the game what the collision sees of a tile map and what a level holds: solid sides, floors, cell marks, areas, paths, entries, checkpoints, exits, with their names

- Module: `debug` (`tilemap`, `level`, `physics`, `render-api`, `camera`)
- Types: `WorldDrawing`, `TileCollisionDrawing`, `LevelMarkersDrawing`, `TileMap`, `TileMarks`, `Level`, `CameraView`, `Shapes`, `CommandBuffer`
- Example: `DebugTilesExample`
- Since: 11.0.0

`new TileCollisionDrawing(map, marks, shapes, font)` (`marks` a `TileMarks`, or `null`; or `(tiles, tileSize, marks, shapes, font)` with the `TileShapes` of the game given to its collision and the size of a cell in meters) and `new LevelMarkersDrawing(level, shapes, font)` (or `(level, offsetX, offsetY, shapes, font)` for a level placed elsewhere than the origin, in meters, as the second level of the example) over the shapes and the font of the overlay; `setFamilies(mask)` with the bits `SIDES`, `FLOORS` (the slopes), `PLATFORMS` (the one-way tops), `MARKS`, `NAMES` (map) and `AREAS`, `PATHS`, `ENTRIES`, `CHECKPOINTS`, `EXITS`, `NAMES` (level), all on by default and one key each, `0` drawing nothing and reading nothing; `setColor(family, argb)`, and `setMarkColor(mark, argb)` and `setMarkNames(String[])` for the map; each frame, in the render callback after the world, `drawing.draw(commands, view, frameWidth, frameHeight, alpha)` for each `WorldDrawing` of a list, with the `CameraView` the game sampled for the frame (of the map, only the cells in view, one cell of margin), returning the commands added and allocating nothing in steady state (the buffers of the queries grow once when a view holds more than 512 cells); the names need the family of their marker

## Add light or darken with an image: glows, fire, sparks, shadows, light maps

- Module: `render-api`
- Types: `BlendMode`, `CommandBuffer`, `RenderCommand`
- Example: `GlowExample`
- Since: 11.0.0

After `add(...)` and its other setters, `blend(BlendMode.ADDITIVE)` adds the color of the entry times its opacity to the frame (`d' = min(255, d + s × a)`: it brightens, never darkens, and overlapping glows add up); `blend(BlendMode.MULTIPLY)` darkens the frame by it (`d' = d × (1 − a + a × s / 255)`: white leaves the frame unchanged, black at full opacity makes it black); an entry without `blend` is `BlendMode.NORMAL`, drawn over the frame; `s` is the texel times the tint, `a` the texel alpha times the tint alpha times `alpha`; the frame stays opaque; tint the glow image for the color of the light and use `alpha` to fade it; the mode never changes the drawing order (layer, then the order added); every backend draws every mode with the same pixels (2 units per channel at most between the CPU and the GPU); for backend authors, `RenderCommand.getBlend()` reads it; `null` is an `IllegalArgumentException`, `blend` before any entry an `IllegalStateException`; nothing allocated (REQ-SPRITE-014, ADR-0196)

## Draw one sprite with a shader of the game: a hit flash, a dissolve, an outline, a distortion

- Module: `render-api`, `graphics` (`render-awt`, `render-opengl`; tests: `test-support`)
- Types: `CustomShader`, `CpuShader`, `ShaderInput`, `Material`, `FilterParameter`, `Sprite`, `Skeleton`, `RenderBackend`
- Example: `DissolveExample`
- Since: 11.0.0

Implement `CustomShader`: `getFragmentShader()` the key of a file with one function `vec4 shade(vec2 pixel, vec4 color)` (straight alpha; it may call `texel(pixel)`, `pictureSize()` and `detail(coord)`, and read each parameter by its name; neither `#version`, `main` nor precision line), `getCpuShader()` the same in Java for `render-awt`, `getParameters()`. Give the files with `LaunchOptions.withShaders(resources)`, then once `context.getRenderer().registerShader(shader)`; `prepareShader(shader)` compiles it while loading and is `false` when the entries are drawn without it. `Material material = new Material(shader)`; each frame `material.setValue(name, value)`, then `sprite.setMaterial(material)`, `skeleton.setMaterial(material)` or `commands.add(...).material(material)`, which copies the values; `setDetail(texture)` a second texture (a noise, a mask). The tint, the opacity and the blend mode apply after the shader; with a raster (`commands.raster(...)`, `sprite.setRaster(...)`), the shader reads the colors of the line palette; the time is a parameter of the game. An outline needs an empty border in the picture (ADR-0581, ADR-0618, REQ-SPRITE-020)

## Bend a picture: a flag, a cape, water, a rope, a road, a ground in perspective with a palette per line

- Module: `render-api`
- Types: `Mesh`, `CommandBuffer`, `WrapMode`
- Example: `FlagExample`, `GroundExample`
- Since: 11.0.0

`Mesh mesh = Mesh.grid(columns, rows, width, height)`, or `new Mesh(vertices, triangles)` with `addVertex(x, y, u, v)` and `addTriangle(a, b, c)`: places and points of the picture in pixels from the top left corner of the source rectangle. Each frame, before the entries, `mesh.setPosition(vertex, x, y)`, `setPicture(vertex, u, v)`, `setColor(vertex, argb)`; then `commands.add(...).position(x, y).mesh(mesh, WrapMode.CLAMP)` (`REPEAT` to repeat the picture), with the pivot, the scale, the rotation, the tint and a material as any entry. The buffer keeps the reference until `clear()`: one mesh for each shape of a frame. With `raster(indexMap, linePalette)`, each pixel takes its color on its line of the frame: a mesh of one strip per line is a whole ground in perspective in one entry. No normal map on a mesh (ADR-0582, ADR-0618, REQ-SPRITE-021)

## Draw into a texture and show it: a minimap, a baked background, a mirror, tracks on the ground

- Module: `render-api`
- Types: `TextureStore`, `RenderBackend`, `CommandBuffer`, `TargetCommands`
- Example: `MinimapExample`
- Since: 11.0.0

`int target = renderer.getTextureStore().createTarget(width, height)`, transparent; a `CommandBuffer` of that logical size; in the render callback before the present, `renderer.draw(target, drawing)` when the content changed or `renderer.isDrawn(target)` is `false` (`isDrawn` is `false` again after a phone took the graphics context away), `drawOver` to add to what it holds; then `commands.add(target, 0, 0, width, height)` as any texture; `release(target)` at the end. Refused in the drawing: stages, guard band, rasters, line tables (ADR-0583, REQ-SPRITE-022)

## Draw lines, rectangles, circles and polygons: debug boxes, ranges, paths, frames, bars, a field of view

- Module: `render-api`
- Types: `Shapes`, `CommandBuffer`
- Example: `DebugShapesExample`
- Since: 11.0.0

`new Shapes(backend.getTextureStore())` owns a texture of one white pixel: keep it for the game and `close()` it at the end (drawing after is an `IllegalStateException`); the style applies to the shapes drawn after it: `color(argb)` (opaque white by default, its alpha the opacity), `width(pixels)` (lines and outlines, 1), `layer(layer)` (0), `blend(mode)` (`NORMAL`), chained; then `line(commands, x1, y1, x2, y2)` (flat ends), `fillRectangle(commands, x, y, width, height)`, which returns the commands to chain a field of its one entry (`.alpha(0.5F)`, `DebugShapesExample.gauge`; do not chain on a rectangle that may be empty, such as a gauge at zero: it adds no entry, and the field changes the entry before it), `rectangle(...)` (the border inside the rectangle), `fillCircle(commands, x, y, radius)`, `circle(...)` (the ring inside the circle), `fillPolygon(commands, x1, y1, x2, y2, ...)` and `polygon(...)` (the border inside; the points in order, convex or not, closed by itself, even-odd rule, an array the game keeps for a polygon that moves); a shape covers the pixels whose center is inside it, left and top edges in, so a rectangle with whole coordinates covers exactly its width by its height and a horizontal line at `y + 0.5` of width 1 covers the row `y`; the entries follow the viewport of the buffer; every backend covers the same pixels (a pixel on the edge of a diagonal line may differ) and draws each pixel once; a shape of no area adds nothing; nothing allocated (REQ-SPRITE-015, ADR-0197, ADR-0483)

## Draw the world zoomed under a heads-up display at its own size (a strategy or hack and slash view)

- Module: `render-api`, `camera`
- Types: `Viewport`, `CommandBuffer`, `RenderCommand`, `RenderStage`, `Camera`
- Example: `ZoomedViewExample`
- Since: 11.0.0

`commands.setViewport(new Viewport(x, y, width, height, zoom))` (`zoom` finite and positive, `Viewport.NO_ZOOM` = 1, the four-argument constructor) draws the entries added after it with their position and size multiplied by `zoom` from the top-left corner of the viewport, and the lights of the lighting stages added under it (position, radius, height); the clip stays the viewport rectangle in frame pixels; sampling stays nearest, and entries on whole positions (tiles) meet without seams at any zoom (0.75, 1.25, 1.5 included); zoom 1 draws exactly as without a zoom. Then `commands.resetViewport()` and draw the heads-up display, a menu or a cursor at their own size. The zoomed view shows `width / zoom` by `height / zoom` pixels of its plane: draw the tile map for that area (`ceil(width / zoom)`, `ceil(height / zoom)`), and place the sprites in the same pixels; a pointer at the frame pixel `(fx, fy)` is at `((fx - x) / zoom, (fy - y) / zoom)` of the plane, then add the scroll and divide by the pixels per meter. With a `Camera`, the render zoom is `getScale()` of the `CameraView` sampled for the frame over the pixels per meter of zoom 1, the scroll the whole map pixel at the top-left corner of the view. Create a new `Viewport` only when the zoom changes, so a steady frame allocates nothing. Not zoomed: entries drawn through a line table, the effect and line-scroll stages. A backend reads `RenderCommand.getViewportZoom()` and `RenderStage.getViewportZoom()` (ADR-0351).

## Launch a game in a desktop window, AWT or OpenGL, from its options and the factory of its first scene, with its devices, its sounds and its saves

- Module: `launcher-desktop`, `launcher-awt`, `launcher-lwjgl` (desktop only), `composition`
- Types: `DesktopLauncher`, `AwtLauncher`, `LwjglLauncher`, `LaunchOptions`, `GameFactory`, `GameContext`, `GameLaunch`
- Example: `MovingRectangleDesktop`, `MovingRectangleLwjgl`, `LaunchExample`
- Since: 11.0.0

`DesktopLauncher.launch(LaunchOptions.of("My game", 320, 180), context -> new MyScene(context), args)` is the whole `main`, on the main thread: OpenGL where `LwjglPlatform.isAvailable` says yes, else AWT, forced by the argument `--awt`, the other arguments ignored (ADR-0523, ADR-0536); `DesktopLauncher.isOpenGl(options, args)` tells which. It returns once the window is closed and everything is released, and throws the failure of the game; for one window only, `AwtLauncher.launch(options, factory)`, or `LwjglLauncher.launch(options, factory)` on the main thread (`-XstartOnFirstThread` on macOS, without which `DesktopLauncher` takes AWT). Options by copies: `withIcon`, `withDisplay(request)`, `withLoop(config)`, `withUpdateRate(hz)`, `withStorage("my-game")` (a name of `[a-z][a-z0-9_-]*`, at most 64 characters; without one the saves stay in memory), `withStorage("my-game", limit)` (the largest size of a save in bytes, 1 MiB by default, 16 MiB at most), `withGamepads(false)` (no gamepad opened, no class of SDL loaded; a game on `launcher-awt` alone then excludes the group `org.lwjgl` from that dependency and ships no native, ADR-0542), `withCommandCapacity(entries)` (the capacity of the command buffer of the frame, 1,024 by default: the entries of the busiest frame, so that the buffer never grows), `withShaders(resources)` (the shader files of the custom filters, which `LwjglLauncher` gives to its renderer and `AwtLauncher` ignores; example `CrtLwjgl`), `withLog`. In the factory: `context.addInput(state)` attaches the built-in device and every gamepad to one input state and has the wiring advance it, so no scene calls `advance()` (several players: `getDevice()`, `getGamepads()`), `getAudio()` (silent without a sound device, paused in the background, stopped at the end), `getSaves()` (a `SaveStore`, off when its folder cannot be used), `getRenderer()`, `getPlatform()`, `getWiring()` for the commands, the scenes and the loop, `onClose(task)` for what the scenes share. Return the first scene, or `null` after `flow.start(context, wiring.getScenes(), wiring.getLoop())`. Close order: scenes, sounds, `onClose` tasks (last added first), audio backend, gamepads. Headless test of the whole game: `new GameLaunch(options, platform, backend, clock)`, `start(factory)`, `close()` (`LaunchExampleTest`). The versions of the engine modules come from `lionengine-bom`, imported once in each build of a game. (REQ-PLATFORM-006, REQ-SCENE-001, ADR-0487, ADR-0490, ADR-0536, ADR-0542)

## Launch a game on Android from its options and its first scene, with its devices, its sounds and its saves

- Module: `launcher-android`, `composition`
- Types: `GameActivity`, `LaunchOptions`, `GameContext`
- Example: `MovingRectangleAndroid`, `DesertRunAndroid`, `SoundCheckAndroid`, `TouchTargetsAndroid`
- Since: 11.0.0

Extend `GameActivity`: `createOptions()` gives the options (`withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))`, `withLog(new Log(new AndroidLogSink()))`), `create(context)` the first scene, as the factory of the desktop does. It creates the platform, the OpenGL ES renderer, the keys, touches and gamepads, the audio backend and the saves in the private files folder (`withStorage` turns them on, with their largest size as its second argument; `withGamepads` is ignored), gives the renderer the shader files of `withShaders`, and releases everything at each `onDestroy`; an activity created again starts a new game. The title and the icon come from the manifest, which declares `android:configChanges` as in the next Android row; no `onPause` or `onResume` code (REQ-PLATFORM-006, ADR-0487, ADR-0490)

## Launch a game on iOS from its options and its first scene, with its devices, its sounds and its saves

- Module: `launcher-ios`, `platform-ios`, `input-ios`, `audio-ios`, `graphics-ios`, `composition`
- Types: `GameApplication`, `IosPlatform`, `IosLogSink`, `IosInput`, `IosAudioBackend`, `CoreGraphicsDecoder`, `LaunchOptions`, `GameContext`
- Example: `IosExamples`
- Since: 11.0.0

Extend `GameApplication`: `createOptions()` gives the options (`withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))`, `withLog(new Log(new IosLogSink()))`), `create(context)` the first scene, and `main` calls `launch(arguments, MyGame.class)`. Files come from `ClassPathProvider`; a JPEG needs `cache.setDecoder("jpg", new CoreGraphicsDecoder())`. The application is built by the Gradle build `ios/` with RoboVM, on macOS; `iosCheck` tells on any system what the class library of iOS lacks. A game that stops its loop starts again (REQ-PLATFORM-008, ADR-0543)

## Launch a game in a web page from its options and its first scene, with its devices, its sounds, its files and its saves

- Module: `launcher-web`, `platform-web`, `resources-web`, `graphics-web`, `input-web`, `audio-web`, `composition`
- Types: `WebLauncher`, `WebPlatform`, `WebLogSink`, `WebFiles`, `WebSaves`, `WebInput`, `WebAudioBackend`, `BrowserImageDecoder`, `LaunchOptions`, `GameFactory`
- Example: `WebExamples`
- Since: 11.0.0

`WebLauncher.launch(options, factory)` in `main` runs the game in the canvas `game` of the page and returns once it stopped (`withLog(new Log(new WebLogSink()))` for the console). Files: `WebFiles.open("assets")` reads the index of a folder beside the page, `preload(WebLauncher::showProgress)` loads all of it, then `new Resources(files)`; a JPEG needs `cache.setDecoder("jpg", new BrowserImageDecoder())`. The saves of `withStorage` go to the storage of the browser. The application is built by the Gradle build `web/` with TeaVM, whose task `webPage` writes the page; a class or method its Java library lacks fails this build (REQ-PLATFORM-009, ADR-0545)

## Create the platform of a desktop window without a launcher

- Module: `platform-awt`, `render-awt`
- Types: `AwtPlatform`, `AwtRenderBackend`, `AwtSurface`
- Example: `DesertRunDesktop`
- Since: 11.0.0

A game first takes a launcher (row above). Create the `AwtPlatform` with the logical frame size, the display request and the log sink; create the `AwtRenderBackend` with the platform and give both to a `GameWiring` (`composition`), whose `start(scene)` calls `platform.start(loop, inbox)`: it opens the window, runs the loop on the thread `lionengine-runtime` and returns when the window is closed (a loop failure is rethrown); the request is `DisplayRequest.of(ScreenMode.WINDOWED)` with its `with` methods; sizes in device pixels; every screen mode; needs a display (REQ-PLATFORM-001, REQ-FE-003)

## Create the platform of a desktop window drawn with OpenGL without a launcher

- Module: `platform-lwjgl`, `render-opengl`
- Types: `LwjglPlatform`, `GlRenderBackend`, `GlContext`
- Example: `InputLwjgl`, `DepthLwjgl`
- Since: 11.0.0

A game first takes `LwjglLauncher` (row above). On the main thread (on macOS the first thread, JVM option `-XstartOnFirstThread`): `LwjglPlatform.isAvailable(logSink)` tells, before anything is created, whether the display, the natives and the driver allow it, the reason logged (ADR-0523); `new LwjglPlatform(width, height, request, logSink)`, `new GlRenderBackend(platform)` (or `(platform, resources)` with the shader files of the game), both given to a `GameWiring` as with `AwtPlatform`, whose `start(scene)` calls `platform.start(loop, inbox)` on the same thread: a GLFW window with an OpenGL 2.1 context opens, the loop runs on that thread, and `start` returns when the window is closed (a loop failure is rethrown; close the wiring after it). Sizes in device pixels; `WINDOWED` (with the window size of the request), `FULL_WINDOW` and `FULL_SCREEN` (exclusive on the primary monitor at the listed display mode nearest to the request, the desktop mode back when leaving it or closing, ADR-0127); `getDisplayModes()` the video modes GLFW lists for the primary monitor; vertical synchronization, frames paced at the refresh rate of the mode in effect. `GlContext.getShadingLanguageVersion()` is `120`: a custom filter shader is written in the subset of GLSL ES 1.00 that `#version 100` and `#version 120` both accept. `GlRenderBackend` implements `NONE`, `BILINEAR`, `HQ2X` (its `Scale2x` stand-in, ADR-0144), `CRT` and the custom filters with a fragment shader. One LWJGL platform per process; the keyboard and mouse through `GlfwInput` of `input-glfw` (example `InputLwjgl`), the gamepads through `SdlGamepads` beside it (example `GamepadLwjgl`); No other JVM option on a Java 21 runtime; on a later one `-Djdk.util.jar.version=21` (the JNI bindings of LWJGL, which allocate nothing) and `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` (no JDK warning) (ADR-0393; the natives of Linux x64, arm64 and arm32, macOS x64 and arm64, Windows x64, arm64 and x86) (REQ-PLATFORM-001, REQ-FE-002, REQ-DISPLAY-003, ADR-0124, ADR-0127)

## Run the game on Android in an activity of its own, drawn with OpenGL ES 2.0

- Module: `platform-android`, `render-opengl`
- Types: `AndroidPlatform`, `AndroidLogSink`, `GlRenderBackend`, `GlContext`, `Gl`
- Example: `DisplayModesAndroid`
- Since: 11.0.0

A game first extends `GameActivity` (row above). In the activity's `onCreate`, on the main thread: `new AndroidPlatform(this, width, height, request, new AndroidLogSink())`, `new GlRenderBackend(platform)` attached to it, the scenes and the loop wired as on the desktop, then `platform.start(loop, loop.getInbox())`, which returns at once; the loop runs on the GL thread. The game keeps its own activity and forwards nothing; it declares `android:configChanges` (`orientation|screenSize|smallestScreenSize|screenLayout|density|fontScale|uiMode|colorMode|keyboard|keyboardHidden|navigation|touchscreen|locale|layoutDirection`) and releases its scenes in `onDestroy` after `super.onDestroy()`. every screen mode and the display modes of the device (example `DisplayModesAndroid`, ADR-0144); the back key is a close request; a custom filter shader may declare `u_source`, `u_sourceSize`, `u_outputSize`, `u_time` and `v_texCoord` (ADR-0114).

## Choose the screen mode, the refresh rate and the filters on Android

- Module: `platform-android`, `render-opengl`, `platform-api`, `render-hqx` (optional)
- Types: `AndroidPlatform`, `DisplayRequest`, `DisplayMode`, `DisplayListener`, `GlRenderBackend`, `OutputFilter`
- Example: `DisplayModesAndroid`
- Since: 11.0.0

On the platform of the activity, or `context.getPlatform()` in a `GameActivity`; `platform.getDisplayModes()` lists the modes of the device (the modes of the system in the orientation of the screen at the creation, the rate rounded to the hertz); `platform.apply(platform.getDisplayRequest().withScreenMode(ScreenMode.FULL_SCREEN).withDisplayMode(mode).withFilters(List.of(OutputFilter.HQ2X, OutputFilter.CRT)))` asks the system for the listed mode nearest to the request, applied at the next frame boundary; the device may keep another mode (battery saver, heat): `getEffectiveResult()` and the display listeners report the mode in effect, read again at each change of the display, with `"Display mode ... not applied by the system, ... in effect"` while it differs; `WINDOWED` shows the system bars and its window size is the one the system gives; the surface stays clear of the display cutout; `HQ2X` needs `backend.registerHqx(new HqxTable())` of `render-hqx` and is drawn on the GPU from a scale of 2, with the pixels of the CPU `Hqx` (REQ-DISPLAY-001 to REQ-DISPLAY-008, REQ-DISPLAY-011, REQ-FILTER-004, ADR-0144, ADR-0169, ADR-0567)
