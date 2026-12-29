# Display and output filters

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Offer screen modes and learn what the platform applied

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; Android: `platform-android`; tests: `test-support`)
- Types: `Platform`, `ScreenMode`, `DisplayRequest`, `EffectiveResult`, `DisplayListener`
- Example: `ScreenModeExample`
- Since: 11.0.0

`platform.isSupported(mode)` for `WINDOWED`, `FULL_WINDOW` (borderless over the monitor), `FULL_SCREEN` (exclusive, desktop only where the system supports it); `apply(platform.getDisplayRequest().withScreenMode(mode))` keeps every other setting (`DisplayRequest.of(mode)` starts from the defaults); a request never fails and applies at the next frame boundary: an unsupported mode falls back (`FULL_SCREEN` → `FULL_WINDOW` → `WINDOWED`, ADR-0006), reported as `degraded` with the reason; `addDisplayListener(listener)`: called on the runtime thread at the inbox delivery after each applied request and each change of the surface size, of the geometry or of the result; `getEffectiveResult()` reads the current state; on Android every mode is supported, `WINDOWED` showing the system bars and the full-screen modes hiding them, the surface clear of the display cutout (ADR-0144); tests: `HeadlessPlatform.setScreenModeSupported` (REQ-DISPLAY-001, REQ-DISPLAY-002, REQ-DISPLAY-005, REQ-DISPLAY-008, ADR-0060, ADR-0459)

## List display modes and request one

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; Android: `platform-android`; tests: `test-support`)
- Types: `Platform`, `DisplayMode`, `DisplayRequest`, `EffectiveResult`, `DisplayListener`
- Example: `DisplayModeExample`
- Since: 11.0.0

`platform.getDisplayModes()`: the default monitor's modes (pixels, Hz, bits; `0` when unknown, `isRefreshRateKnown()`, `isBitDepthKnown()`), unmodifiable, fixed; `apply(platform.getDisplayRequest().withScreenMode(ScreenMode.FULL_SCREEN).withDisplayMode(mode))` never fails: a mode that is not listed is replaced by the nearest one (size, then refresh rate, then depth; an unknown requested value keeps the current one), reported as `degraded` with the reason; on the desktop a display mode changes only in `FULL_SCREEN`, and the desktop mode comes back when the window leaves it; on Android the modes of the device, asked for in `FULL_SCREEN` only, the system free to keep another one, reported as the mode in effect with the reason while it differs (ADR-0144); tests: `HeadlessPlatform.setDisplayModes` (REQ-DISPLAY-003, REQ-DISPLAY-008, ADR-0006, ADR-0061, ADR-0127)

## Turn the vertical synchronization on or off from a settings menu

- Module: `platform-api` (desktop: `platform-lwjgl`; tests: `test-support`)
- Types: `Platform`, `VerticalSync`, `DisplayRequest`, `EffectiveResult`
- Example: `VerticalSyncExample`
- Since: 11.0.0

`platform.apply(platform.getDisplayRequest().withVerticalSync(VerticalSync.OFF))`, or on the request of the `LaunchOptions`; `DEFAULT` is the choice of the platform. Offer it only where `platform.isVerticalSyncSupported` accepts `ON` and `OFF`: LWJGL has both, AWT `OFF` only, Android `ON` only; another request is degraded with its reason. `getEffectiveResult().effective().verticalSync()` is `ON` or `OFF`. The frame rate does not change (ADR-0525)

## Open the window at a chosen size and resize it

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; tests: `test-support`)
- Types: `DisplayRequest`, `WindowSize`, `EffectiveResult`, `DisplayListener`, `DisplayState`
- Example: `WindowSizeExample`
- Since: 11.0.0

`DisplayRequest.of(ScreenMode.WINDOWED).withWindowSize(new WindowSize(width, height))` at the platform creation, or `apply(platform.getDisplayRequest().withWindowSize(size))`: the size of the window content in device pixels (`null`: the logical frame size), applied at the next frame boundary in `WINDOWED` only and kept by the full-screen modes for the return to a window; a window size never changes the logical frame, the scaling policy fits it to the new surface; a size larger than the screen is reduced to the largest window and reported as `degraded` with the reason; where the system sizes the window (Android), the platform sets it with `DisplayState.setFixedWindowSize`, every request resolves to it and a different size is reported (ADR-0144); tests: `HeadlessPlatform.setWindowBounds` (REQ-DISPLAY-011, ADR-0102)

