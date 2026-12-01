# Feature: Android frontend

**Status: VALIDATED for batch 1 ([ADR-0114](../decisions/0114-android-platform-opengl-es-renderer-and-examples.md), owner answers of 2026-12-01) and batch 2 ([ADR-0116](../decisions/0116-android-asset-provider-and-bitmapfactory-decoder.md), owner answers of 2026-12-01). Batches 3 to 6 are PROPOSED: their order and content are the plan of the batch-1 pull request, and each batch settles its open points in its own question round before it is implemented.**

- Owner: project owner
- Roadmap phase: Phase 4
- Affected modules: `render-opengl` (shared, Maven), `platform-android`, `resources-android`, `graphics-android`, `input-android`, `audio-android` (Android library modules of the Gradle build, ADR-0037), the Gradle applications `android/examples` and `android/verification`
- Requirements: `REQ-FE-001`, `REQ-FE-002`, `REQ-FE-003`, `REQ-PLATFORM-002`, `REQ-RT-008`, `REQ-RT-010`, `REQ-SPRITE-004` (Android parity), `REQ-SPRITE-009`, `REQ-SPRITE-010`, `REQ-FILTER-002`, `REQ-FILTER-003`, `REQ-DISPLAY-001` to `REQ-DISPLAY-008`, `REQ-RES-002`, `REQ-IN-002`, `REQ-AUDIO-001` to `REQ-AUDIO-003`, `REQ-NET-013` (the multicast lock), `REQ-PERF-002`, `REQ-TECH-006`, `REQ-TECH-007`, `REQ-DOC-001`, `REQ-DOC-002`, `REQ-CORE-006`
- Applicable ADRs: [`ADR-0012`](../decisions/0012-platform-and-build-baseline.md), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0020`](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md), [`ADR-0022`](../decisions/0022-optional-multiplayer-audio-backends-reference-frontend-and-surface-hand-off.md), [`ADR-0025`](../decisions/0025-filter-implementation-shaders-and-display-settings.md), [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md), [`ADR-0035`](../decisions/0035-input-actions-devices-and-step-edges.md), [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md), [`ADR-0043`](../decisions/0043-display-v11-scope-default-monitor-device-pixels.md), [`ADR-0044`](../decisions/0044-java-21-shared-level-and-api-21-constraints.md), [`ADR-0046`](../decisions/0046-display-state-owned-by-the-platform-and-presentation-geometry.md), [`ADR-0047`](../decisions/0047-render-api-texture-pixel-data-and-shader-resource-keys.md), [`ADR-0052`](../decisions/0052-background-frame-rate-and-disposal-after-a-failed-scene-call.md), [`ADR-0054`](../decisions/0054-decoded-image-size-limits.md), [`ADR-0064`](../decisions/0064-custom-filter-registration-and-cpu-chain-of-render-awt.md), [`ADR-0070`](../decisions/0070-audio-javasound-desktop-backend.md), [`ADR-0110`](../decisions/0110-network-server-information-lan-discovery-and-multicast-lock.md), [`ADR-0114`](../decisions/0114-android-platform-opengl-es-renderer-and-examples.md), [`ADR-0116`](../decisions/0116-android-asset-provider-and-bitmapfactory-decoder.md)
- Open questions involved: `OQ-176`, `OQ-177` and `OQ-184` resolved by ADR-0117 (the `composition` wiring calls the audio master pause, a game calls it until then; the reference device is a physical mid-range phone of about 2015; `multiplayer`'s `Host` holds the multicast lock, a `network`-only game holds it itself), `OQ-181` (packaged resources; settled on Android by the asset provider of batch 2), `OQ-187` (releasing cache content after the loop stopped, found by batch 2, resolved by ADR-0119), `OQ-188` (GIF transparency lost on API 21 and 22, found by batch 2, resolved by ADR-0120)

## Objective

The same game code runs on Android from API 21 as on the desktop: an activity hosts the platform, the game draws through OpenGL ES 2.0, reads its files from the application assets, decodes the common image formats, plays with touch, keys and gamepads, hears its sounds and music, and the showcase games are playable on a phone. This page is to Android what [`platform-and-rendering.md`](platform-and-rendering.md) batch 3, [`input.md`](input.md) batch 2, [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) batch 6, [`sprite-sheet.md`](sprite-sheet.md) batch 5 and [`display-modes.md`](display-modes.md) were to the AWT desktop.

## Out of scope

The desktop binding of `render-opengl` (with the GPU filters of [`output-filtering.md`](output-filtering.md) batch 4); Vulkan; multi-window, picture-in-picture and foldable postures beyond a resize; Android TV and Wear specifics; saving the game state across a process death (the game's job); store packaging, signing and in-app services.

## Expected behavior

### Renderer (`render-opengl`, batch 1)

- Shared module, no GL library: it declares `Gl`, the OpenGL ES 2.0 functions it calls (GL names and arguments; `glTexImage2D` without level and border, always `0`), and the capability `GlContext` (`getGl()`, `getGeneration()`: the generation of the context current on the calling thread, increased at each new context, `0` without one), implemented by the platform that owns the context (ADR-0114).
- `GlRenderBackend(Platform, Resources)` implements `RenderBackend` and binds its contract suite. It draws as `render-awt` does: a render target of the logical frame size cleared to opaque black, nearest-neighbor, ascending layer then submission order, viewport clip (scissor) and offset, pivot at the position, rotation counter-clockwise on screen, scale, colors multiplied by the tint, opacity by the tint alpha times the alpha, straight-alpha blending, only the part of a source rectangle inside its texture; batches of at most 1,024 quads sharing a texture and a viewport; then the surface cleared to black and the frame drawn into the presentation geometry in device pixels.
- Textures: the pixel array kept until release (ADR-0047), uploaded as RGBA at the first use or at `prepare`, uploaded again in a new context; larger than `GL_MAX_TEXTURE_SIZE`: drawn as nothing. Without a current context, `present` draws nothing and `release` only forgets.
- Filters: `NONE`, `BILINEAR`, and the custom filters with a fragment shader (read at registration from the resources, compiled at first use per context). Shader file: no `#version`, no precision qualifier (the backend prepends `#version 100` and the highest fragment precision); standard uniforms `u_source`, `u_sourceSize`, `u_outputSize`, `u_time`; varying `v_texCoord`, `(0, 0)` at the bottom-left of the source. Chain with a custom filter: scaled into a target of the geometry size (custom scaling filter or standard), each post filter into the other target, result drawn unscaled. `HQ2X` (falls back to bilinear) and CRT (skipped) come with output-filtering batch 4.
- Failures: a shader that does not compile, a program that does not link, an incomplete framebuffer throw an `IllegalStateException` with the log of the driver (fail-fast, ADR-0017); a missing filter shader fails its registration (`ResourceException`).
- A frame allocates nothing in steady state.

