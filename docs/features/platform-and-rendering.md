# Platform, render commands, AWT and headless front-ends

The platform object that owns the window or surface, runs the loop on the right thread and reports what happens to it; the render commands a scene writes and a renderer presents; the desktop reference front-end (AWT) and the headless one of the tests.

- State: Available
- Modules: `platform-api`, `render-api`, `platform-awt`, `render-awt`, `test-support`, with `render-opengl`, `platform-lwjgl` and `platform-android` that implement the same contracts
- Requirements: `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-001` to `REQ-PLATFORM-005`, `REQ-PLATFORM-007`, `REQ-RT-001`, `REQ-RT-008`, `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-SPRITE-015`, `REQ-SPRITE-018`, `REQ-SPRITE-019`, `REQ-SPRITE-025`, `REQ-TEST-001`, `REQ-CORE-006`
- Decision records (the reasons, opened by number): ADR-0008, ADR-0018, ADR-0022, ADR-0026, ADR-0031, ADR-0033, ADR-0040, ADR-0043, ADR-0046, ADR-0047, ADR-0052, ADR-0139, ADR-0154, ADR-0156, ADR-0165, ADR-0187, ADR-0196, ADR-0197, ADR-0253, ADR-0277, ADR-0291, ADR-0293, ADR-0300, ADR-0302, ADR-0351, ADR-0396, ADR-0452, ADR-0459, ADR-0460, ADR-0479, ADR-0483, ADR-0485, ADR-0487, ADR-0538, ADR-0557

## What it does

- A game runs on several front-ends with the same code: it sees a `Platform`, never a window of AWT, GLFW or Android.
- A scene writes `CommandBuffer` entries (images, blend modes, layers, viewports with a zoom and a rotation) and `Shapes`; a `RenderBackend` draws them on a logical frame and scales it to the surface.
- Optional capabilities: the title and the icon of the window, the system cursor, whether a hardware keyboard is attached, the borders the system gestures take.
- `HeadlessGame` runs a game in a test, step by step, and records what it draws.

Screen modes and scaling: [`display-modes.md`](display-modes.md); filters: [`output-filtering.md`](output-filtering.md); devices: [`input.md`](input.md); OpenGL on the desktop: [`platform-lwjgl.md`](platform-lwjgl.md); Android: [`android-frontend.md`](android-frontend.md); launchers: [`composition.md`](composition.md).

## Rules

### Platform

- A platform is created with the size of the logical frame in pixels, an initial `DisplayRequest` and a log sink, by a launcher or by the application. The render backend is attached with `attach` before the start; the devices and the sound are wired explicitly, never discovered.
- `start(driver, inbox)` runs a `LoopDriver` on the thread the platform needs. A second start, or an attachment after it, is an `IllegalStateException`. Before the start every method is called on the thread that creates the platform, then on the runtime thread.
- `getCapability(type)` gives an optional capability, or `null`; `hasCapability(type)` tells whether there is one.
- The threads of the platform only post `PlatformEvent`s to the `Inbox` of the loop: surface resized, focus gained or lost, background, foreground, close requested, context lost or restored. The render backend recovers from a lost context by itself.
- Background pauses the loop and foreground resumes it, at the frame boundary after the delivery: one more step may run after a background event, and the time spent in the background is discarded.
- A close request stops the loop unless a `CloseListener` vetoes it; they are asked in the order they were added, and the first veto ends the request. `FocusListener`, `LifecycleListener` and `DisplayListener` are told on the runtime thread, in the order they were added. A listener added during a delivery takes effect after it.
- A resize never changes the logical frame. The newest resize, background or foreground refused by a full inbox is posted again at a later frame.
- `getPresentationGeometry()` gives the rectangle of the surface, in device pixels, where the logical frame is shown, and its scales. Render backends present with it, input adapters invert it.
- `getWorkerPool()` gives a pool of 2 workers on the desktop and 1 on Android, daemon threads named `lionengine-worker-<n>`.

### Presentation geometry

- `FIT` takes the smaller ratio of the two axes, the size rounded and never larger than the surface; `INTEGER` the largest whole factor, `FIT` when the surface is smaller than the logical frame on an axis; `STRETCH` the whole surface.
- The rectangle is centered, the extra pixel of an odd margin at the right or at the bottom. An empty surface gives an empty rectangle at `(0, 0)` with scales of `1`.

### Command buffer

