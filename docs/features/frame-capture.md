# Frame capture

One call that reads the frame just presented, for a screenshot of the player or for a test, and a PNG encoder to write it.

- State: Available
- Modules: `render-api`, `render-awt`, `render-opengl`, `graphics`
- Requirements: `REQ-FE-004`, `REQ-FE-003`, `REQ-DISPLAY-006`, `REQ-DISPLAY-010`, `REQ-SAVE-002`, `REQ-PERF-001`
- Decision records (the reasons, opened by number): ADR-0006, ADR-0026, ADR-0047, ADR-0054, ADR-0114, ADR-0189, ADR-0196, ADR-0199, ADR-0451

## What it does

- Reads the pixels of the logical frame, or of the output surface as the player sees it, into an array of the caller.
- Gives the same call to the tests of every renderer.
- Writes a `PixelBuffer` as a PNG file, which the game puts in its writable storage under the name it chooses.

## Rules

### Capture

- `RenderBackend.capture(source, target)`, with a `FrameSource`:
  - `LOGICAL`: the frame at the logical size, as the render commands drew it, before scaling, bars and filters;
  - `SURFACE`: the output surface in device pixels, as presented, with the bars, the scaling and the post filters.
- It is called on the runtime thread after `present` and before the next one, in the same render callback: the back buffer of a GPU is undefined once the platform swaps it.
- `target` holds at least width × height values of the source, the sizes being those of the last present; the values after the last pixel are left as they are. A change of the logical size counts from the next present.
- The layout is that of the textures: `0xAARRGGBB`, the alpha always `0xFF`, row-major from the top-left corner, the stride equal to the width. A capture is given as it is to `TextureStore.create` or to a `PixelBuffer`.
- A capture changes nothing: not the frame, the filters, their parameters nor the next present.
- A `null` source or target, or a target too short, is an `IllegalArgumentException`. Before the first present, and when the context of a GPU was lost since the last one or that present drew nothing, it is an `IllegalStateException`. Nothing is written then.
- A backend that draws no pixel keeps the default method, an `UnsupportedOperationException`: `RecordingBackend` of `test-support`, so a headless test of a game checks the commands, not pixels.
- `render-awt` copies its logical image for `LOGICAL`. For `SURFACE` it draws the last logical frame again, with the geometry, the bars and the filters of the last present, into an image like those of the window, or in memory without a window; the pixels are those shown, within 2 units per channel.
- `render-opengl` reads with `glReadPixels` from the framebuffer of the logical frame or from the back buffer, turns the rows and makes the alpha opaque.
- The engine captures nothing by itself. A capture of a GPU waits for the end of the frame: a game captures on a request, not at every frame. The time measured is in [`testing.md`](../testing.md).

### PNG encoder

- `PngEncoder.encode(pixels, output)` of `graphics`, the counterpart of `PngDecoder`: 8 bits per channel, no interlace, RGB when every pixel is opaque, else RGBA with straight alpha; every row with the filter `None`, at the default level of `Deflater`. `PngDecoder` reads the same pixels back.
- The output is neither flushed nor closed: the caller opened it and closes it.
- An image with a side above `PngDecoder.MAX_DIMENSION` or above the pixel limit is an `IllegalArgumentException` before anything is written. The limit is `PngDecoder.DEFAULT_MAX_PIXELS`, or that of `new PngEncoder(maxPixels)`.
- The game writes to `Resources.openWrite` ([`save-data.md`](save-data.md)); the engine chooses no name, folder nor key.

## API

Signatures: [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt), [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt).

| Type | Module | Example |
|---|---|---|
| `RenderBackend.capture`, `FrameSource` | `render-api` | `ScreenshotExample`, `ScreenshotDesktop` (the key `F12`) |
| `PngEncoder` | `graphics` | `ScreenshotExample` |

A game captures in `afterRender` of its `LoopHook`, as `ScreenshotDesktop` does.

## Lifecycle and threads

- The backend owns its read buffer or its surface image, kept while it lives; the caller owns the array. After the first capture of a source at a size, a capture allocates nothing.
- `PngEncoder` keeps no state between calls: several threads may share one.

## Platforms

`glReadPixels` in `RGBA` and `UNSIGNED_BYTE` is part of OpenGL ES 2.0, and the encoder uses `java.util.zip` only: the same on the desktop and on Android. `render-api` names no AWT, OpenGL or Android type.

## Editor impact

No schema and no view of its own. The editor uses it: the pictures of `render`, of the playtests and of its views are captures written by `PngEncoder` ([`editor-agents.md`](editor-agents.md)).

## Tests

- `RenderBackendContract`, bound by `render-awt` and `render-opengl`: the refusals, the layout, nothing changed by a capture, and the pixels of the drawing checks read through it.
- `AwtCaptureTest`; `GlCaptureTest`, over a fake binding: the rows turned, the opaque alpha, the lost context, no allocation.
- `PngEncoderTest`; `ImageIoDecoderTest` and, on a device, `BitmapFactoryDecoderTest`: a written file read by the decoders of the platforms.
- `ScreenshotExampleTest`: captured, encoded, written and read back, headless.
- Tagged `platform`: `LwjglRenderBackendContractTest`, `LwjglRenderWindowTest`, `AwtRenderBackendWindowTest`, `DesktopRendererParityTest`. On a device or an emulator: `AndroidPlatformTest`, `AndroidFilterTest`.

## Not done

- A region of the frame, a video, a capture from another thread, and another format than PNG.
- No showcase game has a screenshot key.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 310
-->