## Switch the logical frame size between two scenes (a high resolution menu, a low resolution play)

- Module: `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; `platform-android`; tests: `test-support`), `render-api`
- Types: `LogicalSize`, `Platform`, `CommandBuffer`, `DisplayState`
- Example: `LogicalSizeExample`
- Since: 11.0.0

`LogicalSize applied = platform.setLogicalSize(new LogicalSize(640, 480))` between two frames (update step, or render callback before the frame is written), then `commands.resize(applied.width(), applied.height())` (`GameWiring` resizes its own buffer); applied at once: `getLogicalWidth/Height`, the presentation geometry and the pointer mapping follow, the render backend sizes its frame, filters and captures again at the next present, keeping its registered filters and their parameters; the window and the request do not change (a `WINDOWED` request without window size keeps the window of the creation size); a size larger than both the surface and the creation size is refused and the current one returned, so the game draws for the size applied, the first scene included: the surface of the window is known before the first iteration (ADR-0459); the display listeners get the result when the size changes; the editor view refuses any switch (REQ-DISPLAY-012, ADR-0451)

## Request output filters and learn which ones were applied

- Module: `platform-api`, `render-api`, `render-hqx` (optional, `HQ2X` and `HQ3X`) (desktop: `platform-awt`; tests: `test-support`)
- Types: `DisplayRequest`, `OutputFilter`, `FilterKind`, `RenderBackend`, `EffectiveResult`, `DisplayListener`, `Hqx`, `HqxRules`, `HqxTable`
- Example: `OutputFilterExample`
- Since: 11.0.0

A chain of at most one scaling filter (`OutputFilter.NONE`, `BILINEAR`, `HQ2X`, `HQ3X`) then post filters (`CRT`, custom), no filter twice, else `IllegalArgumentException`; `apply(platform.getDisplayRequest().withFilters(chain))` never fails for a missing filter: a scaling filter falls back (`OutputFilter.fallback()`: `HQ3X` → `HQ2X` → `BILINEAR` → `NONE`), a post filter is skipped, both reported in the `EffectiveResult` at the frame boundary; `renderBackend.isSupported(filter)`; desktop `AwtRenderBackend` on the CPU and `GlRenderBackend` (LWJGL and Android) on the GPU: every standard filter, `HQ2X` and `HQ3X` once the game gave the rules of the optional module `render-hqx`: `context.getRenderer().registerHqx(new HqxTable())`, else both are drawn as bilinear and reported (ADR-0567); `HQ2X` doubles the frame from a presentation scale of 2, `HQ3X` triples it from 3 and is drawn as `HQ2X` between 2 and 3, both as `NONE` below 2 (`Hqx.scaleOf(filter, scaleX, scaleY)`; `new Hqx(scale, rules)` is the CPU scaler, a `CpuFilter`, ADR-0169); the `CRT` look (scanlines on the rows of the logical frame, a curvature, a vignette, an aperture grille) is tuned by its parameters (`FilterParameter.standard(OutputFilter.CRT)`, ADR-0127, ADR-0131); tests: `RecordingBackend(filters...)` (REQ-FILTER-001, REQ-FILTER-002, REQ-FILTER-004, ADR-0006, ADR-0062, ADR-0063, ADR-0127, ADR-0169, ADR-0567)

## Add a custom output filter

- Module: `render-api` (desktop: `render-awt`; tests: `test-support`)
- Types: `CustomFilter`, `CpuFilter`, `OutputFilter`, `FilterKind`, `RenderBackend`
- Example: `ScanlinesExample`
- Since: 11.0.0

Implement `CustomFilter` (an id `namespace:name` of kind `SCALING` or `POST`, a `CpuFilter` over packed `0xAARRGGBB` pixels allocating nothing, and/or a fragment shader `ResourceKey`, optionally with a vertex shader and parameters: see the next row); `backend.register(filter)` at startup, refused for `null`, standard or duplicate ids, and for a filter with neither a `CpuFilter`, a fragment shader nor passes (ADR-0460); then put it in the chain of a `DisplayRequest`; a backend without the needed implementation (CPU on `render-awt`, shader on GPU backends) skips it, or falls back to `NONE` if it scales, reported in the `EffectiveResult`; `render-awt` runs it at the presented size; a GPU backend refuses a shader file above 1 MiB (`IllegalArgumentException`, nothing registered); tests: `RecordingBackend` acts as a GPU backend (REQ-FILTER-003, ADR-0033, ADR-0064, ADR-0163); a `POST` filter also runs after a layer, on the frame drawn so far at the logical size and inside the current viewport, with `commands.effect(layer, filter)` after `add(...)`: the layers above it stay untouched (a sharp heads-up display over a blurred world), a filter the backend does not support is skipped (ask `isSupported`), `clear()` removes the effects; tests read them with `RecordingBackend.getStages(index)` (ADR-0209, REQ-FILTER-009)

## Light a scene with an ambient color and point lights after a layer

- Module: `render-api` (desktop: `render-awt`, `render-opengl`; Android: `render-opengl`; tests: `test-support`)
- Types: `CommandBuffer`, `RenderBackend`
- Example: `LightsExample`
- Since: 11.0.0

Each frame, after the world entries: `commands.lighting(layer, ambient)` (`0xRRGGBB`, `0xFFFFFF` leaves the frame unchanged, `0x000000` is darkness), then `commands.light(x, y, radius, color, intensity)` per light (pixels relative to the current viewport, radius finite and positive, intensity finite and not negative, `1` for the color as given); the frame inside the viewport is multiplied by `min(255, ambient + sum of round(color * intensity * (1 - d / radius)²))`, the layers above the lighting stay unlit (the heads-up display, glowing parts), each lighting has its own lights, `clear()` removes them; every renderer draws them, CPU exact, GPU within 2 units; tests read them with `RecordingBackend.getStages(index)` (`RecordedStage`, `RecordedLight`) (ADR-0209, REQ-SPRITE-016)

## Cast shadows: stop the lights at a wall, a crate, a character, a door, or at the solid tiles of a map

- Module: `render-api`, `tilemap` (desktop: `render-awt`, `render-opengl`; phones and web: `render-opengl`; tests: `test-support`)
- Types: `Occluder`, `CommandBuffer`, `TileShadows`
- Example: `CaveExample`
- Since: 11.0.0

Once, a shape in pixels from its own origin, Y down: `Occluder.rectangle(x, y, width, height)`, or `new Occluder()` with `addOutline(x1, y1, x2, y2, ...)` (a solid, lit itself, its shadow behind it), `addLine(x1, y1, x2, y2)` (a thin wall) and `addFace(x1, y1, x2, y2)` (one side of a large solid, the solid on the right). Each frame, after `commands.lighting(...)` and its lights: `commands.occluder(shape, x, y)` or `occluder(shape, x, y, degrees)`, and for a map one `TileShadows walls = new TileShadows(map)` per view, `walls.render(commands, x, y, width, height, margin)` with the rectangle given to `map.render` and a margin of the radius of the lights. After `light(...)`: `.lightSize(pixels)` for a soft border (`0`, sharp, by default), `.lightShadows(false)` for a light that nothing stops. A shape is changed before the entries of the frame only; tests read `RecordedStage.occluders()` (ADR-0603, REQ-SPRITE-023)

## Give a drawn entry relief under the lights with a normal map, and a light its height

- Module: `render-api` (desktop: `render-awt`, `render-opengl`; Android: `render-opengl`; tests: `test-support`)
- Types: `CommandBuffer`, `TextureStore`
- Example: `LightsExample`
- Since: 11.0.0

Create the normal map as any texture (red right, green up, blue toward the viewer, `(n + 1) / 2 * 255`, the OpenGL convention of 2D normal-map tools); after `add(...)` of an entry, `.normalMap(texture)` (read with the source rectangle, transform and sampling of the entry's texture; `CommandBuffer.NO_NORMAL_MAP` for none, the default of each `add`); after `light(...)`, `.lightHeight(height)` (pixels above the frame plane, finite and not negative, half the radius by default). Under a lighting stage, each light is multiplied at a normal-mapped pixel by `max(0, n · l / |l|)`, the normal rotated and flipped with its entry; a `NORMAL` entry without normal map drawn over one is lit flat, an `ADDITIVE` or `MULTIPLY` entry keeps the normal under it; a frame without normal maps costs nothing more; tests read them with `RecordedCommand.getNormalMap()` and `RecordedLight.height()` (ADR-0209, ADR-0223, REQ-SPRITE-017)

## Give a shader filter a vertex stage, the frame count and parameters the game tunes, and tune the CRT

- Module: `render-api` (desktop: `render-awt`, `render-opengl`; tests: `test-support`)
- Types: `FilterParameter`, `CustomFilter`, `CpuFilter`, `RenderBackend`, `OutputFilter`
- Example: `CrtExample`
- Since: 11.0.0

A `CustomFilter` returns `getVertexShader()` (a `.vert` `ResourceKey` reading `a_position`, `a_texCoord`, used with the fragment shader; `null` by default) and `getParameters()` (`new FilterParameter(name, default, minimum, maximum)`, a GLSL identifier outside `gl_`, `u_`, `a_`, `v_`); the shaders may declare `uniform int u_frameCount` (frames presented before) and one `uniform float` per parameter; `backend.setParameter(filter, name, value)` at any time on the runtime thread, used from the next frame, `IllegalArgumentException` outside the range or for an undeclared name; `backend.getParameters(filter)`, `getParameter`; the CRT: `backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name(), 0.3F)` (`CRT_SCANLINE`, `CRT_MASK`, `CRT_CURVATURE`, `CRT_VIGNETTE`); a `CpuFilter` receives the values in `setParameter` and counts its own frames; tests: `RecordingBackend` keeps the values (REQ-FILTER-005, REQ-FILTER-006, ADR-0131)

## Show the game through tuned shader filters in a desktop window drawn with OpenGL

- Module: `launcher-lwjgl`, `composition`, `render-api`
- Types: `LwjglLauncher`, `LaunchOptions`, `GameContext`, `FilterParameter`, `CustomFilter`
- Example: `CrtLwjgl`
- Since: 11.0.0

`options.withDisplay(options.display().withFilters(chain)).withShaders(resources)`, the resources holding the shader files (`CrtExample.createResources()` serves them from the classes), given to `LwjglLauncher.launch`; in the factory, register the filters and set their parameters on `context.getRenderer()`, which reads the shaders at the registration, before returning the scene. `GameActivity` does the same on Android; `AwtLauncher` ignores the files and draws the version of a filter for the CPU, if any. Without a launcher: `new GlRenderBackend(platform, resources)` (REQ-FILTER-005, REQ-FILTER-006, REQ-PLATFORM-006, ADR-0124, ADR-0131, ADR-0490)

## Run a custom filter of several passes

- Module: `render-api` (GPU: `render-opengl`; tests: `test-support`)
- Types: `FilterPass`, `PassScale`, `CustomFilter`, `RenderBackend`, `OutputFilter`
- Example: `LibretroExample`
- Since: 11.0.0

Return the passes from `CustomFilter.getPasses()` (and no fragment or vertex shader of the filter), in their order: `FilterPass.engine(shader, scale)` for the usual pass, or `new FilterPass(FilterPass.Format.ENGINE, fragment, vertexOrNull, scale, linear, frameCountModulo, aliasOrNull)`, every pass of one format; `PassScale.source(f)`, `output(f)`, `absolute(w, h)` or a type per axis, sizes truncated, at least one pixel; the first pass reads the input of the filter (the logical frame for a scaling filter, the frame at the geometry size for a post filter), each next one the previous pass, and every pass the original frame (`uniform sampler2D u_original`, `uniform vec2 u_originalSize`, texture unit 1, read with the sampling of the first pass); the last pass is drawn to the geometry size nearest-neighbor when its size differs; parameters are set in every pass; refused at the registration: passes `null`, holding `null`, mixing formats, or beside a shader of the filter (`FilterPass.check`); a CPU backend skips the filter unless it has a `CpuFilter` (the parity test `DesktopRendererParityTest` gives an engine-format filter of two passes and its CPU version); GPU targets made once per size, no allocation per frame (REQ-FILTER-007, ADR-0135)

## Load a libretro GLSL shader or `.glslp` preset as an output filter

- Module: `render-libretro`, `render-api` (GPU: `render-opengl`)
- Types: `LibretroShaders`, `LibretroException`, `CustomFilter`, `RenderBackend`, `FilterParameter`
- Example: `LibretroExample`
- Since: 11.0.0

`LibretroShaders.loadPreset(resources, presetKey, new OutputFilter("game:name", kind))` or `loadShader(resources, glslKey, filter)` on the runtime thread at startup, then `backend.register(filter)` on a backend created with the same resources (it reads the shader files again); paths of the preset relative to its folder; the parameters are the `#pragma parameter` lines, the preset values as defaults, tuned with `setParameter`; accepted keys: `shaders`, `shaderN`, `filter_linearN`, `scale_type[_x/_y]N`, `scale[_x/_y]N`, `frame_count_modN`, `aliasN`, `parameters` and their values, `wrap_modeN` clamp, `float_framebufferN`, `srgb_framebufferN`, `mipmap_inputN` false, `textures` empty; inputs: the source, the previous pass (`PassPrev1`, `Pass<n-1>`, its alias) and the original frame (`Orig`, `PassPrev<n>`); anything else, `#version` above 130, `#include`, and the slang format, refused with a `LibretroException` naming the file and line (`getFile`, `getLine`), as is a file above 1 MiB (line 1, ADR-0163); a missing file is a `ResourceException`; `TexCoord` `(0, 0)` is the top-left corner as in libretro; the engine ships no libretro file: record the source and license of each in a provenance entry (`.glsl` and `.glslp` are assets, ADR-0023); a CPU backend replaces the filter by `NONE` or skips it, and reports it (REQ-FILTER-008, ADR-0135)