- `add(texture, x, y, width, height)` starts an entry from a source rectangle; chained setters, in any order, complete this last entry. A setter without an entry is an `IllegalStateException`.

| Setter | Default | Meaning |
|---|---|---|
| `position(x, y)` | `(0, 0)` | where the pivot is drawn, in pixels relative to the viewport |
| `scale(x, y)` | `1` | factors |
| `rotation(degrees)` | `0` | counter-clockwise on the screen |
| `pivot(x, y)` | `(0, 0)` | from the top left of the source |
| `tint(argb)` | `NO_TINT` | multiplies the colors and the opacity |
| `alpha(value)` | `1` | `[0, 1]` |
| `layer(value)` | `0` | order of drawing |
| `blend(mode)` | `NORMAL` | blend mode |

- An entry is scaled, rotated, then moved, about its pivot. Entries are presented by ascending layer, then in the order of submission. Each pixel takes the nearest texel, unless the texture is smooth ("Sharp and smooth textures").
- Normal maps, lights and effect stages are in [`lights-and-layer-effects.md`](lights-and-layer-effects.md), rasters, line scrolls and the guard band (`setGuard`) in [`raster-effects.md`](raster-effects.md), line tables in [`perspective-floor.md`](perspective-floor.md), materials, meshes and textures drawn into in [`materials-and-meshes.md`](materials-and-meshes.md).
- `clear()` starts a frame. When it is full the buffer doubles its capacity at the next `add`, never while a backend reads it.
- A backend reads an entry whole with `read(rank, command)` in the order of drawing, a test or a tool with `readEntry(entry, command)` in the order of submission, into a `RenderCommand` it keeps. The left edge of the viewport it gives includes the guard band.

### Blend modes

With `d` a channel of the frame, `s` the texel times the tint and `a` the opacity (alpha of the texel, of the tint and of the entry multiplied):

- `NORMAL`: `d' = s * a + d * (1 - a)`; `ADDITIVE`: `d' = min(255, d + s * a)`; `MULTIPLY`: `d' = d * (1 - a + a * s / 255)`.
- The logical frame stays opaque. Every backend draws every mode, and the renderers agree within 2 units per channel (`DesktopRendererParityTest`, `AndroidRenderParityTest`).

### Viewport, zoom and rotation

- `Viewport(x, y, width, height, zoom)` clips, offsets and zooms the entries added after it, until the next one or `resetViewport()`, which gives the whole frame without zoom. A size that is not positive, a zoom that is not finite and positive, or an edge beyond the range of `int` is refused.
- Under a zoom `z`, an entry at `(px, py)` of scale `(sx, sy)` has its pivot at `(x + px * z, y + py * z)` and the scale `(sx * z, sy * z)`. The lights of a lighting stage are placed, sized and raised with it. An entry drawn through a line table, and the effect and line-scroll stages, are not zoomed.
- Two entries side by side on whole positions share their edge at any zoom. A zoom of `1` changes no pixel.
- `setViewport(viewport, rotation)` shows a view turned by an angle, in degrees counter-clockwise, finite: after the zoom, everything is turned about the center of the viewport by the opposite angle. An entry turns with its position, its rotation and its normal map; a light turns about the center and keeps its radius and its height. The clip stays the rectangle. An entry drawn through a line table and the effect and line-scroll stages are not turned.
- The getters of `CommandBuffer` give the values as set. A backend draws an entry at `RenderCommand.getPlacedX()`, `getPlacedY()` and `getPlacedRotation()`, and a light at `RenderStage.getPlacedLightX(index)` and `getPlacedLightY(index)`: in pixels of the logical frame, the viewport, the zoom and the rotation applied.
- Without rotation, or by whole turns, a frame is the same bit for bit. Turned by a quarter, a grid of tiles covers each pixel once; at another angle, the edges of two tiles side by side are the same line, so they leave no gap.
- A viewport shows `width / z` by `height / z` pixels of its plane from `(0, 0)`; a pointer at the frame pixel `(fx, fy)` shows the point `((fx - x) / z, (fy - y) / z)`. The use with a camera is in [`camera.md`](camera.md).

### Shapes

