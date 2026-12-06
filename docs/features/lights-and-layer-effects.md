# Feature: lights, normal maps and screen-space effects per layer

**Status: VALIDATED** (written on 2026-12-06 from rank 19 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; decided the same day by the owner's answers to `OQ-215`, option A of each of the four points, recorded in [ADR-0209](../decisions/0209-lights-normal-maps-and-effects-after-a-layer.md) with `REQ-FILTER-009`, `REQ-SPRITE-016` and `REQ-SPRITE-017`). The point numbers below are those of `OQ-215` and the decision numbers those of ADR-0209.

- Owner: project owner
- Roadmap phase: before Phase 6, or driven by the first game's needs (rank 19 of the gap analysis, after rank 2; [`../roadmap.md`](../roadmap.md))
- Affected modules: `render-api`, `render-awt`, `render-opengl` (desktop and Android), `test-support` (the recording backend), `graphics` (batch 4), `tilemap` (batch 4), `examples`; the tests of `render-awt`, `render-opengl`, `platform-lwjgl`, `examples` and `android/verification`
- Requirements: `REQ-FILTER-009`, `REQ-SPRITE-016`, `REQ-SPRITE-017`; keeps `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-FILTER-001`, `REQ-FILTER-003`, `REQ-FILTER-005`, `REQ-FE-004`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md) (render commands, the presentation order), [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) (viewports), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md) and [`ADR-0064`](../decisions/0064-custom-filter-registration-and-cpu-chain-of-render-awt.md) (custom filters and their shader rules), [`ADR-0131`](../decisions/0131-shader-filter-parameters-vertex-stage-frame-count-and-tunable-crt.md) (filter parameters, the frame count), [`ADR-0135`](../decisions/0135-filter-passes-and-libretro-glsl-import.md) (filter passes), [`ADR-0156`](../decisions/0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md) (the read path of the command buffer), [`ADR-0158`](../decisions/0158-cached-tile-map-chunks-baked-into-textures.md) (cached tile map chunks), [`ADR-0196`](../decisions/0196-blend-modes-of-render-command-entries.md) (blend modes, the parity tolerance), [`ADR-0199`](../decisions/0199-frame-capture-and-png-encoder.md) (the capture the contract reads pixels through); [ADR-0209](../decisions/0209-lights-normal-maps-and-effects-after-a-layer.md) (this feature)
- Open questions involved: none open; `OQ-215` (points 1 to 4) resolved on 2026-12-06, option A of each point

## Objective

Let a game light its world and change the look of part of its frame, with the same pixels on every renderer. Today the render commands draw textured quads and shapes in three blend modes (ADR-0196), and the output filters (scaling, CRT, custom shaders and CPU filters) transform the whole presented frame only: a game cannot blur or distort its world without blurring its heads-up display, cannot darken a cave and light it with torches that follow the player, and cannot give its sprites relief under a moving light. The page adds three capabilities, in this order (point 1):

1. **Screen-space effects per layer**: a registered custom filter applied to the frame composed so far, after a chosen layer, the layers drawn after it untouched (point 2);
2. **2D lights**: an ambient color and point lights, combined into a light map that multiplies the frame composed so far, after a chosen layer (point 3);
3. **Normal maps**: a normal-map texture per render command entry, so that a light lights a surface by its direction (diffuse only, point 4).

## Out of scope

Shadows cast by occluders, spot (cone) lights and directional lights (an ambient color covers a uniform light); a specular term, a shininess, an emissive map (a game draws its glowing parts after the lighting layer instead); light textures (cookies); a layer range drawn into its own transparent image, filtered, then laid over the frame (option B of point 2: outlines or a bloom of one layer only; a later change may add it); lights in world units (the game converts with its camera, as for every render command); the standard filters as effects (`NONE`, `BILINEAR`, `HQ2X`, `HQ3X`, `CRT` stay output filters); high dynamic range (the light map holds 8 bits per channel); lights or effects drawn by the recording backend of `test-support` (it records them, it draws no pixel).

## Expected behavior

### Stages (decision 5)

