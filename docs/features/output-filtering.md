# Feature: output filtering

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 2, after screen and display modes
- Affected modules: `render-api`, `render-awt`, `render-opengl`, `resources`, `test-support`, `examples`
- Requirements: `REQ-FILTER-001` to `REQ-FILTER-008`, `REQ-DISPLAY-004`, `REQ-DISPLAY-005`, `REQ-DISPLAY-008`
- Applicable ADRs: [`ADR-0002`](../decisions/0002-display-modes-resolution-and-output-filtering.md), [`ADR-0006`](../decisions/0006-display-scaling-effective-result-and-fallback-orders.md), [`ADR-0025`](../decisions/0025-filter-implementation-shaders-and-display-settings.md), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md), [`ADR-0046`](../decisions/0046-display-state-owned-by-the-platform-and-presentation-geometry.md), [`ADR-0047`](../decisions/0047-render-api-texture-pixel-data-and-shader-resource-keys.md), [`ADR-0049`](../decisions/0049-interface-catalog-and-contract-skeleton.md), [`ADR-0062`](../decisions/0062-filter-chain-shape-and-per-filter-fallback.md), [`ADR-0063`](../decisions/0063-render-awt-cpu-filters-scale2x-stand-in.md), [`ADR-0064`](../decisions/0064-custom-filter-registration-and-cpu-chain-of-render-awt.md), [`ADR-0124`](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md), [`ADR-0127`](../decisions/0127-lwjgl-full-screen-display-modes-and-crt-filter.md), [`ADR-0131`](../decisions/0131-shader-filter-parameters-vertex-stage-frame-count-and-tunable-crt.md)
- Open questions involved: none

## Objective

Let a game choose how the logical frame is filtered when presented on the output surface, with the same code on every platform.

## Out of scope

Per-layer filtering (ADR-0002, decision 3A); screen and display modes (see [`display-modes.md`](display-modes.md)); texture sampling of sprites (nearest-neighbor, ADR-0033).

## Expected behavior

- Standard identifiers: `NONE`, bilinear, `HQ2X`, CRT, with a capability query. `NONE` samples nearest-neighbor when the logical frame is scaled; there is no separate nearest identifier.
- Filters form an ordered chain: scaling filters (`NONE`, bilinear, `HQ2X`) resample the logical frame to the output size; post filters (CRT) run on the scaled output; no filter changes the scaling policy.
- Fallback per filter: CRT skipped where a backend lacks it; `HQ2X` → bilinear → `NONE`; the platform resolves the chain against the filters of the attached render backend and reports each fallback in its effective result (ADR-0046).
- `render-awt` implements `NONE`, bilinear and `Scale2x` on the CPU (`Scale2x` stands in for `HQ2X` until its license record exists), and CRT on the CPU since batch 4 (ADR-0127, superseding the GPU-only CRT of ADR-0033). `render-opengl` implements them with shaders: `NONE`, bilinear and the custom filters since [`android-frontend.md`](android-frontend.md) batch 1 (ADR-0114, uniforms `u_source`, `u_sourceSize`, `u_outputSize`, `u_time`), CRT since batch 4 (ADR-0127, on Android and the desktop), `HQ2X` with batch 4 after its license record.
- Shaders: GLSL ES 1.00 feature set, no `#version` line or precision qualifier in the file (the backend prepends `#version 100` or `#version 120`, and on OpenGL ES 2.0 the highest fragment precision for `float` and `int` to both stages of a filter), `.vert` and `.frag` resources loaded through `resources`; standard uniforms: source texture, source size, output size (pixels), presentation time (seconds), frame count (`u_frameCount`, the frames presented before, since batch 5), and one `uniform float` per parameter of the filter, named as the parameter (ADR-0131).
- Custom filters: a registry id (`namespace:name`), registered explicitly on the backend at startup, declared as scaling or post filter, providing a fragment shader resource (`ResourceKey`, ADR-0047) with an optional vertex shader resource (since batch 5), a CPU implementation over `int[]` ARGB buffers, or both; a backend lacking the needed implementation skips it and reports the skip.
- Parameters (since batch 5, ADR-0131): a filter declares named `float` parameters (`FilterParameter`: a default, a minimum, a maximum); the game reads and changes their values on the render backend at any time (`RenderBackend.setParameter`), a value outside the range is refused, a change is used from the next frame; a CPU implementation receives them through `CpuFilter.setParameter`. The standard CRT declares `scanline`, `mask` (an aperture grille), `curvature` and `vignette`, whose defaults keep the look of batch 4.
- Changes apply at a frame boundary and are reported through the effective result; simulation state is untouched.

