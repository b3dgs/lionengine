# Display and output filters

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Offer screen modes and learn what the platform applied

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; Android: `platform-android`; tests: `test-support`)
- Types: `Platform`, `ScreenMode`, `DisplayRequest`, `EffectiveResult`, `DisplayListener`
- Example: `ScreenModeExample`
- Since: 11.0.0

`platform.isSupported(mode)` for `WINDOWED`, `FULL_WINDOW` (borderless over the monitor) and `FULL_SCREEN` (exclusive, desktop only where the system supports it); `platform.apply(platform.getDisplayRequest().withScreenMode(mode))` keeps every other setting. A request never fails and applies at the next frame boundary: an unsupported mode falls back (`FULL_SCREEN`, `FULL_WINDOW`, `WINDOWED`), reported as `degraded` with the reason. `addDisplayListener(listener)` hears each applied request and each change of the surface; `getEffectiveResult()` reads the current state. On Android `WINDOWED` shows the system bars and the full-screen modes hide them. Tests: `HeadlessPlatform.setScreenModeSupported`

## List display modes and request one

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; Android: `platform-android`; tests: `test-support`)
- Types: `Platform`, `DisplayMode`, `DisplayRequest`, `EffectiveResult`, `DisplayListener`
- Example: `DisplayModeExample`
- Since: 11.0.0

`platform.getDisplayModes()`: the modes of the default monitor (pixels, Hz, bits; `0` when unknown). `platform.apply(platform.getDisplayRequest().withScreenMode(ScreenMode.FULL_SCREEN).withDisplayMode(mode))` never fails: a mode that is not listed is replaced by the nearest one, reported as `degraded` with the reason. The mode changes only in `FULL_SCREEN`, and the desktop mode comes back when the window leaves it; on Android the system may keep another one, which is reported. Tests: `HeadlessPlatform.setDisplayModes`

## Turn the vertical synchronization on or off from a settings menu

- Module: `platform-api` (desktop: `platform-lwjgl`; tests: `test-support`)
- Types: `Platform`, `VerticalSync`, `DisplayRequest`, `EffectiveResult`
- Example: `VerticalSyncExample`
- Since: 11.0.0

`platform.apply(platform.getDisplayRequest().withVerticalSync(VerticalSync.OFF))`, or on the request of the `LaunchOptions`; `DEFAULT` is the choice of the platform. Offer it only where `platform.isVerticalSyncSupported` accepts `ON` and `OFF`: LWJGL has both, AWT `OFF` only, Android `ON` only; another request is degraded with its reason. `getEffectiveResult().effective().verticalSync()` is `ON` or `OFF`. The frame rate does not change

## Open the window at a chosen size and resize it

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; tests: `test-support`)
- Types: `DisplayRequest`, `WindowSize`, `EffectiveResult`, `DisplayListener`, `DisplayState`
- Example: `WindowSizeExample`
- Since: 11.0.0

`DisplayRequest.of(ScreenMode.WINDOWED).withWindowSize(new WindowSize(width, height))` at the creation, or `platform.apply(platform.getDisplayRequest().withWindowSize(size))`: the size of the window content in device pixels (`null`: the logical frame size), applied at the next frame boundary in `WINDOWED` only. It never changes the logical frame, which the scaling policy fits to the window. A size larger than the screen is reduced, reported as `degraded`; a system that sizes the window itself (Android) ignores it. Tests: `HeadlessPlatform.setWindowBounds`

## Switch the logical frame size between two scenes (a high resolution menu, a low resolution play)

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; `platform-android`; tests: `test-support`), `render-api`
- Types: `LogicalSize`, `Platform`, `CommandBuffer`, `DisplayState`
- Example: `LogicalSizeExample`
- Since: 11.0.0