- `Shapes` draws lines, rectangles, circles and polygons, outlined or filled, as entries of one white pixel it owns. Its style applies to the shapes drawn after: `color` (white by default), `width` (`1`, finite and positive), `layer` (`0`), `blend` (`NORMAL`).
- A shape covers the pixels whose center is inside it, the left and top edges in, without anti-aliasing. Rectangles, circles, polygons and horizontal or vertical lines are whole pixels, the same on every renderer, each drawn once; a slanted line is one rotated entry.
- `fillPolygon(commands, x1, y1, x2, y2, ...)` and `polygon(...)` take the points in order, in either direction, convex or not, the last joined to the first; under three points, they draw nothing, and an odd number of coordinates is an `IllegalArgumentException`. The inside follows the even-odd rule: the heart of a five-pointed star drawn in one line is a hole. The outline is inside the polygon, of the `width`. Two polygons that share an edge neither overlap nor leave a gap. A polygon is one entry by run of pixels in a row.
- A shape that covers no pixel adds no entry. A coordinate that is not finite is an `IllegalArgumentException`, a drawing after `close()` an `IllegalStateException`.
- `fillRectangle` returns the buffer, to chain a field of its one entry: `shapes.fillRectangle(commands, x, y, width, height).alpha(0.5F)`. When it covers no pixel, the chained field changes the entry before it.

### Textures and presentation

- `TextureStore.create(width, height, argb)` gives a handle, an `int` never reused, from straight-alpha `0xAARRGGBB` pixels, row by row. The array is shared: the caller does not change it, and the backend keeps it to make the texture again after a loss of the context. `createFrom(width, height, source)` asks a `PixelSource` for them at each upload instead, and tells it when it no longer needs them; a backend that draws from the pixels keeps them (ADR-0641).
- A texture is uploaded at its first use, or by `prepare` during a loading. One larger than the context can hold draws nothing, and `prepare` refuses it with an `IllegalArgumentException`, the texture staying alive. `release` is idempotent. An entry whose texture is released draws nothing.
- `RenderBackend.present(commands)` clears the logical frame to opaque black, draws the entries, then scales the frame to the surface with the geometry and the filters in effect, black around it. It does not change the buffer.

### Sharp and smooth textures

- A texture is `TextureSampling.SHARP` unless its creation says `SMOOTH`: `create`, `createFrom` and `createTarget` take a sampling as last argument. It never changes. The images of files follow `ImageCache.setSmooth` ([`sprite-sheet.md`](sprite-sheet.md)).
- A pixel of a smooth texture is the mean of the four texels around its point, weighted by their distance. Drawn smaller than its picture, it is read in the two reduced copies (mipmaps) whose sizes surround the size drawn, each half the previous one: a fine line fades instead of flickering. The copies take a third more memory on the graphics card.
- At its own size, on whole positions, a smooth picture shows its texels as a sharp one. At a position with a fraction it is blurred: round the positions of a picture that must stay crisp.
- Colors are mixed in proportion to their opacity: the color of a transparent texel never shows, and no dark line surrounds a picture.
- Only the texels of the source rectangle are mixed, never the pictures beside it in a page. The reduced copies are those of the whole texture, so a picture of a page drawn smaller shows a trace of its neighbors: give it a texture of its own, or a wide border.
- An entry with a raster that applies, or with a line table, takes the nearest texel of any texture: a slot cannot be mixed, and a line table places its texels itself. A picture repeated by a mesh, and the second texture of a material, are mixed without reduced copies.
- A normal map has its own sampling, as every texture: create it `SMOOTH` beside a smooth picture, the normals then turn from a texel to the next.
- The reduced copies of a smooth texture drawn into are made again after each drawing.
- OpenGL 2.1 reduces a texture of any size. OpenGL ES 2.0 and WebGL 1 reduce those whose sides are powers of two only, and Android also any size on a device with OpenGL ES 3 or the extension `GL_OES_texture_npot`; elsewhere, the other smooth textures are mixed but not reduced, and may flicker under a zoom below 0.5.
- The renderers agree within 6 units per channel: a graphics card mixes with its own precision. `render-awt` mixes on the processor: a smooth entry costs many times a sharp one, too much for a whole frame of a large view, and its copies are made at the first frame that draws it.

### AWT