## Envisaged APIs / contracts

Responsibilities in [`../architecture/contracts.md`](../architecture/contracts.md) (Display modes, resolution and output filtering); canonical type names in [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md) (`OutputFilter`, `ScalingPolicy`); signatures are written by the batch: filter identifier, chain, capability query, custom filter contract (CPU and shader forms). `OutputFilter` and the custom filter contract are declared by the contract skeleton (ADR-0049, [`contract-skeleton.md`](contract-skeleton.md)); the batches below implement them.

## Batches (order)

1. Identifiers, chain, capability query and fallback with fake backends (`REQ-FILTER-001`, `REQ-FILTER-002`).
2. CPU filters in `render-awt`: `NONE`, bilinear, `Scale2x` (`REQ-FILTER-004`).
3. Custom filter extension point (`REQ-FILTER-003`).
4. `HQ2X` after its license record; the GPU `HQ2X` and CRT on `render-opengl` with [`android-frontend.md`](android-frontend.md) batch 5 and on the desktop with [`platform-lwjgl.md`](platform-lwjgl.md) batch 2, whose batch 1 gave the desktop binding (Phase 4, ADR-0124). The CRT part is done (2026-12-01, ADR-0127), on `render-opengl` and, at the owner's request, on `render-awt`; the `HQ2X` part waits for its license record.
5. Shader filters (`REQ-FILTER-005`, `REQ-FILTER-006`, ADR-0131): filter parameters with a default and a range, changed by the game at any time; the optional vertex shader of a custom filter; the frame-count uniform; the standard CRT tunable, with an aperture grille; examples `CrtExample` (headless) and `CrtLwjgl` (desktop OpenGL).
6. Existing shaders and passes (`REQ-FILTER-007`, `REQ-FILTER-008`, ADR-0131): a filter as an ordered list of passes (scale relative to the source, to the output or absolute; nearest or linear sampling; the original frame and the previous pass as inputs); libretro GLSL shader files and `.glslp` presets loaded as custom filters, their `#pragma parameter` lines as filter parameters, the engine shipping none of them and the game recording their license as assets (ADR-0023); on `render-opengl`, desktop and Android; CPU backends skip such filters, which have no CPU implementation, and report the skip.

## State (2026-12-01)

Batch 1 (2026-11-26), identifiers, chain, capability query and fallback, with the example `OutputFilterExample` and its API-index row. The identifiers (`OutputFilter`, `FilterKind`), the capability query (`RenderBackend.isSupported(OutputFilter)`, `NONE` always implemented) and the resolution against the attached backend in the shared `DisplayState` came with the contract skeleton and platform and rendering batch 1. This batch adds what the page leaves open, decided by ADR-0062 (owner delegation) within ADR-0006 and ADR-0033:
- Chain shape: at most one scaling filter, before every post filter, no filter twice. `DisplayRequest` refuses another shape with an `IllegalArgumentException`, a programming error and not a missing capability. Without a scaling filter, the frame is scaled with `NONE`.
- Fallback order on the identifier: `OutputFilter.fallback()` gives bilinear for `HQ2X`, `NONE` for bilinear and every other scaling filter (custom ones included), and `null` for `NONE` and every post filter.
- Resolution: `DisplayState` walks each requested filter along its fallbacks to the first one the backend implements. A replaced scaling filter is reported as `"Output filter lionengine:hq2x not implemented by the render backend, lionengine:bilinear used"`, and a missing post filter is skipped as before (`"Output filter not implemented by the render backend, skipped: lionengine:crt"`). The reasons follow the chain order, and `NONE` stays out of the effective chain. A missing capability never throws.
- Tests: `OutputFilterTest.testFallback`; `DisplayRequestTest.testChainShape`; `DisplayStateTest` (`testFilterWithBackend`, `testFilterFallback`: `HQ2X` to bilinear, to `NONE`, a custom scaling filter to `NONE`); `PlatformContract` (`testFiltersOfBackend`, `testFilterFallback`: applied at the frame boundary and announced to the display listeners) on the headless platform and, under a display, on `AwtPlatform`; `AwtDisplayTest.testFilters`; `OutputFilterExampleTest` with the fake `RecordingBackend`; device tests `RenderTest.testFilterFallback` and `PlatformTest` on API 21.