Between two frames, `LogicalSize applied = platform.setLogicalSize(new LogicalSize(640, 480))`, then `commands.resize(applied.width(), applied.height())` (`GameWiring` resizes its own buffer). It applies at once: the geometry and the pointer follow, the renderer keeps its filters, and the window does not change. A size larger than both the surface and the size at the creation is refused and the current one returned: draw for the size applied

## Request output filters and learn which ones were applied

- Module: `platform-api`, `render-api`, `render-hqx` (optional, `HQ2X` and `HQ3X`) (desktop: `platform-awt`; tests: `test-support`)
- Types: `DisplayRequest`, `OutputFilter`, `FilterKind`, `RenderBackend`, `EffectiveResult`, `DisplayListener`, `Hqx`, `HqxRules`, `HqxTable`
- Example: `OutputFilterExample`
- Since: 11.0.0

A chain of at most one scaling filter (`OutputFilter.NONE`, `BILINEAR`, `HQ2X`, `HQ3X`), then post filters (`CRT`, custom ones): `platform.apply(platform.getDisplayRequest().withFilters(chain))`. A missing filter never fails: a scaling one falls back (`HQ3X`, `HQ2X`, `BILINEAR`, `NONE`), a post one is skipped, both reported in the `EffectiveResult`; ask `renderBackend.isSupported(filter)`. `HQ2X` and `HQ3X` need the optional module `render-hqx`: `context.getRenderer().registerHqx(new HqxTable())`, and a presentation scale of at least 2 and 3. The `CRT` is tuned by its parameters (`CrtExample`). Tests: `RecordingBackend(filters...)`

## Add a custom output filter

- Module: `render-api` (desktop: `render-awt`; tests: `test-support`)
- Types: `CustomFilter`, `CpuFilter`, `OutputFilter`, `FilterKind`, `RenderBackend`
- Example: `ScanlinesExample`
- Since: 11.0.0

Implement `CustomFilter`: an id `namespace:name` of kind `SCALING` or `POST`, a `CpuFilter` over packed `0xAARRGGBB` pixels for `render-awt` and/or a fragment shader `ResourceKey` for OpenGL, optional parameters (row below). `backend.register(filter)` at startup, then put it in the chain of a `DisplayRequest`; a backend without its implementation skips it, or falls back to `NONE` if it scales, and reports it. A `POST` filter also runs after a layer, on the frame drawn so far inside the viewport: `commands.effect(layer, filter)` after the entries, the layers above staying untouched (a sharp heads-up display over a blurred world). Tests: `RecordingBackend.getStages(index)`

## Light a scene with an ambient color and point lights after a layer

- Module: `render-api` (desktop: `render-awt`, `render-opengl`; Android: `render-opengl`; tests: `test-support`)
- Types: `CommandBuffer`, `RenderBackend`
- Example: `LightsExample`
- Since: 11.0.0

Each frame, after the world entries: `commands.lighting(layer, ambient)` (`0xRRGGBB`, `0xFFFFFF` leaves the frame unchanged, `0x000000` is darkness), then `commands.light(x, y, radius, color, intensity)` per light, in pixels of the current viewport (`intensity` `1` for the color as given). The frame drawn so far inside the viewport is multiplied by the sum of the ambient and the lights, each falling off to its radius; the layers above stay unlit (the heads-up display, glowing parts). `clear()` removes the lights. Tests: `RecordingBackend.getStages(index)`

## Cast shadows: stop the lights at a wall, a crate, a character, a door, or at the solid tiles of a map

- Module: `render-api`, `tilemap` (desktop: `render-awt`, `render-opengl`; phones and web: `render-opengl`; tests: `test-support`)
- Types: `Occluder`, `CommandBuffer`, `TileShadows`
- Example: `CaveExample`
- Since: 11.0.0