- `AwtPlatform` opens a resizable window centered on the default monitor, runs the loop on the thread `lionengine-runtime`, and returns from `start` when the loop stops, after it closed the window and its workers. A failure of the loop is thrown by `start`; an interrupted `start` asks the loop to stop, waits for the end of that thread, then returns or throws the failure of the loop, with the interrupt flag set (ADR-0533): a step that never ends keeps it waiting. A start on the AWT event thread is refused.
- Iconifying and restoring the window are background and foreground, closing it a close request. AWT has no context event.
- Sizes are in device pixels: the AWT size multiplied by the scale of the screen, rounded.
- The loop is paced at the refresh rate of the display mode, 60 Hz when it is unknown, or at the maximum frame rate of the loop when it is lower, and at 10 Hz at most while the window is iconified. A frame late by more than a period starts a new schedule.
- On Windows, Java2D presents without Direct3D, unless the application sets `sun.java2d.d3d` (ADR-0165).
- `AwtRenderBackend` is created for a platform that has the `AwtSurface` capability. It draws every entry of a finite scale and rotation by its own pixel loops, without Java2D. In a tinted or faded entry it lays a run of equal texels of a row at once, with the same pixels: a flat veil costs a fraction of a detailed picture of the same size. The other texels are gathered from the rows of the entry and laid together, up to 1,024 at a time, by loops that the Java machine turns into vector instructions: a tinted or faded sprite costs less than through Java2D. An entry of a few pixels gains nothing from it, and a tinted entry in another blend mode is laid pixel by pixel.

### Headless front-end

- `HeadlessPlatform` is driven by the test: `iterate()` applies a pending request then runs one iteration, `post(kind)` and `resize(width, height)` inject the events, its surface has the size of the logical frame until the request or the test gives another, `setCapability(type, capability)` sets or removes a capability. Every screen mode is accepted unless the test says otherwise. Its workers are the `FakeWorkerPool` of `core`.
- `HeadlessGame` wires the platform, a `RecordingBackend` and a loop on a controllable clock: `run(n)` runs exactly `n` updates and `n` renders.
- `RecordingBackend` keeps each frame as its commands in the order of drawing, its stages, and the textures with their pixels. It draws no pixel, so a capture is refused. `keepLastFrames(count)` bounds the frames kept; a frame keeps its index, and a dropped one is refused.

### Capabilities of the window

- `WindowAppearance` (AWT, LWJGL): the title, empty until set, and a `WindowIcon` of straight-alpha pixels, copied, the icon of the engine until set. A `null` is refused.
- `SystemCursor` (AWT, LWJGL): `setVisible(false)` hides the cursor of the system over the content of the window; it is visible until then, and the pointer is reported as before. `PointerCapture`, which holds the pointer, is in [`input.md`](input.md).
- Both are applied when the window opens or without blocking the loop, and kept when the screen mode changes.
- `HardwareKeyboard` (Android): `isAttached()` tells whether a typing keyboard is attached and not hidden, followed when it is plugged in or out; the keypad of a phone is not one. A game takes an absent capability as a keyboard being there.
- `TextEntry` (AWT, LWJGL, Android, iOS, web; ADR-0550): `start()` while the player types a text, `stop()` after. Meanwhile the on-screen keyboard shows, and the input method of the system composes; the texts reach the input state ([`input.md`](input.md), "Typed text"). A second `start()` shows again a keyboard the player closed.
  - `setCaret(x, y, height)`, in pixels of the logical frame, places the choices of the input method beside the caret of the game.
  - `getCoveredHeight()` is what the keyboard covers from the bottom of the surface, in device pixels, `0` without one. The surface keeps its size: the game moves its field above. The value follows the keyboard without an event, and is read at each step.
  - What is composed when the entry stops is dropped, but where the input method of a desktop system accepts it by itself.
- `Clipboard` (AWT, LWJGL, Android, iOS, web; ADR-0593): `setText(text)` copies, `getText()` returns the text held, `null` for none or where the platform cannot tell: a web page, and an Android application without the focus. A system that refuses changes nothing. Reading may wait for the program that owns the text: at the action of the player only. The paste keys need no call ([`input.md`](input.md), "Text edits").
- `SafeArea` (Android): `getLeft()`, `getTop()`, `getRight()` and `getBottom()` give how far the gestures of the system reach inside the surface from each side, in device pixels, never negative, `0` where none does. A slide that starts there may leave the game: a touch control stays clear of it. The insets are those of the system, its bars shown or hidden. They follow the window at a frame boundary without an event: a game reads them when it places its controls, at each step if it likes, on the runtime thread, and converts them with `PresentationGeometry.toLogicalX` and `toLogicalY`. They reserve nothing: the touches of these borders reach the game until the system recognizes its gesture. A game takes an absent capability as a surface free to its edges.

## API

Signatures: [`lionengine-platform-api.txt`](../agent-pack/api/lionengine-platform-api.txt), [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt), [`lionengine-test-support.txt`](../agent-pack/api/lionengine-test-support.txt).