### Platform object (`platform-android`, batch 1)

- `AndroidPlatform(activity, logicalWidth, logicalHeight, request, logSink)`, created in the activity's `onCreate` on the main thread; the game keeps its own activity (any base class) and forwards nothing: the platform observes it through `Application.ActivityLifecycleCallbacks`. `start(driver, inbox)` returns at once; the surface (`getView()`, a `GLSurfaceView`) becomes the content of the activity unless the game placed it in its own layout, takes the focus, keeps the screen on, and the system bars are hidden.
- Loop: on the GL thread, one iteration per frame, paced by the display; a pending display request applied before the iteration.
- Lifecycle: pause pauses the loop and the GL thread (no background rendering; ADR-0052 does not apply), resume resumes without catch-up, both posted as events; window focus posts the focus events; the back key, or the back callback from API 33 (the only path for a game that opts in for back callbacks or targets API 36+), posts a close request, applied with the close listeners; when the loop stops or fails the activity finishes; when the activity is destroyed the loop stops, the GL thread ends (the surface is detached and the thread joined, so the caches it used accept their release on the main thread, ADR-0119) and the worker pool closes. The game releases its scenes in `onDestroy` after `super.onDestroy()`, and declares the configuration changes it handles (`orientation|screenSize|screenLayout|keyboardHidden` at least) so that a rotation resizes the surface.
- Context: each context after the first posts `CONTEXT_LOST` then `CONTEXT_RESTORED`; the renderer makes its objects again.
- Display (batch 1): `FULL_WINDOW` only (system bars hidden), `WINDOWED` and `FULL_SCREEN` fall back to it and are reported; one display mode, the current one of the default display (real size in device pixels, refresh rate, bit depth `0`); the surface size `0` until the GL thread reports it.
- Capabilities: `GlContext`; `MulticastLock` on a device with Wi-Fi. Worker pool: 1 worker. Log sink: `AndroidLogSink` (tag `lionengine`).

### Examples and verification (batch 1)

- `android/examples` (Gradle application): one activity per example; `MovingRectangleAndroid` runs the scene `MovingRectangle` of `lionengine-examples` unchanged (its source copied into the generated sources by the task `sharedExamples`).
- `scripts/check-api-index.py` also reads the classes Gradle compiles; Android rows are checked when the Gradle build ran, `--android` requires it (android CI job).
- Device test `AndroidPlatformTest` on the test activity `GameActivity` of `android/verification`.

