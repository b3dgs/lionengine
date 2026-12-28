# Output filtering

How the logical frame is filtered when it is presented on the output surface: standard filters (nearest neighbor, bilinear, `HQ2X`, `HQ3X`, CRT) and the filters of a game, with the same code on every platform.

- State: Available
- Modules: `render-api`, `render-awt`, `render-opengl`, `render-libretro`, `render-hqx` (optional), with `platform-api` (chain of a display request)
- Requirements: `REQ-FILTER-001` to `REQ-FILTER-008`, `REQ-DISPLAY-004`, `REQ-DISPLAY-005`, `REQ-DISPLAY-008`
- Decision records (the reasons, opened by number): ADR-0002, ADR-0006, ADR-0025, ADR-0033, ADR-0046, ADR-0047, ADR-0062, ADR-0063, ADR-0064, ADR-0124, ADR-0127, ADR-0131, ADR-0135, ADR-0163, ADR-0168, ADR-0169, ADR-0460, ADR-0479, ADR-0490, ADR-0567

## What it does

- A game asks an ordered chain of filters in its display request, at any time, and reads what is in effect. A filter the renderer lacks is replaced or skipped, and reported, never an exception.
- A game registers its own filters: shaders, several passes, a CPU implementation, or a libretro GLSL shader or preset.
- A filter has parameters with a range, which the game changes while it shows.
- The simulation is untouched: only the presented frame is filtered. A filter applied to the frame after a chosen layer is an effect stage, in [`lights-and-layer-effects.md`](lights-and-layer-effects.md).

## Rules

### Chain and fallback

- The standard filters are `OutputFilter.NONE`, `BILINEAR`, `HQ2X`, `HQ3X` (kind `SCALING`) and `CRT` (kind `POST`), with the ids `lionengine:none`, `lionengine:bilinear`, `lionengine:hq2x`, `lionengine:hq3x` and `lionengine:crt`. `NONE` samples nearest neighbor.
- A scaling filter resamples the logical frame to the output size; a post filter runs on the scaled output. No filter changes the scaling policy.
- A chain holds at most one scaling filter, before every post filter, and no filter twice. `DisplayRequest` refuses another shape with an `IllegalArgumentException`. Without a scaling filter, the frame is scaled as with `NONE`.
- `RenderBackend.isSupported(filter)` tells whether the backend implements a filter. `render-awt` and `render-opengl` implement every standard filter, `HQ2X` and `HQ3X` once their rules are registered.
- `OutputFilter.fallback()`: `HQ3X` gives `HQ2X`, `HQ2X` gives `BILINEAR`, every other scaling filter gives `NONE`; `NONE` and the post filters give `null`.
- The platform walks each requested filter along its fallbacks to the first one the attached backend implements. The effective result holds the filters in effect, without `NONE`, and the reasons in the order of the chain:
  - replaced: `Output filter lionengine:hq2x not implemented by the render backend, lionengine:bilinear used`;
  - a post filter missing: `Output filter not implemented by the render backend, skipped: lionengine:crt`;
  - no backend: `Output filters not applied: no render backend attached`.
- A change applies at a frame boundary and is announced through the effective result.
- `RenderBackend.prepare(filter)` tells, before the request, whether a filter can run on the current graphics context. A GPU backend compiles and links its shaders then; it answers `false` where the first present would end the loop with an `IllegalStateException`. A settings menu keeps the filters of the player on `false`. The answer does not cover the size of the render targets. A CPU backend, or a GPU backend without a current context, answers as `isSupported`.
- When the driver refuses a shader, `render-opengl` writes its error to the log of the platform at `WARNING`: `Output filter <id> refused by the graphics driver, pass <n>: <error>`, the pass named only for a filter of several, the error naming the stage, a message not repeated while it is the same. The line numbers count the header the renderer adds.

### HQ2X and HQ3X