| Type | Role | Example |
|---|---|---|
| `Platform`, `PlatformEvent`, the listeners | the platform of a game | `MovingRectangleDesktop` (a launcher), `DesertRunDesktop` (wired by hand) |
| `WindowAppearance`, `SystemCursor`, `HardwareKeyboard`, `TextEntry`, `Clipboard` | capabilities | `CursorExample`, `NameEntryExample`, `TextFieldExample` |
| `SafeArea` | capability | `SafeAreaExample` |
| `CommandBuffer`, `RenderCommand`, `BlendMode` | what a scene writes | `MovingRectangle`, `RenderCommandExample`, `GlowExample` |
| `Viewport` | clip, offset and zoom | `ZoomedViewExample` |
| `CommandBuffer.setViewport` with a rotation | a turned view | `TurnedViewExample` |
| `Shapes` | primitives | `DebugShapesExample` |
| `RenderBackend`, `TextureStore`, `PixelSource` | a renderer, its textures and the owner of their pixels | |
| `TextureSampling` | sharp or smooth, for each texture | `SmoothTextureExample` |
| `HeadlessGame`, `HeadlessPlatform`, `RecordingBackend` | a game in a test | `HeadlessGameTest` |
| `AbstractPlatform`, `PlatformListeners`, `PlatformEvents`, `PostedPlatformEvent`, `ThreadWorkerPool`, `FramePacer`, `DisplayState`; `LitEntries` | for the author of a platform or of a renderer | `PlatformSupportExample` |

## Lifecycle and threads

- Every engine call is on the runtime thread; the window is opened on the AWT event thread, which the platform waits for.
- The scene writes the buffer in the render phase, then the backend reads it in `present`. Neither allocates once the buffer fits the busiest frame.
- `render-api` names no type of `platform-api`: a backend reads the geometry from its platform. No AWT type leaves `platform-awt` and `render-awt` but through `AwtSurface`.

## Platforms

- `platform-awt` and `render-awt` are desktop only. The other modules of this page are shared code.
- GLFW has no icon per window on macOS and on Wayland: the icon is ignored there, which is not an error. No test checks it.

## Editor impact

None: no data file and no parameter. The views of the editor draw with `render-awt` on a platform of their own ([`desktop-editor.md`](desktop-editor.md)).

## Tests

- `PlatformContract`, bound by every platform; `AbstractPlatformTest`, `PlatformEventsTest`, `FramePacerTest`, and the geometry in `platform-api`.
- `RenderBackendContract`, bound by `render-awt`, `render-opengl` and the recording backend, `ZoomBackendContract`, `RotationBackendContract` and `SamplingBackendContract`, bound by the first two, on desktop OpenGL too; `CommandBufferTest`, `CommandBufferZoomTest`, `CommandBufferRotationTest`, `ViewportTest`, `ShapesTest`, `ShapesPolygonTest`.
- `WindowAppearanceContract`, `SystemCursorContract`, `HardwareKeyboardContract`, `TextEntryContract`, `ClipboardContract`, `SafeAreaContract`, with a fake of each in the test JAR of `platform-api`.
- `AwtScaledTest`, `AwtUnscaledTest`, `AwtRotatedTest`, `AwtRunsTest` (the pixels of Java2D), `AwtTintsTest` (the texels laid together), `AwtFrameAllocationTest` (no allocation, run without escape analysis); the benchmarks of [`../testing.md`](../testing.md). `AwtSmoothTest` (the texels mixed and the reduced copies). `SmoothPanel` is drawn and checked on a device (`AndroidSmoothTest`), in the browser and in the iOS simulator.
- With a display (`xvfb-run -a mvn -B verify -Pplatform-tests`): `AwtPlatformWindowTest`, `AwtRenderBackendWindowTest`, `DesktopRendererParityTest`, `MovingRectangleDesktopTest`; on a device, `AndroidRenderParityTest` and `AndroidZoomParityTest`.

## Not done

- Smooth textures were not tried on a real phone nor on a real iPhone. The cached chunks of a tile map are sharp, whatever the sampling of its images; a map drawn without them follows its images.
- The capabilities of the window are not checked on Windows nor on Wayland. On macOS those of LWJGL are checked with the software OpenGL renderer only (ADR-0572).
- A hardware keyboard plugged into a device is not checked: the emulator has none. The insets of the system gestures are not checked on a device either: the emulator of the CI is at API 26.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 70
-->