### Assets and images (`resources-android`, `graphics-android`, batch 2)

- `resources-android`: `AssetProvider(assets, root)`, a read-only `ResourceProvider` over the `AssetManager` of the application; the key `a/b.png` is the asset `root/a/b.png`, the root a folder with the rules of a key path or `""` for the asset root, never escaped (a key has no `..` segment); `has` opens and closes the asset, so a folder, a missing asset and a key differing by case are absent, as for `open`; a missing asset is `MISSING`, another failure `INACCESSIBLE`; streams owned by the caller; thread-safe. At the asset root the framework's own assets (`images/`, `webkit/`, `sounds/` on many devices) are visible too: a game gives a folder as the root to see none of them. The packaged-resources question of the desktop (`OQ-181`) is answered on Android by this provider.
- `graphics-android`: `BitmapFactoryDecoder()` and `BitmapFactoryDecoder(maxPixels)`, an `ImageDecoder` over `BitmapFactory` for every format the platform decodes (JPEG, GIF, BMP, WebP lossy, lossless and with alpha from API 21), recognized from the content, registered per extension on the image cache, as `ImageIoDecoder`; PNG and GIF stay on the engine decoders, registered by default (the same pixels on every platform, ADR-0120). The stream is read to its end, then the bounds (`inJustDecodeBounds`) are checked against the limits of ADR-0054 before any pixel exists, then the image is decoded unpremultiplied in `ARGB_8888`, unscaled, and copied with `Bitmap.getPixels`: straight-alpha `0xAARRGGBB`, sRGB from API 26; where the platform decoder refuses unpremultiplied pixels (GIF up to API 23, a palette decoder), the image is decoded premultiplied, exact for the opaque and transparent colors of a GIF; API 21 and 22 ignore the transparency of GIF (a platform defect): registered for `gif`, this decoder gives the transparent color opaque there, so GIF stays on the built-in `GifDecoder` by default (`OQ-188`, ADR-0120). First frame of an animated GIF; an animated WebP gives its first frame where the platform decodes it, a decoding error otherwise; a truncated image is refused or partly decoded, as the device does. A stream failure is its `IOException`, content the platform rejects an `ImageDecodingException`.
- Example `DesertRunAndroid` (`android/examples`): the scene `DesertRun` of the desktop example `DesertRunDesktop`, a runner animated from a PNG sheet across a JPEG backdrop, with its files copied into the assets by the task `sharedAssets` and read through an `AssetProvider` rooted at `desert`.

### Input (`input-android`, batch 3, proposed; [`input.md`](input.md) batch 5)

- `AndroidInput` implements `InputDevice` over `DeviceEvents`, registered on the surface of the platform: keys (Android key codes mapped to the engine `Key` codes; repeat ignored), touch pointers (each touch a pointer index in arrival order, the first one also `PointerButton.LEFT`, positions in device pixels converted with the presentation geometry, ADR-0098), gamepads (buttons to `GamepadButton`, sticks, triggers and hat to `GamepadAxis` and the D-pad, one device index per gamepad, hot-plug through `InputManager.InputDeviceListener`, API 16), focus loss releasing everything (ADR-0099).
- Open points: the surface capability the adapter needs (`AndroidSurface` with the view, or a listener hook on `AndroidPlatform`), the back key when the game binds it, the mapping of keys without a desktop equivalent, the maximum number of touch pointers.

### Audio (`audio-android`, batch 4, proposed; [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) batch 9)

- `AndroidAudioBackend` implements `AudioBackend` over one `AudioTrack` in streaming mode (16-bit PCM, the output rate of the device), mixing its voices in software on its own thread as `audio-javasound` does (ADR-0070), with the gain, looping, pause, fades and voice end of the contract; the latency target of 100 ms best effort measured on a device outside CI (`REQ-AUDIO-003`).
- OGG Vorbis decoded by the platform: an `AudioStreamDecoder` over `MediaExtractor` and `MediaCodec` (API 16, buffer methods of API 21), registered as `OggVorbisDecoder` is on the desktop.
- Open points: sharing the software mixer of `audio-javasound` (moved to a shared place) or a copy; the voice count; the audio focus; the master pause on background (called by the game until `composition`, ADR-0117).

### Display and GPU filters (batch 5, proposed)