- An **effect** (batch 1) and a **lighting** (batch 2) are *stages* of the command buffer. A stage is added at a layer, in the viewport current when it is added (the whole logical frame by default, as for the entries), and is removed by `clear()` like the entries.
- **Order.** The backend presents the entries by ascending layer, then submission order (unchanged, ADR-0026), and runs each stage after every entry of a layer lower than or equal to its layer and before every entry of a higher layer. The stages of one layer run in the order they were added, effects and lightings mixed. A stage at a layer higher than every entry runs after the last entry. The output filter chain then runs on the final frame, as before.
- **Viewport.** A stage reads the whole logical frame and writes inside its viewport only, clipped to the frame: the pixels outside it are unchanged, so each view of a split screen has its own effects and lights.
- **Allocation.** The buffer keeps its stages and lights in parallel primitive arrays (and one array of filter references), grown like the entries: once it fits the busiest frame, adding stages and lights allocates nothing (`REQ-PERF-001`).
- **Backends** (decision 6). Every backend presents every stage: `render-awt` on the CPU, `render-opengl` on the GPU (desktop and Android), the recording backend of `test-support` records them for headless tests and draws nothing. There is no capability query beyond the one of the filters (`RenderBackend.isSupported(OutputFilter)`); a later backend that cannot present them does not implement the contract.

### Screen-space effects per layer (point 2, batch 1, `REQ-FILTER-009`)

- **API.** `effect(layer, filter)` on the command buffer adds an effect stage (signature reviewed in the pull request of batch 1). The filter is a custom post filter (`FilterKind.POST`, not a standard identifier); `null`, a standard filter or a scaling filter is refused with `IllegalArgumentException` at the call.
- **Run.** The effect runs the filter with the logical frame composed so far as its input, at the logical size, and its output at the logical size replaces the frame inside the viewport of the stage. The layers after it are drawn over the result unchanged, so a game blurs or distorts its world and keeps its heads-up display sharp, or gives a view of a split screen its own effect.
- **Unsupported filter.** The command buffer does not know the backend: an effect whose filter is not registered on the backend, or has no implementation this backend runs (`isSupported(filter)` is `false`), is skipped at the present, without an exception; the game asks `isSupported` once, as for the output chain.
- **GPU** (`render-opengl`). The filter's fragment shader, or its passes (ADR-0135), with the standard uniforms: `u_source` the logical frame, `u_sourceSize` and `u_outputSize` the logical size, `u_time` and `u_frameCount` the values the output chain gets in the same present, and one `uniform float` per parameter at its current value (ADR-0131); a pass scale relative to the output of the filter is relative to the logical size. The result is drawn into a second target of the logical size, then copied into the frame inside the viewport (scissor), blending disabled.
- **CPU** (`render-awt`). The frame is copied into a source array, `CpuFilter.apply(source, w, h, target, w, h)` runs at the logical size, and the target is copied into the frame inside the viewport. A filter used both as an effect and in the output chain is called once per use; a CPU filter that counts its calls as a frame count (ADR-0131) counts both.
- **Parameters.** One set of values per filter, the one of `RenderBackend.setParameter` (ADR-0131), shared by its uses as an effect and in the output chain.
- **Cost.** GPU: the filter's passes and one copy per effect. CPU: two copies of the logical frame and the filter per effect.

### 2D lights (point 3, batch 2, `REQ-SPRITE-016`)

- **API.** `lighting(layer, ambient)` adds a lighting stage; `light(x, y, radius, color, intensity)` adds a point light to the last lighting stage added since the last `clear()` (signatures reviewed in the pull request of batch 2: `void lighting(int layer, int ambient)` and `void light(float x, float y, float radius, int color, float intensity)`, `x` and `y` not checked, as the positions of the entries). A backend reads the kind of a stage with `RenderStage.getKind()` (`StageKind.EFFECT` or `StageKind.LIGHTING`), the ambient color with `getAmbient()`, and the lights with `getLightCount()` and `getLightX(i)`, `getLightY(i)`, `getLightRadius(i)`, `getLightColor(i)`, `getLightIntensity(i)`, read from the buffer without a copy; `RecordingBackend` records them as `RecordedStage` (its kind, its ambient color, its `RecordedLight`s).
  - `ambient` and `color` are `0xRRGGBB` values; the alpha byte is ignored. An ambient of `0xFFFFFF` leaves the frame unchanged where no light reaches; `0x000000` is total darkness.
  - `x` and `y` are logical-frame pixels relative to the viewport of the stage, as the positions of the entries; `radius` is in pixels, finite and positive; `intensity` is finite and not negative, `1` for the color as given, more to saturate.
  - `light` without a lighting stage since the last clear throws `IllegalStateException`; a value out of range throws `IllegalArgumentException`; nothing is added then.