Batch 2 (2026-11-26), the CPU filters of `render-awt`. The details this page leaves open follow ADR-0063 (owner delegation), within ADR-0025 and ADR-0033:
- `AwtRenderBackend.isSupported` answers `true` for `NONE`, `BILINEAR` and `HQ2X`, and `false` for CRT and every custom filter, which are skipped and reported (custom filters come with batch 3).
- `NONE` and `BILINEAR` are drawn by Java2D with the interpolation hints `NEAREST_NEIGHBOR` and `BILINEAR`. Java2D is part of the JDK, not a filter library.
- `HQ2X` is drawn by an own `Scale2x` (AdvMAME2x) until the license record of `HQ2X`; the effective result names `HQ2X`. At a presentation scale of 2 or more on both axes, the logical frame is doubled into a buffer kept by the backend, then sampled nearest-neighbor to the geometry. Below 2, it is drawn as `NONE`.
- No allocation per frame: the arrays and the doubled image are created at the first `HQ2X` frame. The pixels are copied with the raster's `getDataElements` and `setDataElements`, which keeps Java2D's acceleration of the frame.
- The scaling step is the package-private `AwtPresenter`, which draws on any `Graphics2D`, so the golden images are checked headless.
- Tests: `Scale2xTest` (a checkerboard computed by hand, straight edges and uniform images only doubled, invalid sizes, no allocation); `AwtPresenterTest` (golden images of `NONE`, `BILINEAR` and `HQ2X` at a scale of 2, `HQ2X` below 2 drawn as `NONE`, no allocation in steady state); `AwtRenderBackendTest` (`testArguments`: supported filters; `testFiltersOnPlatform`: `HQ2X` kept and CRT skipped through the platform); window test `AwtRenderBackendWindowTest` (`testPresent`: a sharp edge with `NONE`; `testPresentBilinear`: the edge mixes both colors on screen).

Batch 3 (2026-11-26), the custom filter extension point, with the example `ScanlinesExample` and its API-index row. The details this page leaves open follow ADR-0064 (owner delegation), within ADR-0033 and ADR-0062:
- Registration: `RenderBackend.register(CustomFilter)`, on the runtime thread. A `null` filter, a `null` or standard identifier (`OutputFilter.isStandard()`, which compares the id whatever the kind), or an id already registered is an `IllegalArgumentException`. The platform reads the capabilities at each resolution, so a filter applies from the next request or resize; registering before the start makes it part of the first one.
- The implementation each backend needs: `isSupported` is `true` for a registered filter named with its registered kind, when it has the implementation the backend runs (the `CpuFilter` for `render-awt`, the fragment shader for a GPU backend). Otherwise it is skipped, or falls back to `NONE` if it scales (ADR-0062), and this is reported. The `RecordingBackend` of `test-support` acts as a GPU backend.
- The CPU chain of `render-awt` (`AwtFilters`, `AwtCpuChain`, package-private), when the effective chain holds a custom filter: the frame is scaled to the geometry size by the custom scaling filter, or by the standard one of ADR-0063; each post filter then runs on that buffer in the chain order, and the result is drawn at the geometry position. The filters see opaque `0xAARRGGBB` pixels; the alpha they write is ignored. The buffers are created at the first frame of a geometry size and each `CpuFilter` is read once at registration, so a frame allocates nothing. An empty geometry draws nothing.
- Tests: `RenderBackendContract` (`testRegisterRefused`, `testRegisteredImplementations`), bound on `RecordingBackend` as a GPU backend and on `AwtRenderBackend` as a CPU backend; `OutputFilterTest.testIsStandard`; `AwtFiltersTest` (supported filters, a post filter at the geometry size and position on opaque pixels, the chain order, a custom scaling filter, an empty geometry, no allocation); `ScanlinesExampleTest` (applied on the CPU renderer, skipped and reported on the GPU fake); device test `RenderTest.testFilterFallback` on API 21.
- Batch 4 waits for the license record of `HQ2X` (its CRT part does not); `render-opengl` exists since [`android-frontend.md`](android-frontend.md) batch 1 (ADR-0114), and runs on the desktop since [`platform-lwjgl.md`](platform-lwjgl.md) batch 1 (ADR-0124), which compiles the shaders as `#version 120` there and checks the renderer against `render-awt` in every Linux CI build.