- `WINDOWED`: the system bars visible, the surface inside the window insets (edge-to-edge windows from API 35); `FULL_SCREEN`: system bars hidden and the display mode selected (`Display.Mode` and `preferredDisplayModeId`, API 23; the refresh rate alone below); display cutouts handled with the insets; the listed modes are those of the device.
- GPU filters on `render-opengl` with [`output-filtering.md`](output-filtering.md) batch 4: `Scale2x` as the `HQ2X` stand-in, then `HQ2X` after its license record, CRT; color-transform parity of `REQ-SPRITE-004` on the device.

### Showcase on Android (batch 6, proposed)

- Neon Rally and Pearl Puff playable in an `android/showcase` application, with touch controls, their files in the application assets (batch 2), the audio paused on background by the game until `composition` exists, the multicast lock held by `Host` or by a game using `network` alone (ADR-0117).
- The Android frame-time and allocation measurement of `REQ-PERF-002` and `REQ-ECS-009` on the reference device that ADR-0117 names, run by the owner.

## Envisaged APIs / contracts

Canonical names (ADR-0037 and this page): `Gl`, `GlContext`, `GlRenderBackend` (`render-opengl`); `AndroidPlatform`, `AndroidLogSink`, `AndroidMulticastLock` (`platform-android`); `AssetProvider` (`resources-android`) and `BitmapFactoryDecoder` (`graphics-android`, ADR-0116); later `AndroidInput` (`input-android`), `AndroidAudioBackend` and the OGG decoder (`audio-android`), names settled by their batches.

## Batches (order)

1. `render-opengl` (binding, capability, renderer with context loss and the GPU chain of custom filters), `AndroidPlatform` with its GL surface, lifecycle, events, display, worker pool and log sink, the `android/examples` application with `MovingRectangleAndroid`, the API index check of the Android classes, the device test (`REQ-FE-001`, `REQ-FE-002`, `REQ-FE-003`, `REQ-PLATFORM-002`, `REQ-RT-008`, `REQ-SPRITE-010`, `REQ-FILTER-002`, `REQ-FILTER-003`, `REQ-CORE-006`, `REQ-DOC-001`).
2. `resources-android` and `graphics-android` (`REQ-RES-002`, `REQ-SPRITE-009`); with an example loading a sprite sheet from the assets.
3. `input-android` (`REQ-IN-002` on Android; [`input.md`](input.md) batch 5); with an example played by touch.
4. `audio-android` (`REQ-AUDIO-001` to `REQ-AUDIO-003` on Android; [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) batch 9); with an example playing an effect and OGG music.
5. Android display modes and the GPU filters (`REQ-DISPLAY-001` to `REQ-DISPLAY-008` on Android, `REQ-FILTER-*` on the GPU with [`output-filtering.md`](output-filtering.md) batch 4, `REQ-SPRITE-004` parity).
6. The showcase games on Android and the Android measurements (`REQ-PERF-002`, `REQ-ECS-009` on Android; ADR-0117).

## Lifecycle and concurrency

The main thread creates and starts the platform and receives the lifecycle callbacks, the focus and the back key; it pauses and resumes the loop through `LoopControl` and posts events to the inbox. The runtime thread is the GL thread of the surface: the loop, the scenes, the caches, the renderer and every GL call run there (ADR-0018). The renderer owns its GL objects; they die with the context, and the textures keep their pixel arrays. The platform owns its worker pool (closed at the destruction of the activity) and its surface.

## Units and Android/DEX compatibility

Logical-frame pixels for the commands, device pixels for the surface and the geometry, seconds for the filter time. `render-opengl` is shared code (Java 21): `java.nio` direct buffers with their `Buffer` methods called through a `Buffer` reference (ADR-0044), `ByteBuffer.order` and the typed views (API 1), no new JDK API; it is dexed and checked by lint like every shared module. `platform-android` uses `GLSurfaceView` and `GLES20` (API 8), `Display.getRealSize` (API 17), `ActivityLifecycleCallbacks` (API 14), `WindowInsetsController` (API 30) and `OnBackInvokedDispatcher` (API 33) behind version checks, and the immersive flags below API 30; lint `NewApi` passes as an error.

## Dependencies

`render-opengl` on `render-api`, `platform-api`, `resources`; `platform-android` on `platform-api` and `render-opengl` (the capability type, ADR-0114); `resources-android` on `resources`, `graphics-android` on `graphics` (ADR-0116); `android/examples` on the Android modules and the shared modules of its examples. Forbidden: Android types in `render-opengl` or any shared module; GL library types in `render-opengl`.

## Tests