## Offer an imported shader preset in a settings menu, and know first whether the graphics driver of the player accepts it

- Module: `render-api` (GPU: `render-opengl`; tests: `test-support`)
- Types: `RenderBackend`, `OutputFilter`, `Platform`, `RecordingBackend`
- Example: `LibretroExample`
- Since: 11.0.0

Once the filter is registered and the platform started, `backend.prepare(filter)` on the runtime thread (`LibretroExample.choose`): `true`, then `platform.apply(platform.getDisplayRequest().withFilters(chain))`; `false`, keep the filters of the player and show the option as not available: the backend does not implement the filter, or the driver refuses one of its shaders, which would end the loop at the next present, and whose error is then in the log of the platform, at `WARNING`, with the filter, its pass and the stage; it compiles the shaders, so call it in a menu or a loading, not in play; the render targets of a preset with a very large pass can still fail; in a test, `RecordingBackend.refuse(filter)` (REQ-FILTER-003, ADR-0479, ADR-0490)

## Show the game through a libretro preset in a desktop window drawn with OpenGL

- Module: `launcher-lwjgl`, `composition`, `render-libretro`
- Types: `LwjglLauncher`, `LaunchOptions`, `GameContext`, `LibretroShaders`
- Example: `LibretroLwjgl`
- Since: 11.0.0