Batch 4, CRT part (2026-12-01, with [`platform-lwjgl.md`](platform-lwjgl.md) batch 2). Owner answers and details in ADR-0127:
- Look (owner answer): scanlines with a slight curvature and a vignette, fixed, no parameter and no time effect. A post filter on the frame scaled to the geometry size: the texture coordinate of each pixel center (from the bottom-left corner) centered to `-1` to `1` and curved, each axis multiplied by `1 + 0.03` times the square of the other one, black outside the source after the curvature; the source read nearest-neighbor under the curved coordinate; the light the scanline times the vignette. The scanline follows the rows of the logical frame counted from the top, `1 - 0.3 * (0.5 - 0.5 * sin(2 * pi * p))` at the position `p` in a row, so at a scale of 2 the upper device row of a logical row keeps its color and the lower one 70 %; the vignette is `1 - 0.2 * 0.5 * (x * x + y * y)` of the curved coordinate, 80 % at the corners. Opaque.
- GPU: the fragment shader `GlShaders.CRT_FRAGMENT` of `render-opengl`, in the subset of GLSL ES 1.00 that GLSL 1.20 accepts, compiled with the header of the context, reading the logical frame size in `u_frameSize`, a uniform of the CRT program only. `GlRenderBackend.isSupported(CRT)` is `true` on Android and the desktop; a chain holding a post filter runs through the render targets of the GPU chain, the CRT in the chain order. Checked with `glslangValidator` as `#version 100` and `#version 120`, and on Mesa llvmpipe.
- CPU (owner answer, superseding the GPU-only CRT of ADR-0033): `AwtCrt` of `render-awt`, the same computation in `double`, the sine of the scanline from a table of 1,024 steps; no allocation; run by the CPU chain of ADR-0064. `AwtRenderBackend.isSupported(CRT)` is `true`.
- Tests: `GlRenderBackendTest` (`testCrt`, `testCrtChainOrder`, `testCrtShader`); `AwtCrtTest` (every pixel against a reference in double precision, the look, the curvature, sizes, no allocation); `AwtFiltersTest.testCrt`; `AwtRenderBackendTest` (CRT supported and kept through the platform); platform tests `LwjglRenderWindowTest.testCrt` (pixels read back from the OpenGL 2.1 context) and `DesktopRendererParityTest` (the CRT on `render-awt` and `render-opengl`, every pixel within 2 units). The Android device does not run a CRT pixel test; the shader is the same string compiled as `#version 100`.

Batch 5 (2026-12-01), the shader filters, with the examples `CrtExample` and `CrtLwjgl` and their API-index rows. Owner answers and details in ADR-0131:
- Contract (owner answer): `FilterParameter` (a record: name, default, minimum, maximum; the CRT constants `CRT_SCANLINE`, `CRT_MASK`, `CRT_CURVATURE`, `CRT_VIGNETTE`; `standard(OutputFilter)`); `CustomFilter.getVertexShader()` and `getParameters()`, default methods (none); `CpuFilter.setParameter`, a default method; `RenderBackend.getParameters`, `setParameter` and `getParameter`; `FilterValues`, the values of one filter as every backend keeps them. A parameter name is a GLSL identifier of at most 64 characters outside the prefixes `gl_`, `u_`, `a_` and `v_`; parameters that are `null`, hold `null` or repeat a name refuse the registration, which registers nothing.
- Values: kept by the backend while it lives, set on the runtime thread at any time, used from the next frame; `NaN`, a value outside the range, or a filter or name not declaring the parameter is an `IllegalArgumentException` and changes nothing. The CRT declares its parameters on every backend, a custom filter whatever its implementations. On the GPU a value is a `uniform float` of the parameter name set at each pass; on the CPU the backend calls `CpuFilter.setParameter` with each default at the registration, then with each change at once.
- Vertex stage: read at the registration with the fragment shader, compiled after the header of the fragment shaders, which now also sets the `int` precision, so that both stages may declare the same uniforms under GLSL ES 1.00; it reads `a_position` (clip coordinates) and `a_texCoord`. A vertex shader alone is no GPU implementation; CPU backends never read shaders.
- Frame count: `uniform int u_frameCount`, the presents of the backend before this one, `0` at the first, wrapping to `0` after `Integer.MAX_VALUE`. A CPU filter counts its own calls.
- Standard CRT (owner answer): `scanline` `0.3` (`0` to `1`), `mask` `0` (`0` to `1`), `curvature` `0.03` (`0` to `0.25`), `vignette` `0.2` (`0` to `1`); the grille keeps the red of the first device column of each group of three from the left of the presented frame, the green of the second and the blue of the third, the other channels multiplied by `1 - mask`. `GlShaders.CRT_FRAGMENT` and `AwtCrt` compute the same.
- Examples: `CrtExample` tunes the CRT, registers its interlace post filter (a vertex shader reading the frame count, a fragment shader reading its parameter `strength`, packaged next to the classes, and a CPU version), and requests `NONE`, the interlace, then the CRT; `CrtLwjgl` shows the scene of `MovingRectangleLwjgl` through it on the LWJGL platform.
- Tests: `FilterParameterTest`, `FilterValuesTest`; `RenderBackendContract` (`testVertexStage`, `testStandardParameters`, `testCustomParameters`, `testParametersRefused`) on the three backends; `GlRenderBackendTest` (`testCrtShader`, `testCrtParameters`, `testVertexStage`, `testFrameCount`, `testVertexShaderAlone`); `AwtCrtTest` (`testTuned`, `testMask`); `CrtExampleTest`; platform tests `LwjglRenderWindowTest.testCrtParameters` (golden image of the tuned CRT on OpenGL 2.1), `DesktopRendererParityTest` (a fifth capture, the tuned CRT on both renderers), `CrtLwjglTest`; device test `AndroidFilterTest` (the vertex stage, the frame count and a parameter as `#version 100`, the CRT grille read back). Every shader of the batch compiles with `glslangValidator` as `#version 100` and `#version 120`.
- Next: batch 6, the passes and the libretro import; the `HQ2X` part of batch 4 still waits for its license record.