- Unit and contract tests (JVM): the vertices of the entries (`GlQuadsTest`), the textures and their uploads (`GlTexturesTest`), the passes, filters, context loss, failures and allocation of the backend (`GlRenderBackendTest`) over `FakeGl`; the `RenderBackendContract` suite bound as a GPU backend.
- Device tests (API 21 emulator, CI): `AndroidPlatformTest`; `AssetProviderTest` and `BitmapFactoryDecoderTest` (batch 2), replicating the cases of `ResourceProviderContract` and `ImageDecoderContract` in JUnit 4, with the provider rules, the pixels of each format, the limits from the header and the image cache; their files are assets of the test application.
- Checked once by batch 1 and recorded in its pull request: the renderer on a real OpenGL ES driver (Mesa, Xvfb, a temporary LWJGL binding), pixel for pixel against `render-awt`.

## State (2026-12-01)

Batches 1 ([ADR-0114](../decisions/0114-android-platform-opengl-es-renderer-and-examples.md)) and 2 ([ADR-0116](../decisions/0116-android-asset-provider-and-bitmapfactory-decoder.md)) are done; batches 3 to 6 remain.

Batch 2: `AssetProvider` (`com.b3dgs.lionengine.resources.android`) and `BitmapFactoryDecoder` (`com.b3dgs.lionengine.graphics.android`), as described above; the device tests `AssetProviderTest` and `BitmapFactoryDecoderTest`, their files written by `android/verification/src/androidTest/generate-test-assets.py`; the example `DesertRunAndroid` with the task `sharedAssets` of `android/examples`, its desktop twin `DesertRunDesktop` (files packaged with the classes, the package-private `DesertFiles`) and the shared scene `DesertRun`, whose images are written by `lionengine-examples/src/assets/generate-desert-assets.py`. Gaps found, both resolved the same day: the platform decoder of API 21 and 22 ignores the transparency of GIF images (`OQ-188`; the built-in `GifDecoder` of ADR-0120 decodes GIF by default); a scene that acquires cache content in `enter()` on the runtime thread could not release it in `SceneManager.clear()` once the loop had stopped (`OQ-187`; ADR-0119 hands a confined cache to the next thread once its owner thread has ended, and the Android platform ends its GL thread when the activity is destroyed, so `DesertRun` acquires its images in `enter()` and releases them in `exit()`). The device tests run in the android CI job only (no KVM in the cloud container): their data were checked on the JVM once, with temporary tests over `FileProvider` and `ImageIoDecoder`.

Batch 1, names and details chosen within ADR-0114:

- `render-opengl` (`com.b3dgs.lionengine.render.opengl`): `Gl` (48 functions), `GlContext`, `GlRenderBackend`; package-private passes `GlSprites` (logical frame), `GlChain` (presentation and filters), `GlPresenter`, `GlTarget` (framebuffer and texture), `GlTextures`, `GlQuads` (vertex math, the transform of `render-awt`), `GlFilters`, `GlFilterProgram`, `GlPrograms`, `GlShaders`, `GlValues`. Test JAR: `FakeGl` (records draws, textures, uniforms; can refuse a compilation, a link or a framebuffer, cap the texture size, lose every object) and `FakeGlContext`.
- `platform-android`: `AndroidPlatform`, `AndroidLogSink` (public), `AndroidGl`, `AndroidRenderer` (the `GLSurfaceView.Renderer` and `GlContext`), `AndroidView`, `AndroidLifecycle`, `AndroidBack`, `AndroidDisplay`, `AndroidEvent`, `AndroidWorkerPool`. The window keeps the screen on.
- Checked against `render-awt` on Mesa llvmpipe (OpenGL ES 3.2 context, `#version 100` shaders): every pixel within 2 units per channel, for positions, scale, mirror, 90 and 45 degree rotations, tint, alpha, viewports, sources outside their texture, a context loss, a custom filter, bilinear filtering, and an `INTEGER` presentation at a scale of 2 with black bars.
- Gaps found: no window title or icon (Android takes them from the manifest); a texture larger than the maximum texture size draws nothing instead of being split or reported; the device tests are not run in the cloud container (no KVM), only by the android CI job.

## Acceptance criteria

- [x] Batch 1: requirements covered, complete Javadoc, example `MovingRectangleAndroid`, API-index entries, contract suite bound, device test.
- [x] Batch 2: requirements covered, complete Javadoc, example `DesertRunAndroid` (scene shared with `DesertRunDesktop`), API-index entries, contract cases replicated in the device tests.
- [ ] Batches 3 to 6.
- [x] No forbidden coupling: no Android type in a shared module, no GL library in `render-opengl`.
- [x] Android/DEX compatibility verified for batches 1 and 2 (lint `NewApi`, D8, R8, the device tests on API 21 in CI).