Once, a shape in pixels from its own origin, Y down: `Occluder.rectangle(x, y, width, height)`, or `new Occluder()` with `addOutline(x1, y1, x2, y2, ...)` (a solid, lit itself, its shadow behind it), `addLine(x1, y1, x2, y2)` (a thin wall) and `addFace(x1, y1, x2, y2)` (one side of a large solid, the solid on the right). Each frame, after `commands.lighting(...)` and its lights: `commands.occluder(shape, x, y[, degrees])`, and for a map one `TileShadows walls = new TileShadows(map)` per view, `walls.render(commands, x, y, width, height, margin)` with the rectangle given to `map.render` and a margin of the radius of the lights; a map drawn by a `TileLayoutView` takes `new TileShadows(view, wallHeight)`, the pixels the image of a wall rises over its cell, and `setWallHeight(tile, pixels)` for a wall of another height (`IsometricMapExample`). After `light(...)`: `.lightSize(pixels)` for a soft border (`0`, sharp, by default), `.lightShadows(false)` for a light that nothing stops. Change a shape before the entries of the frame only

## Give a drawn entry relief under the lights with a normal map, and a light its height

- Module: `render-api` (desktop: `render-awt`, `render-opengl`; Android: `render-opengl`; tests: `test-support`)
- Types: `CommandBuffer`, `TextureStore`
- Example: `LightsExample`
- Since: 11.0.0

Create the normal map as any texture (red right, green up, blue toward the viewer, the OpenGL convention of 2D normal-map tools); after `add(...)`, `.normalMap(texture)`, read with the source rectangle and the transform of the entry; after `light(...)`, `.lightHeight(height)` (pixels above the frame plane, half the radius by default). A `NORMAL` entry without normal map drawn over one is lit flat, an `ADDITIVE` or `MULTIPLY` one keeps the normal under it. A frame without normal maps costs nothing more

## Give a shader filter a vertex stage, the frame count and parameters the game tunes, and tune the CRT

- Module: `render-api` (desktop: `render-awt`, `render-opengl`; tests: `test-support`)
- Types: `FilterParameter`, `CustomFilter`, `CpuFilter`, `RenderBackend`, `OutputFilter`
- Example: `CrtExample`
- Since: 11.0.0

A `CustomFilter` returns `getVertexShader()` (a `.vert` `ResourceKey` reading `a_position`, `a_texCoord`; `null` by default) and `getParameters()` (`new FilterParameter(name, default, minimum, maximum)`, a GLSL name outside `gl_`, `u_`, `a_`, `v_`); the shaders may declare `uniform int u_frameCount` and one `uniform float` per parameter. `backend.setParameter(filter, name, value)` at any time, used from the next frame; `backend.getParameters(filter)`. The CRT: `backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name(), 0.3F)` (`CRT_SCANLINE`, `CRT_MASK`, `CRT_CURVATURE`, `CRT_VIGNETTE`). A `CpuFilter` receives the values in its own `setParameter`

## Show the game through tuned shader filters in a desktop window drawn with OpenGL

- Module: `launcher-lwjgl`, `composition`, `render-api`
- Types: `LwjglLauncher`, `LaunchOptions`, `GameContext`, `FilterParameter`, `CustomFilter`
- Example: `CrtLwjgl`
- Since: 11.0.0

`options.withDisplay(options.display().withFilters(chain)).withShaders(resources)`, the resources holding the shader files (`CrtExample.createResources()` serves them from the classes), given to `LwjglLauncher.launch`; in the factory, register the filters and set their parameters on `context.getRenderer()`, which reads the shaders at the registration, before returning the scene. `GameActivity` does the same on Android; `AwtLauncher` ignores the files and draws the version of a filter for the CPU, if any. Without a launcher: `new GlRenderBackend(platform, resources)`

## Run a custom filter of several passes

- Module: `render-api` (GPU: `render-opengl`; tests: `test-support`)
- Types: `FilterPass`, `PassScale`, `CustomFilter`, `RenderBackend`, `OutputFilter`
- Example: `LibretroExample`
- Since: 11.0.0