Give the resources holding its files with `LaunchOptions.withShaders` and its filter in the display request of the options; in the factory, load the preset from `context.getOptions().shaders()` and register it on `context.getRenderer()`; the passes compile as GLSL 1.20 on the desktop and as GLSL ES 1.00 on Android (REQ-FILTER-007, REQ-FILTER-008, ADR-0135, ADR-0490)

## Draw an entry with a palette per line: its few colors replaced, line by line of the screen, by those of a table

- Module: `render-api` (desktop: `render-awt`; `render-opengl`; tests: `test-support`)
- Types: `CommandBuffer`, `TextureStore`
- Example: *(the example of the raster effects)*
- Since: 11.0.0

The building blocks under the rasters of the sprites and of the tile maps (`features/raster-effects.md`). Once, with the art: `store.createIndexMap(x, y, width, height, colors, slots)` gives each texel of a rectangle of a texture a slot in one byte (`0`: drawn as it is; `1` to `colors`: replaced; `RasterPalette.index(pixels)` of `graphics` computes the slots; `(x, y)` is the place of the image in its texture, `(0, 0)` unless it is packed in a page), and `store.createLinePalette(colors, lines, rgb)` a table of `colors` colors for each line of the logical frame, `rgb[line * colors + color]`, `0xRRGGBB` (the array of a `LinePalette` of `graphics`). Each frame: rewrite the array, then `store.update(linePalette)`; after `add(...)` of an entry, `.raster(indexMap, linePalette)` (`CommandBuffer.NO_RASTER` for none, the default of each `add`). At a pixel of the frame line `y`, a texel of slot `s` of at least `1` takes the color `s - 1` of the line `min(y, lines - 1)`, its alpha kept, then the tint, the alpha and the blend mode of the entry apply; the line is the one of the screen, whatever the viewport, the scale and the rotation. A raster whose resources are not alive or do not have the same number of colors is not applied; at most 255 colors; both resources are released with `store.release(handle)`. On `render-awt` an entry drawn texel for pixel (mirrored and flipped included) without tint, at full opacity, costs about what Java2D costs without raster, the others several times more; tests read `RecordedCommand.getIndexMap()`, `getLinePalette()`, `RecordingBackend.getIndexMap(handle)` and `getLinePalette(handle)` (ADR-0245, ADR-0247, REQ-RASTER-001)