Fix (2026-12-01), `BILINEAR` of `render-awt` on Linux, outside the batches, found by `DesktopRendererParityTest`:
- Defect: the XRender pipeline of Java2D uploads an image into a scratch surface it keeps at the largest size drawn so far, and its bilinear interpolation read the texels beyond the right and bottom edges of the logical frame from what an earlier, larger image of the process left there (another window, the frame of a post filter). The last column and the last row of the geometry mixed the frame with those stale pixels.
- Fix: `AwtPresenter` draws a copy of the logical frame bordered by its edge pixels, one on each side, clipped to the geometry and with the same scale as before: a sample beyond an edge reads that edge, as the texture of `render-opengl` clamped to its edge, whatever the Java2D pipeline. The bordered image and its arrays are created at the first `BILINEAR` frame; the clip of the graphics is set back after the draw. No public signature changes.
- Tests: `AwtPresenterTest` (`testBilinearEdges`: each corner of the geometry has the color of the corner pixel, nothing drawn outside the geometry; `testBilinearKeepsClip`; `testBilinearAllocatesNothing`); platform test `AwtPresenterScreenTest.testBilinearEdges` (a black frame stays black on an accelerated image of the screen after a larger image was drawn there; it fails without the border under Xvfb).

## Lifecycle and concurrency

Filter resources (shaders, intermediate buffers) belong to the backend, are created on the render thread and recreated after a context loss (ADR-0019). Requests come from the runtime thread and apply at the next frame boundary.

## Units and Android/DEX compatibility

Pixels; time uniform in seconds. Own implementations only, no third-party filter library; `HQ2X` code ported from a reference implementation needs its row in [`../dependencies.md`](../dependencies.md) before merge. Shaders use the common subset of desktop OpenGL 2.1 and OpenGL ES 2.0.

## Dependencies

`render-api` on `core` and `resources` (shader keys, ADR-0047); `platform-api` on `render-api` (filter chain in the display request, ADR-0046); backends on `render-api`, `platform-api`; `render-opengl` on `resources` to open shaders. Forbidden: AWT, OpenGL or Android types in `render-api`.

## Tests

- Unit tests: identifiers, capability query, chain ordering and fallback, CPU scalers on small reference images, filter parameters and their values.
- Contract tests (`render-api` test JAR, ADR-0045): fallback reported, never throws on a missing capability, frame-boundary application, custom filter on fake GPU and CPU backends, vertex stage and parameters on every backend.
- Integration tests: headless, fake capabilities.
- Platform tests: golden images for `NONE`, bilinear, `HQ2X`/`Scale2x` (AWT, OpenGL); CRT on OpenGL, tuned by its parameters; a filter with a vertex stage on an Android device.

## Acceptance criteria

- [ ] Requirements covered.
- [ ] API reviewed in the pull request.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc.
- [ ] Headless example (request a filter, print the effective result), API-index entry, traceability updated.
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified.