- **Light map.** For each pixel of the viewport of the stage, with `p` its center (`i + 0.5`, `j + 0.5` from the top-left corner of the viewport), each light `k` at distance `d_k = |p − (x_k, y_k)|` contributes, per channel `c`:
  - `T_k,c = round(C_k,c × I_k × f(d_k / r_k) × D_k)`, with `f(t) = (1 − t)²` for `t < 1` and `0` otherwise, `C` the light color channel (`0` to `255`), `I` its intensity, `r` its radius, and `D_k` the diffuse factor of the normal maps (`1` until batch 3, and wherever no normal is drawn);
  - the light map is `L_c = min(255, A_c + Σ_k T_k,c)`, with `A` the ambient channel.
- **Frame.** Inside the viewport, each channel of the frame becomes `d' = d × L_c / 255`, rounded half up on the CPU; the frame stays opaque. A GPU backend agrees within 2 units per channel (the tolerance of ADR-0196). The layers after the lighting stage are drawn unlit: the heads-up display, and the glowing parts a game draws after it (fire, eyes, lamps).
- **Several stages.** Each lighting stage has its own lights and its own light map: one per view of a split screen, or one per depth of a world.
- **GPU** (`render-opengl`). A light-map target of the logical size, cleared to the ambient color inside the viewport (scissor), each light drawn as one quad over its bounding square with the blend function `(ONE, ONE)` (the target clamps each sum at 1, as `min` does), the fragment computing `f` from an offset in radius units given by the vertex stage (so that the precision of OpenGL ES 2.0 is enough far from the origin); then the light map is drawn over the frame inside the viewport with the blend function `(DST_COLOR, ZERO)` on the colors and `(ZERO, ONE)` on the alpha.
- **CPU** (`render-awt`). A light map of `int` channels for the viewport, each light added over its bounding square clipped to the viewport, then the frame multiplied; the arrays grow to the largest viewport once.
- **Cost.** CPU: the area of each light plus the area of the viewport; GPU: one quad per light and one draw of the viewport per stage. The number of lights is not limited.

### Normal maps (point 4, batch 3, `REQ-SPRITE-017`)

