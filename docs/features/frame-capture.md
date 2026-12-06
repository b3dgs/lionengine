# Feature: frame capture (screenshots for the game and for tests)

**Status: VALIDATED** (written on 2026-12-06 from rank 20 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; decided the same day by the owner's answers to `OQ-212`, `1ok 2ok 3ok 4ok 5ok 6ok 7ok`, option A of each point, recorded in [ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md) with `REQ-FE-004`). The point numbers below are those of `OQ-212` and of the ADR's decisions.

- Owner: project owner
- Roadmap phase: before Phase 6 (a released game offers screenshots; the tests of every renderer read frames today with their own code; [`../roadmap.md`](../roadmap.md))
- Affected modules: `render-api`, `render-awt`, `render-opengl` (desktop and Android), `platform-lwjgl` and `platform-android` (their OpenGL binding), `test-support`, `graphics` (the PNG encoder), `examples`; the tests of `render-awt`, `platform-lwjgl`, `examples` and `android/verification`
- Requirements: `REQ-FE-004`, `REQ-FE-003`, `REQ-DISPLAY-006`, `REQ-DISPLAY-010`, `REQ-FILTER-001`, `REQ-SAVE-002`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0006`](../decisions/0006-display-scaling-effective-result-and-fallback-orders.md) (presentation geometry), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md) (runtime thread), [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md) (pixels and the PNG decoder of `graphics`), [`ADR-0047`](../decisions/0047-render-api-texture-pixel-data-and-shader-resource-keys.md) (the pixel layout of textures), [`ADR-0054`](../decisions/0054-decoded-image-size-limits.md) (image size limits), [`ADR-0114`](../decisions/0114-android-platform-opengl-es-renderer-and-examples.md) and [`ADR-0124`](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md) (the OpenGL renderer and its bindings), [`ADR-0189`](../decisions/0189-save-data-writable-storage-json-writer-and-save-store.md) (writable storage), [`ADR-0196`](../decisions/0196-blend-modes-of-render-command-entries.md) (the pixel checks of the renderer contract); [`ADR-0199`](../decisions/0199-frame-capture-and-png-encoder.md) (this feature)
- Open questions involved: `OQ-212` (resolved by ADR-0199)

## Objective

Give a game one call that reads the frame it has just presented, to save a screenshot of what the player sees, and give the tests of every renderer the same call instead of their private helpers. Today a game cannot read a frame at all, and the tests read frames five different ways:

- `RenderBackendContract.readFrame`, a hook overridden by `AwtRenderBackendContractTest` through the package-private `AwtRenderBackend.getLogicalFrame()`; the OpenGL suite, over a fake binding, cannot read;
- two copies of `FrameRecorder`, a buffer strategy that records the frames of `render-awt`: one in the tests of `render-awt` (`AwtRenderBackendWindowTest`), one in `DesktopRendererParityTest` of `examples`;
- `GL11C.glReadPixels` with its own row flip, in `DesktopRendererParityTest` and five times in `LwjglRenderWindowTest`;
- `GLES20.glReadPixels` in the Android verification tests `SurfaceGame`, `AndroidPlatformTest` and `AndroidFilterTest`.

## Out of scope

Video or animated captures (one frame per call); a capture every frame or from another thread; a region of the frame (the whole source only); the window decorations, the desktop or other applications; image formats other than PNG (no JPEG, no lossy compression); an engine key, folder or file name for screenshots (the game chooses them, point 5); copying to the clipboard or sharing on Android; a capture by the recording backend of `test-support`, which draws no pixels (point 4).

## Expected behavior

- **Sources** (point 1). A capture reads one of two sources, named by an enum of `render-api` (`FrameSource`, its name reviewed in the pull request of batch 1):
  - `LOGICAL`: the logical frame, at the logical size, as the render commands drew it, before scaling, bars and filters;
  - `SURFACE`: the output surface, at its size in device pixels (`REQ-DISPLAY-010`), as presented: the scaled frame, the black bars of the presentation geometry (ADR-0006) and the effective scaling and post filters.
- **When** (point 2). On the runtime thread, after `present` and before the next `present`, in the same render callback: a capture reads the frame presented last. The OpenGL back buffer is undefined once the platform swaps it, so the read cannot wait for a later frame. Before the first `present`, and on a GPU backend whose last `present` drew nothing because its context was lost and not yet recovered (ADR-0114), the capture throws `IllegalStateException`. A capture changes nothing of the frame, of the filters, of their parameters or of what the next `present` shows.
- **Target** (point 2). The caller gives an `int[]` of at least width × height values of the source: the logical size of the platform for `LOGICAL`, the surface size of the platform at the last `present` for `SURFACE`. A `null` source or array, or an array too short, throws `IllegalArgumentException` and writes nothing. After the first capture of a source at a size, a capture allocates nothing (`REQ-PERF-001`): the GPU backend keeps one direct buffer grown to the largest size read, the AWT backend keeps the image it draws the surface into.
- **Layout** (point 3). `0xAARRGGBB`, the alpha always `0xFF` (the frame is opaque, ADR-0196), row-major, origin at the top-left corner, stride equal to the width: the layout of textures (ADR-0047) and of `PixelBuffer`, so a capture is given as it is to `TextureStore.create` or to a `PixelBuffer`. The GPU backend flips the rows (row `0` of OpenGL is the bottom) and drops the alpha it reads.
- **`render-awt`.** `LOGICAL` copies its logical image. `SURFACE` draws the last logical frame again, with the same presenter, the same geometry and the same CPU filters, into an image of the graphics configuration of the window (the kind of image its buffers are, as `FrameRecorder` does today), or into a plain image in memory when the canvas has no configuration (headless): the frame shown was handed to the buffer strategy and cannot be read back. The frame count does not reach a CPU filter (ADR-0131), so the second drawing is expected to give the pixels of the first; batch 1 checks it for each standard filter.
- **`render-opengl`.** `glReadPixels` in `RGBA` and `UNSIGNED_BYTE`, the pair every OpenGL ES 2.0 implementation supports: `LOGICAL` from the framebuffer of the logical frame, `SURFACE` from the default framebuffer, the back buffer the platform has not swapped yet. The binding `Gl` gains `glReadPixels`, implemented by `LwjglGl`, `AndroidGl` and the fake binding of the tests.
- **Backends without pixels** (point 4). The capture is a default method of `RenderBackend` that throws `UnsupportedOperationException`; `render-awt` and `render-opengl` implement both sources. The recording backend of `test-support` and the fakes of the tests keep the default: a headless game test checks the recorded commands, not pixels (unchanged).
- **Cost.** The engine never captures by itself, and `present` gains nothing: a game that does not capture pays nothing. A GPU capture waits for the GPU to finish the frame (measured by batch 1 at 1920 × 1080 on desktop OpenGL, and on the reference device of ADR-0145 by the owner), so a game captures on a key press, not every frame.
- **Saving** (point 5). A PNG encoder in `graphics` (`PngEncoder`), the counterpart of `PngDecoder`: it writes a `PixelBuffer` to an `OutputStream` it does not close (the caller opened it and closes it, as for the decoders, ADR-0026):
  - truecolor, 8 bits per channel, no interlace; RGB (color type 2) when every pixel is opaque, which a capture always is, RGBA (color type 6) otherwise, straight alpha;
  - the chunks `IHDR`, `IDAT` and `IEND`; the zlib stream of `java.util.zip.Deflater` at its default level and the CRC of `java.util.zip.CRC32`; every row with the filter `None` in the first version (a later change may choose a filter per row);
  - an image above the limits of ADR-0054 is refused with `IllegalArgumentException`, so the engine can read back every file it writes; `PngDecoder` reads a written file back to equal pixels.
  The game writes the bytes to a key of its writable storage (`Resources.openWrite`, the per-user folder on the desktop and the files folder on Android, ADR-0189); the engine chooses no name, no folder and no key.
- **Tests** (point 6). The renderer contract checks its pixels through the capture (the hook `readFrame` and `getLogicalFrame()` removed), and the parity, window and device tests read through it where they read what the backend drew. `AwtRenderBackendWindowTest` keeps its check of what reaches the screen.

## Envisaged APIs / contracts

An enum of the two sources and one method of `RenderBackend` in `render-api` (`FrameSource` and, as a starting point, `void capture(FrameSource source, int[] target)`, a default method refusing with `UnsupportedOperationException`); `glReadPixels` on the package-private binding `Gl` of `render-opengl`; `PngEncoder` in `graphics`. No AWT, OpenGL or Android type in `render-api` (`REQ-DISPLAY-006`). Signatures are proposed by the batches under [`../conventions.md`](../conventions.md) and reviewed in their pull requests.

## Batches (order)

1. **The capture and both renderers** (`REQ-FE-004`). The source enum and the capture of `RenderBackend`; `render-awt` (both sources, `getLogicalFrame()` removed); `render-opengl` (both sources, rows flipped) with `glReadPixels` on `Gl`, `LwjglGl`, `AndroidGl` and `FakeGl`; `RenderBackendContract` checks the blend pixels through the capture (hook `readFrame` removed) and adds the capture rules (refusals, before the first present, layout, nothing changed by a capture); `LwjglRenderWindowTest` reads through the capture. Depends on: nothing (ADR-0199 is accepted). Read: this page; ADR-0199; [`output-filtering.md`](output-filtering.md) "Expected behavior"; `RenderBackend`, `RenderBackendContract`, `AwtRenderBackend`, `AwtPresenter`, `AwtFilters`, `AwtRenderBackendContractTest`, `GlRenderBackend`, `GlTarget`, `GlChain`, `Gl`, `FakeGl`, `LwjglGl`, `AndroidGl`, `LwjglRenderWindowTest`. Acceptance: the contract passes on `render-awt` and checks the pixels on desktop OpenGL (platform test); over `FakeGl`, a known pattern read back flipped with an opaque alpha; on `render-awt`, a `SURFACE` capture of each scaling filter and of the CRT equal to what `AwtPresenterTest` and `AwtCrtTest` expect; an allocation test of the second capture with `AllocationMeasure.steadyState`; the time of a `SURFACE` capture at 1920 × 1080 on desktop OpenGL recorded in [`../testing.md`](../testing.md). Model Opus, effort `high` (three backends, two bindings, the AWT pipeline).
2. **The tests on the capture**. `DesktopRendererParityTest` (its `FrameRecorder`, `RecordingCanvas`, platform proxy and read loop removed), `AwtRenderBackendWindowTest` (the `FrameRecorder` of `render-awt` removed where it reads what the renderer drew), and the Android verification tests `SurfaceGame`, `AndroidPlatformTest` and `AndroidFilterTest` where they read what the backend drew. Depends on: batch 1. Read: this page; [`../testing.md`](../testing.md) (the rule on frames read where they are drawn, rewritten by this batch); the tests named. Acceptance: the parity test passes with its tolerance of 2 units unchanged under `xvfb-run`; the Android tests pass on the emulator of the Android verification job; no test of the repository calls `glReadPixels` or records the AWT buffer strategy outside `render-awt` and `render-opengl`. Model Sonnet, effort `medium`.
3. **The PNG encoder** (`REQ-FE-004`). `PngEncoder` in `graphics`. Depends on: nothing. Read: this page; ADR-0026, ADR-0054; `PngDecoder`, `PngChunks`, `PngHeader`, `PixelBuffer` and their tests. Acceptance: round trips through `PngDecoder` of opaque, translucent, one-pixel and odd-sized images to equal pixels; the color type of an opaque and of a translucent image; an image above the limits refused; a file read by `ImageIoDecoder` (tests of `graphics-imageio`) and by `BitmapFactoryDecoder` on the emulator to the same pixels. Model Sonnet, effort `medium`.
4. **The screenshot example, and the showcase** (optional for the showcase). A desktop example that writes a `SURFACE` capture as `screenshot-N.png` into its per-user folder on a key, with a headless test of the capture written and read back over the AWT renderer drawing off screen; optional: the showcase games write a screenshot on `F12` on the desktop into the `screenshots` folder of their per-user folder (none on Android: no key). Depends on: batches 1 and 3. Read: this page; [`save-data.md`](save-data.md) "Expected behavior"; `SaveStoreExample`, `MovingRectangleDesktop`. Acceptance: the example test; `api-index.md`, [`../engine-features.md`](../engine-features.md) and this page's state updated. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

The capture runs on the runtime thread, which is the render thread of the platform (`ThreadConfinement`, ADR-0018), between a `present` and the next one. The backend owns its read buffer and its surface image, kept while it lives and released with it; the caller owns the array. The encoder keeps no state: one instance may encode on several threads at once, as `PngDecoder` decodes; writing the file follows the threading of the writable storage (runtime thread, at the game's request, ADR-0189).

## Units and Android/DEX compatibility

Pixels: logical pixels for `LOGICAL`, device pixels for `SURFACE` (`REQ-DISPLAY-010`). `glReadPixels` with `GL_RGBA` and `GL_UNSIGNED_BYTE` is in OpenGL ES 2.0 on every API level; `java.util.zip.Deflater` and `CRC32` are on every API level (the decoder already uses `Inflater`). Nothing new to verify beyond the check of [`../android-compatibility.md`](../android-compatibility.md) in each batch.

## Dependencies

No new dependency between modules: `graphics` already depends on `render-api` and `resources`; `render-opengl` keeps its bindings in the platforms. No third-party library: the encoder uses `java.util.zip` only.

## Tests

- Unit tests: the encoder's round trips and refusals; the row flip and the alpha over the fake binding; the AWT surface capture of each filter.
- Contract tests: the capture rules in `RenderBackendContract`, bound by `render-awt` and `render-opengl`.
- Integration tests: the example test of batch 4 (capture, encode, write, read back).
- Platform/performance tests: the contract and the window tests on desktop OpenGL; the parity test of both desktop renderers through the capture; the Android verification tests; an allocation test of a repeated capture; the time of a GPU capture.

## State

Proposal written on 2026-12-06 and decided the same day (`OQ-212`, [ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md)).

- Batch 1 (2026-12-06, ADR-0199): `FrameSource` (`LOGICAL`, `SURFACE`) and the default method `RenderBackend.capture(FrameSource, int[])`, which throws `UnsupportedOperationException` (kept by `RecordingBackend`). `render-awt`: `AwtCapture` copies the logical image for `LOGICAL` and draws the last logical frame again with the bars, geometry, chain and surface size of the last present for `SURFACE`, into an image of the graphics configuration of the canvas or a `TYPE_INT_RGB` image when it has none, kept while its size and configuration stay; `getLogicalFrame()` removed. `render-opengl`: `GlCapture` reads with `Gl.glReadPixels` (`GL_RGBA`, `GL_UNSIGNED_BYTE`) from the framebuffer of the logical frame or the default framebuffer into one direct buffer grown to the largest size read, flips the rows and forces the alpha; refused with `IllegalStateException` when the last present drew nothing or the context was lost since; `glReadPixels` on `Gl`, `LwjglGl`, `AndroidGl` and `FakeGl` (which reads an image the test sets and records each read). `RenderBackendContract`: the hook `readFrame` removed, the blend checks read through the capture, three capture tests (refusals, layout, nothing changed), two hooks `isCaptured()` and `isDrawn()` (`false` for the recording backend and for the fake binding); bound on desktop OpenGL by the new platform test `LwjglRenderBackendContractTest`, where the pixels of the blend modes and of the drawn primitives of `Shapes` are now checked too, the platform opened again until the X server accepts it after the previous one closed. `LwjglRenderWindowTest` reads through the capture. An AWT `SURFACE` capture in a real window equals the frame the renderer drew into its buffer for `NONE`, bilinear, `HQ2X`, `HQ3X` and the CRT, within 2 units per channel (`AwtRenderBackendWindowTest.testCaptureIsShown`, the recorder's canvas giving the window's graphics configuration). The time of a GPU capture is in [`../testing.md`](../testing.md).
- Next: batch 2 (the tests on the capture) and batch 3 (the PNG encoder), independent of each other; batch 4 after both.

## Acceptance criteria

- [ ] Requirements covered.
- [ ] API reviewed in the pull request.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc.
- [ ] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified.