Return the passes from `CustomFilter.getPasses()` (and no shader of the filter itself), in order: `FilterPass.engine(shader, scale)`, or the constructor of `FilterPass` for a vertex shader, linear sampling, a frame count modulo or an alias. `PassScale.source(f)`, `output(f)`, `absolute(w, h)`, or a type per axis. The first pass reads the input of the filter, each next one the previous pass, and every pass the original frame (`uniform sampler2D u_original`, `uniform vec2 u_originalSize`); the last is drawn to the size of the geometry. The parameters are set in every pass. A CPU backend skips the filter unless it has a `CpuFilter`

## Load a libretro GLSL shader or `.glslp` preset as an output filter

- Module: `render-libretro`, `render-api` (GPU: `render-opengl`)
- Types: `LibretroShaders`, `LibretroException`, `CustomFilter`, `RenderBackend`, `FilterParameter`
- Example: `LibretroExample`
- Since: 11.0.0

`LibretroShaders.loadPreset(resources, presetKey, new OutputFilter("game:name", kind))` or `loadShader(resources, glslKey, filter)` at startup, then `backend.register(filter)` on a backend created with the same resources; the paths of the preset are relative to its folder. Its `#pragma parameter` lines become the parameters, tuned with `setParameter`. It takes GLSL up to version 130, the original frame and the previous passes; the slang format, `#include`, look-up textures, float or sRGB targets and mipmaps are refused with a `LibretroException` naming the file and line. The engine ships no libretro file: record the source and license of each in the provenance of the game. A CPU backend skips the filter and reports it

## Offer an imported shader preset in a settings menu, and know first whether the graphics driver of the player accepts it

- Module: `render-api` (GPU: `render-opengl`; tests: `test-support`)
- Types: `RenderBackend`, `OutputFilter`, `Platform`, `RecordingBackend`
- Example: `LibretroExample`
- Since: 11.0.0

Once the filter is registered and the platform started, `backend.prepare(filter)`: `true`, then `platform.apply(platform.getDisplayRequest().withFilters(chain))`; `false`, keep the filters of the player and show the option as not available: the backend lacks the filter, or the driver refuses one of its shaders (which would end the loop at the next present), its error in the log of the platform. It compiles the shaders: call it in a menu or a loading, not in play. In a test, `RecordingBackend.refuse(filter)`

## Show the game through a libretro preset in a desktop window drawn with OpenGL

- Module: `launcher-lwjgl`, `composition`, `render-libretro`
- Types: `LwjglLauncher`, `LaunchOptions`, `GameContext`, `LibretroShaders`
- Example: `LibretroLwjgl`
- Since: 11.0.0

Give the resources holding its files with `LaunchOptions.withShaders` and its filter in the display request of the options; in the factory, load the preset from `context.getOptions().shaders()` and register it on `context.getRenderer()`; the passes compile as GLSL 1.20 on the desktop and as GLSL ES 1.00 on Android

## Draw an entry with a palette per line: its few colors replaced, line by line of the screen, by those of a table

- Module: `render-api` (desktop: `render-awt`; `render-opengl`; tests: `test-support`)
- Types: `CommandBuffer`, `TextureStore`
- Example: *(the example of the raster effects)*
- Since: 11.0.0

The building blocks under the rasters of the sprites and of the tile maps, which a game uses first (`features/raster-effects.md`). Once: `store.createIndexMap(x, y, width, height, colors, slots)` gives each texel of a rectangle of a texture a slot (`0`: drawn as it is; `1` to `colors`, at most 255: replaced; `RasterPalette.index(pixels)` computes them), and `store.createLinePalette(colors, lines, rgb)` the colors of each line of the logical frame, `rgb[line * colors + color]`, `0xRRGGBB`. Each frame: rewrite the array, `store.update(linePalette)`, and `.raster(indexMap, linePalette)` after `add(...)`. The line is the one of the screen, whatever the viewport, the scale and the rotation; the tint, the alpha and the blend mode apply after. A raster whose resources do not have the same number of colors is not applied. Release both with `store.release(handle)`