- **API.** `normalMap(texture)` on the command buffer sets the normal map of the last entry, as the other chained setters do: a texture of the backend's store, read with the source rectangle, the transform and the sampling of the entry's own texture; each `add` starts the entry without one. A light gains a height (a chained setter on the last light, or a parameter; reviewed in the pull request of batch 3): finite and not negative, in pixels above the frame plane, **half its radius by default**.
- **File convention.** Tangent-space normals as most 2D normal-map tools write them, the OpenGL convention: red to the right, green up, blue toward the viewer, each channel `(n + 1) / 2 × 255`; the alpha is ignored. A texel is decoded to `n = normalize(2 × c / 255 − 1)`; a texel decoding to a zero vector is read as no normal.
- **Normal image.** One image of the logical size per frame, every pixel *no normal* at the start of the frame. Each `NORMAL` entry (an `ADDITIVE` or `MULTIPLY` entry writes no normal: it is light or shade) writes, in the presentation order, to each pixel it covers with an opacity of at least one half (texel alpha × tint alpha × alpha ≥ 0.5): its normal, read from its normal map, when it has one; *no normal* when it has none, so that a sprite without a normal map over a normal-mapped wall is lit flat. The normal follows the entry: rotated by its rotation (counter-clockwise on screen: `(nx cos θ − ny sin θ, nx sin θ + ny cos θ)`, `y` up), `nx` negated by a negative horizontal scale and `ny` by a negative vertical one. The image keeps 8 bits per component, encoded as the file convention, on every backend.
- **Diffuse factor.** At a pixel with a normal `n`, `D_k = max(0, n · normalize(l))`, with `l = (x_k − p_x, p_y − y_k, h_k)` (the vertical axis turned up, `h_k` the height of the light); at a pixel with no normal, `D_k = 1`. A lighting stage reads the normal image as drawn by the entries before it.
- **Cost.** The normal image is drawn only in a frame that has a lighting stage and at least one entry with a normal map: otherwise `D = 1` everywhere and nothing more is drawn. GPU: a second draw of the entries up to the layer of the last lighting stage, into a second target, by a program reading two textures (coverage from the entry's texture, the normal from its map); OpenGL ES 2.0 has no multiple render targets. CPU: the normals of each entry drawn by the same transform as its colors into a scratch area, rotated on the CPU.

### Helpers and example (batch 4)

- `Sprite` and `AnimatedSprite` (`graphics`) take a normal-map image of the size of their image or sheet, and write it on the entries they add; a `TileMap` (`tilemap`) takes a normal-map tileset of the size of its tileset, and `TileMapChunks` bakes a normal chunk beside each chunk (ADR-0158). A game loads a normal map as any image, through the `ImageCache`: the engine imposes no file name.
- An example in `examples` (desktop and headless test): a dark room with an ambient color, a torch following the pointer, a normal-mapped wall and sprite, a heads-up display drawn after the lighting layer, and an effect after the world layer turned on and off by a key.

## Envisaged APIs / contracts

On `CommandBuffer` (`render-api`): an effect stage, a lighting stage, a light and its height, the normal map of an entry, with their getters for the backends and the read path of `RenderCommand` (ADR-0156), and the stages and lights read by rank, by layer order. The buffer is already long: the batches may keep the stages and lights in a package-private holder the buffer delegates to. `RecordingBackend` and `RecordedCommand` (`test-support`) record the stages, the lights and the normal map. No AWT, OpenGL or Android type in `render-api` (`REQ-DISPLAY-006`). Signatures are proposed by the batches under [`../conventions.md`](../conventions.md) and reviewed in their pull requests.

## Batches (order)

`OQ-215` is answered and ADR-0209 is ACCEPTED (2026-12-06); batches 1 and 2 are done (2026-12-06), batch 3 is next. Each batch reads this page (the sections named), ADR-0209 and the files listed; its report ends with the prompt of the next one.

1. **Screen-space effects per layer** (`REQ-FILTER-009`). The stage storage and the effect on `CommandBuffer`, its read path; `render-awt` (CPU), `render-opengl` (the effect target, the passes at the logical size, the copy inside the viewport; `GlSprites` flushing its batch at a stage); `RecordingBackend`; `RenderBackendContract` checks through the capture: an effect after layer 0 changes the entries of layer 0 and not those of layer 1, an effect in a viewport leaves the outside unchanged, two effects of one layer in their order, an unsupported effect skipped, the stages removed by `clear()`, steady state allocates nothing; `AndroidRenderParityTest` draws one effect. Depends on: nothing. Read: this page, "Stages" and "Screen-space effects per layer"; ADR-0209; [`output-filtering.md`](output-filtering.md) "Expected behavior"; `CommandBuffer`, `RenderCommand`, `CustomFilter`, `CpuFilter`, `FilterPass`, `PassScale`, `RenderBackendContract`, `AwtRenderBackend`, `AwtFrame`, `AwtCpuChain`, `GlRenderBackend`, `GlSprites`, `GlChain`, `GlPassFilter`, `GlTarget`, `RecordingBackend`. Acceptance: the contract on `render-awt`, over `FakeGl` and on desktop OpenGL (platform test); the parity of an effect on the desktop and on the Android emulator. Model Opus, effort `high`.
2. **2D lights** (`REQ-SPRITE-016`). The lighting stage and the lights on `CommandBuffer`; the light map on `render-awt` and `render-opengl`; `RecordingBackend`; the contract: the formula at known pixels (ambient only, one light at its center, at half its radius, beyond it, two lights summed and clamped, an intensity above 1), the layers after the stage unlit, the viewport, two stages; the parity tests. Depends on: batch 1 (the stages). Read: this page, "Stages" and "2D lights"; ADR-0209; the classes of batch 1. Acceptance: the contract on the three bindings; the desktop and Android parity within 2 units; an allocation test of a frame with lights. Model Opus, effort `high`.
3. **Normal maps** (`REQ-SPRITE-017`). The normal map of an entry and the height of a light; the normal image and the diffuse factor on `render-awt` and `render-opengl`; `RecordingBackend`; the contract: a flat normal map, a normal map facing a light and one facing away, a rotated and a flipped entry, an entry without a normal map over a normal-mapped one, an `ADDITIVE` entry writing no normal, a frame without normal maps drawing no normal image (over `FakeGl`); the parity tests. Depends on: batch 2. Read: this page, "Normal maps"; ADR-0209; the classes of batches 1 and 2. Acceptance: as batch 2. Model Opus, effort `high`.
4. **Helpers and the example**. The normal maps of `Sprite`, `AnimatedSprite`, `TileMap` and `TileMapChunks`; the example and its headless test; `api-index.md`, [`../engine-features.md`](../engine-features.md) and this page's state. Depends on: batch 3. Read: this page, "Helpers and example"; `Sprite`, `AnimatedSprite`, `TileMap`, `TileMapChunks`, `GlowExample` and its test. Acceptance: the unit tests of the helpers, the example test. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

The stages and lights are written by the runtime thread in the render phase, with the entries, and read by the backend in `present` (ADR-0018); the buffer stays not thread-safe. The backends own their extra targets and arrays (the effect target, the light map, the normal image), made at the first frame that needs them and at each new context, kept while the backend lives and released with it; on a context loss they are made again like the other targets (ADR-0047, ADR-0114). The game owns its normal-map textures, released through the texture store like any other.

## Units and Android/DEX compatibility

Pixels of the logical frame for every position, radius and height; colors `0xRRGGBB` with channels from `0` to `255`; rotations in degrees, counter-clockwise on screen (ADR-0026). The GPU paths use OpenGL ES 2.0 only: framebuffer objects, `glBlendFuncSeparate`, the scissor test and two texture units, all already used by the renderer or in the core of OpenGL ES 2.0; the shaders stay GLSL ES 1.00. The CPU paths use `int`, `float` and `double` arithmetic only. Nothing new to verify beyond the check of [`../android-compatibility.md`](../android-compatibility.md) in each batch.

## Dependencies

No new dependency between modules: `render-awt`, `render-opengl` and `test-support` already depend on `render-api`; `graphics` and `tilemap` already write render commands. No third-party library.

## Tests

- Unit tests: the stage and light storage of `CommandBuffer` (refusals, defaults, order, growth, steady state); the light map and the normals over `FakeGl` (blend functions, draws per light, no normal image without normal maps); the helpers of batch 4.
- Contract tests: the pixels of each stage in `RenderBackendContract` through the capture (ADR-0199), bound by `render-awt`, `render-opengl` over `FakeGl` (calls only) and on desktop OpenGL (platform test).
- Integration tests: the example test of batch 4.
- Platform/performance tests: `DesktopRendererParityTest` (AWT against desktop OpenGL) and `AndroidRenderParityTest` (OpenGL ES on the emulator against the formulas) for an effect, a lighting and a normal map; allocation tests of a frame with stages on `render-awt` (`AllocationMeasure.steadyState`).

## State

Proposal written and decided on 2026-12-06 (`OQ-215`, [ADR-0209](../decisions/0209-lights-normal-maps-and-effects-after-a-layer.md)). Batch 1 done on 2026-12-06: `CommandBuffer.effect(layer, filter)` adds an effect stage, read by the backends through `getStageCount()` and `readStage(rank, RenderStage)`; `render-awt` runs the `CpuFilter` of the effect, `render-opengl` its shader or passes into a second target then copies it inside the viewport with the scissor test, `RecordingBackend` records the stages (`getStages(index)`, `RecordedStage`). Checked by `RenderBackendContract` on the three bindings (pixels on `render-awt` and desktop OpenGL), `DesktopRendererParityTest` and `AndroidRenderParityTest.testEffectParity`. Batch 2 done on 2026-12-06: `CommandBuffer.lighting(layer, ambient)` adds a lighting stage and `light(x, y, radius, color, intensity)` a point light to the last one, read by the backends through `RenderStage.getKind()` (`StageKind`), `getAmbient()` and the indexed light getters; `render-awt` adds each light into an `int` light map over its bounding square clipped to the viewport and multiplies the frame (`AwtLighting`), `render-opengl` clears a light-map target to the ambient color, draws each light as one quad of its bounding square clipped to the viewport with `(ONE, ONE)`, in batches of 256, then multiplies the frame with `(DST_COLOR, ZERO)` (`GlLights`); `RecordingBackend` records the lightings (`RecordedStage`, `RecordedLight`). Checked by `RenderBackendContract` on the three bindings (pixels on `render-awt`, exact, and desktop OpenGL, within 2 units), `GlRenderBackendTest` over `FakeGl`, `AwtFrameAllocationTest.testLightingsAllocateNothing`, `DesktopRendererParityTest` and `AndroidRenderParityTest.testLightingParity`. Batch 3 is next.

## Acceptance criteria

- [ ] Requirements covered.
- [ ] API reviewed in the pull request.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc.
- [ ] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 330
phase: 5–6
modules: `render-api`, `render-awt`, `render-opengl`, `test-support`, `graphics`, `tilemap`, `examples`
requirements: REQ-FILTER-009, REQ-SPRITE-016, REQ-SPRITE-017
batches: 4
done: 1, 2 (2026-12-06, ADR-0209)
remaining: 3 and 4; next: batch 3 (normal maps)
next-rank: 3
-->
