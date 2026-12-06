# ADR-0199 — Frame capture on the render backend and a PNG encoder in `graphics`

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answers of 2026-12-06 to `OQ-212`: `1ok 2ok 3ok 4ok 5ok 6ok 7ok`, option A of each of the seven points); proposal written by the agent at the owner's request, rank 20 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-FE-004` (VALIDATED on 2026-12-06); keeps `REQ-FE-003`, `REQ-DISPLAY-006`, `REQ-DISPLAY-010`, `REQ-FILTER-001`, `REQ-SAVE-002` and `REQ-PERF-001`
- Open questions resolved: `OQ-212` (points 1 to 7)
- Supersedes / superseded by: none; completes [ADR-0047](0047-render-api-texture-pixel-data-and-shader-resource-keys.md) (the same pixel layout for captures) and [ADR-0026](0026-graphics-pixels-cache-transforms-animation-and-commands.md) (an encoder beside the PNG decoder), both unchanged

## Context

A game cannot read the frame it draws, so it cannot offer screenshots. The tests of the renderers read frames five different ways: the hook `readFrame` of `RenderBackendContract` with the package-private `AwtRenderBackend.getLogicalFrame()`, two copies of a `FrameRecorder` buffer strategy (`render-awt` tests and `DesktopRendererParityTest`), `GL11C.glReadPixels` with its own row flip in the parity test and in `LwjglRenderWindowTest`, and `GLES20.glReadPixels` in three Android verification tests. The proposal is [`../features/frame-capture.md`](../features/frame-capture.md), which holds every rule and value; the options are those of `OQ-212`.

## Decision

1. **Sources.** A capture reads one of two sources, chosen per call through an enum of `render-api` (`FrameSource`): `LOGICAL`, the logical frame at the logical size as the render commands drew it, before scaling, bars and filters; `SURFACE`, the output surface at its size in device pixels, as presented, with the bars of the presentation geometry and the effective scaling and post filters.
2. **Timing and target.** A synchronous read on the runtime thread of the frame presented last, after `present` and before the next one, in the same render callback (an OpenGL back buffer is undefined once swapped). The caller gives an `int[]` of at least width × height of the source (the platform's logical size, or its surface size at the last `present`); `null` arguments or a short array throw `IllegalArgumentException` and nothing is written; before the first `present`, or when the last `present` drew nothing because a GPU context was lost and not yet recovered, the capture throws `IllegalStateException`. A capture changes nothing of the frame, the filters, their parameters or the next `present`. After the first capture of a source at a size, a capture allocates nothing. `render-awt` draws the last logical frame again with the same presenter and CPU filters into an image of the window's graphics configuration (a plain image in memory when the canvas has none) for `SURFACE`; `render-opengl` reads with `glReadPixels` in `RGBA` and `UNSIGNED_BYTE` from the logical frame's framebuffer or from the back buffer, through a new `glReadPixels` of its binding `Gl`.
3. **Layout.** `0xAARRGGBB`, the alpha always `0xFF`, row-major from the top-left corner, stride equal to the width: the layout of textures (ADR-0047) and of `PixelBuffer`. The GPU backend flips the rows and drops the alpha it reads.
4. **Backends without pixels.** The capture is a default method of `RenderBackend` that throws `UnsupportedOperationException`; `render-awt` and `render-opengl` implement both sources; the recording backend of `test-support` and the test fakes keep the default. There is no capability query.
5. **Saving.** `PngEncoder` in `graphics`, the counterpart of `PngDecoder`: a `PixelBuffer` written to an `OutputStream` it does not close; truecolor, 8 bits per channel, no interlace, RGB (color type 2) when every pixel is opaque and RGBA (color type 6) with straight alpha otherwise; the chunks `IHDR`, `IDAT` and `IEND`, the zlib stream of `java.util.zip.Deflater` at its default level, the CRC of `java.util.zip.CRC32`, every row with the filter `None`; an image above the limits of [ADR-0054](0054-decoded-image-size-limits.md) is refused with `IllegalArgumentException`, so the engine reads back every file it writes. The game writes the bytes to a key of its writable storage ([ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md)); the engine chooses no file name, folder or key.
6. **Tests.** `RenderBackendContract` checks its pixels through the capture (its hook `readFrame` and `getLogicalFrame()` removed); the parity test, the window tests and the Android verification tests read through the capture where they read what the backend drew, and their private frame readers are removed; `AwtRenderBackendWindowTest` keeps its check of what reaches the screen.
7. **Requirement.** One new requirement, `REQ-FE-004` (Should), for the capture and its PNG file.

## Options considered

- **A (taken) for each point**, see `OQ-212`.
- Point 1, B: the logical frame only. The tests of the filters and of the presentation would keep their own readers, and a player could not save the look of a CRT filter. C: the surface only. A pixel-art game's screenshot at the logical size, and the contract's checks of the drawn entries, would need the scaling undone.
- Point 2, B: a request answered at the next `present` into a buffer the game polls. One frame of latency, a state to keep and poll, and no gain: the synchronous read is possible on every renderer.
- Point 3, B: RGBA bytes as OpenGL reads them. A second pixel layout in the engine, converted by every caller before a texture, a `PixelBuffer` or the encoder.
- Point 4, B: a capability query `isCaptureSupported()`. One more method for the recording backend only. C: a black frame from the recording backend. A headless test would check pixels that were never drawn.
- Point 5, B: pixels only, each game encoding with ImageIO on the desktop and `Bitmap.compress` on Android. Two code paths per game, and no PNG writer on the shared path. C: an engine screenshot key (`F12`) and folder. A policy that belongs to the game (keys are rebindable, folders and names are the game's, ADR-0189).
- Point 6, B: the tests keep their helpers. The capture would be untested by the renderers' own suites, and five readers stay to maintain.
- Point 7, B: two requirements, the encoder with the image requirements. One capability for the game; the encoder exists for the capture.

## Consequences

- Positive consequences: a game saves screenshots on the desktop and on Android with the same code; the tests of every renderer read frames one way, through a contract the renderers' suites check.
- Costs / constraints: a GPU capture waits for the GPU to finish the frame (measured by batch 1), so it is taken on a request, not every frame; an AWT `SURFACE` capture draws the frame a second time; the first encoder writes unfiltered rows, so its files are larger than a tuned encoder's.
- Impact on modules and APIs: `render-api` gains `FrameSource` and a default method of `RenderBackend`; `render-awt` and `render-opengl` implement it and lose their test accessors; the binding `Gl` gains `glReadPixels` (`LwjglGl`, `AndroidGl`, the fake binding); `graphics` gains `PngEncoder`. No new dependency between modules, no third-party library.
- Impact on tests and documentation (including Android/DEX compatibility): the tests of each batch of the page; `requirements.md`, `traceability.md`, `api-index.md`, `engine-features.md`, `testing.md` (the rule on frames read where they are drawn). `glReadPixels` with `RGBA` and `UNSIGNED_BYTE` is in OpenGL ES 2.0, and `Deflater` and `CRC32` are on every API level, so nothing beyond the usual check of `android-compatibility.md` is needed.

## Validation

Owner answers of 2026-12-06 to `OQ-212` (option A of each point). Checked by the tests of each batch of [`../features/frame-capture.md`](../features/frame-capture.md), the platform tests on desktop OpenGL and the device tests on the Android emulator.