- The rules are in the optional module `render-hqx`. A game that wants these filters adds the module and calls `RenderBackend.registerHqx(new HqxTable())` on the runtime thread, from `context.getRenderer()` or on the backend it creates. A second registration, or `null`, is an `IllegalArgumentException`.
- Without the rules, `isSupported` answers `false` for both filters, and a request gives `BILINEAR`, which is reported. They apply from the next request or resize; registered before the start, they are part of the first request.
- A game for the Apple App Store leaves the module out: the application store permission of the engine does not cover the rules ([`ios-frontend.md`](ios-frontend.md)).
- The logical frame is doubled or tripled with the rules of hqx (ported, LGPL-2.1-or-later, recorded in [`../dependencies.md`](../dependencies.md)), then sampled nearest neighbor to the presentation geometry.
- `HQ2X` needs a presentation scale of at least `2` on both axes and `HQ3X` of at least `3`. `HQ3X` is drawn as `HQ2X` between `2` and `3`, and both as `NONE` below `2`. The effective result keeps the name of the filter.
- Two colors are distant above `48` in `Y`, `7` in `U` or `6` in `V`; the YUV values are truncated. Each channel, alpha included, is the weighted sum of the neighbors divided by 16, rounded down.
- `Hqx` of `render-api` is the CPU implementation, made with the rules: `new Hqx(scale, rules)`, scale `2` or `3`, `scaleOf(filter, scaleX, scaleY)` for the scale drawn, `getRule(pattern, edges, pixel)`. `HqxRules` is the contract of the rules and `HqxTable` the one table of them. The shaders read the same rules from a lookup texture.

### CRT

- A post filter on the scaled frame. The coordinate of each pixel center goes from `-1` to `1` and is curved: each axis multiplied by `1 + curvature * other * other`. Outside the source, the pixel is black. The source is read nearest neighbor.
- The light is the scanline, `1 - scanline * (0.5 - 0.5 * sin(2 * pi * p))` at the position `p` in a row of the logical frame counted from the top, times the vignette, `1 - vignette * 0.5 * (x * x + y * y)` of the curved coordinate.
- The aperture grille keeps the red of the first device column of each group of three from the left, the green of the second and the blue of the third; the other channels are multiplied by `1 - mask`. The result is opaque.
- Parameters, constants of `FilterParameter`:

| Name | Default | Range |
|---|---|---|
| `scanline` | `0.3` | `[0, 1]` |
| `mask` | `0` | `[0, 1]` |
| `curvature` | `0.03` | `[0, 0.25]` |
| `vignette` | `0.2` | `[0, 1]` |

### Custom filters

- `RenderBackend.register(CustomFilter)`, on the runtime thread. A filter gives its `OutputFilter` (id `namespace:name` and kind) and what it implements: a fragment shader with an optional vertex shader, passes, a `CpuFilter`, or both a GPU and a CPU form.
- A registration is an `IllegalArgumentException` and registers nothing when the filter or its id is `null`, standard or already registered, when it has no implementation, or when its passes or parameters are not valid. The rules are those of `FilterRegistry`, shared by the backends.
- `isSupported` is `true` for a filter registered with that kind when it has the implementation the backend runs: the `CpuFilter` for `render-awt`, the fragment shader or the passes for `render-opengl`. Else a post filter is skipped and a scaling filter gives `NONE`, and it is reported. A vertex shader alone is no implementation. A CPU backend never reads a shader.
- A filter applies from the next request or resize; one registered before the start is part of the first request.
- On `render-awt`, when the chain holds a custom or a post filter, the frame is scaled to the geometry by the scaling filter, then each post filter runs on it in the order of the chain. A CPU filter reads opaque `0xAARRGGBB` pixels, and the alpha it writes is ignored. An empty geometry draws nothing.

### Parameters

- A filter declares `FilterParameter` values: a name, a default, a minimum and a maximum, `float` and finite. A name is a GLSL identifier of 1 to 64 letters, digits and `_`, starting with a letter, without `__`, outside the prefixes `gl_`, `u_`, `a_` and `v_`. A name declared twice is refused.
- `RenderBackend.getParameters`, `getParameter` and `setParameter`, on the runtime thread at any time; a value is used from the next frame. `NaN`, a value outside the range, or a name the filter does not declare is an `IllegalArgumentException` and changes nothing.
- A backend keeps the values while it lives, and a filter declares its parameters on every backend, whatever its implementations.
- On the GPU a parameter is a `uniform float` of its name. On the CPU, `CpuFilter.setParameter` gets each default at the registration, then each change at once.

### Shaders in the engine format

- The GLSL ES 1.00 feature set. A file has no `#version` line nor precision qualifier: the renderer adds `#version 100` with the highest precision for `float` and `int` on OpenGL ES, or `#version 120` on the desktop. A file larger than 1 MiB is refused at the registration.
- A shader file is read through the `Resources` given to the renderer: a game gives them to its launcher with `LaunchOptions.withShaders`.
- Uniforms: `u_source` and `u_sourceSize`, the input and its size in pixels; `u_outputSize`, the size the pass draws, in pixels; `u_original` and `u_originalSize`, the input of the filter, before its first pass; `u_time`, the seconds since the first presentation; `int u_frameCount`, the frames presented before, `0` at the first, back to `0` after `Integer.MAX_VALUE`. A CPU filter counts its own calls.
- In the chain, the input of a scaling filter has the size of the logical frame, the one of a post filter the size of the geometry. No uniform gives the size of the logical frame to a post filter: a game declares a parameter for it.
- The fragment shader reads `varying vec2 v_texCoord`. A vertex shader reads the attributes `a_position` (clip coordinates) and `a_texCoord`, and writes `v_texCoord`. `(0, 0)` is the bottom-left corner of the images.
- A filter of one shader draws one pass of the size of the output and reads its input nearest neighbor.

### Passes

- A filter may be an ordered list of `FilterPass`: a shader, an optional vertex shader, a `PassScale`, nearest (default) or linear sampling of its input, a modulo of the frame count (`0` for none) and an alias. `FilterPass.engine(shader, scale)` makes the usual pass.
- `PassScale` gives the size of a pass: per axis, a factor of the source, of the output, or an absolute whole size; truncated, at least one pixel.
- Every pass of a filter is in the engine format or in the libretro format. A filter with passes gives no shader of its own.
- Each pass reads the previous one and the original frame, sampled as the first pass asks. A last pass of another size than the output is drawn to it nearest neighbor.

### Libretro shaders

- `LibretroShaders.loadPreset(resources, preset, filter)` loads a `.glslp` preset and `loadShader` a `.glsl` file, as a custom filter of passes in the libretro format. Its `#pragma parameter` lines are its parameters, and the values of the preset their defaults.
- A file that is not accepted is a `LibretroException` with the file and the line; a file larger than 1 MiB is refused on line 1.
- Preset keys: `shaders`, `shaderN` (a relative path resolved in the resources), `filter_linearN`, `scale_typeN`, `scale_type_xN`, `scale_type_yN` (`source`, `viewport` or `absolute`), `scaleN`, `scale_xN`, `scale_yN`, `frame_count_modN`, `aliasN`, `parameters` (names separated by `;`) and their values. Accepted with one meaning only: `wrap_modeN` as `clamp_to_edge` or `clamp_to_border`, `float_framebufferN`, `srgb_framebufferN` and `mipmap_inputN` false, `textures` empty. Every other key is refused, `#reference` included.
- A shader path that is absolute, holds `\` or `:`, or leaves the resources is refused, and so is an `absolute` scale without its size. A scale is `1` by default.
- An alias given twice, a parameter declared again with other values, and a value of the preset for a parameter that no shader declares or outside its range are refused.
- Without a scale type, the last pass has the size of the output and the others the size of their source.
- A shader file tests the stages `VERTEX` and `FRAGMENT`; its `#version`, if any, is `100`, `110`, `120` or `130` alone; `#include` and a malformed `#pragma parameter` line are refused.
- Inputs: the source (`Texture`, `TextureSize`, `InputSize`), the previous pass (`PassPrev1`, `Pass<n-1>` or its alias) and the original frame (`Orig`, `PassPrev<n>`); another pass or a former frame is refused. Also given: `MVPMatrix`, `VertexCoord`, `TexCoord`, `COLOR`, `OutputSize`, `FrameCount`, `FrameDirection` (`1`) and the parameters. `TexCoord` `(0, 0)` is the top-left corner of the image.
- The engine ships no libretro file. A game records the source and the license of each one as an asset: `scripts/check-provenance.py` counts `.glsl` and `.glslp` files.

## API

Signatures: [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt), [`lionengine-render-libretro.txt`](../agent-pack/api/lionengine-render-libretro.txt), [`lionengine-render-hqx.txt`](../agent-pack/api/lionengine-render-hqx.txt).

| Type | Role | Example |
|---|---|---|
| `OutputFilter`, `FilterKind`, `DisplayRequest.withFilters` | the chain and what is in effect | `OutputFilterExample` |
| `RenderBackend` | `isSupported`, `prepare`, `register`, `registerHqx`, the parameters | `CrtExample`, `CrtLwjgl` |
| `CustomFilter`, `CpuFilter` | a filter of the game | `ScanlinesExample`, `CrtExample` |
| `FilterParameter`, `FilterValues`, `FilterRegistry` | the parameters, and the rules shared by the backends | `CrtExample` |
| `FilterPass`, `PassScale` | a filter of several passes | `LibretroExample` |
| `LibretroShaders`, `LibretroException` (`render-libretro`) | the libretro files | `LibretroExample`, `LibretroLwjgl` |
| `Hqx`, `HqxRules`, `HqxTable` (`render-hqx`) | `HQ2X` and `HQ3X` on the CPU, and their rules | `OutputFilterExample` |

## Lifecycle and threads

- Shaders, textures and intermediate buffers belong to the backend. They are made at their first use, on the thread of the graphics context, and made again after a context loss.
- Nothing is allocated per frame in steady state; the buffers follow the size of the geometry.
- `render-api` names no AWT, OpenGL or Android type.

## Platforms

- `render-awt` runs the standard filters on the CPU, `NONE` and `BILINEAR` with Java2D. For `BILINEAR` it draws the frame bordered by its edge pixels and clipped to the geometry, so an edge never mixes with other pixels, as a clamped texture.
- `render-opengl` runs the same shaders on Android and on the desktop.
- `render-libretro` is shared code; its filters run on the GPU backends only.
- The GPU computes YUV in 32-bit floats: a color at the exact edge of a threshold of hqx may give another pattern than the CPU. No test checks such a color.
- When the enlarged frame has no whole ratio with the geometry, the two renderers may take the other pixel on a line that falls exactly between two: `DesktopRendererParityTest` leaves these lines out.

## Editor impact

None: a filter has no definition file and no parameter schema; its parameters are changed on the render backend.

## Tests

- `OutputFilterTest`, `FilterParameterTest`, `FilterValuesTest`, `FilterPassTest`, `PassScaleTest`, `HqxTest` in `render-api`; `HqxTableTest` in `render-hqx` (cases and images generated by the C code of hqx); `DisplayRequestTest` and `DisplayStateTest` for the chain and the fallbacks.
- The tests of the renderers use the rules of `TestHqxRules`, a fake: they do not depend on `render-hqx`.
- `RenderBackendContract` and `PlatformContract`: registration, parameters, passes, preparation and report, on every backend and platform.
- `AwtPresenterTest`, `AwtCrtTest`, `AwtFiltersTest`: golden images and references of the CPU filters, without allocation.
- `GlRenderBackendTest`, `GlPassFilterTest`: the calls, uniforms and targets of the GPU over a fake binding.
- `LibretroPresetTest`, `LibretroShadersTest`, `LibretroTextTest`: the accepted keys, and each refusal at its line.
- With a display (`xvfb-run -a mvn -B verify -Pplatform-tests`): `DesktopRendererParityTest` (each pixel of the two renderers within 2 units), `LwjglRenderWindowTest`, `AwtPresenterScreenTest`, `AwtRenderBackendWindowTest`.
- On a device: `RenderTest`, `AndroidFilterTest` and `AndroidRenderParityTest`, commands in [`../android-compatibility.md`](../android-compatibility.md).
- A test of a game refuses a filter with `RecordingBackend.refuse(filter)`.

## Not done

- The slang format of libretro, and the inputs it needs.
- No CRT pixel test runs on an Android device but the one of the grille; the shader is the same text.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 120
-->
