# Perspective floor

A background plane that repeats forever, seen in perspective: each row of an image already drawn in perspective is stretched and scrolled by its own factor, as a floor or, upside down, as a ceiling of clouds. A second kind of floor follows the camera of a world with depth. Both are drawn through a line table, which a game may also write itself.

- State: Available
- Modules: `scenery`, `render-api`, `render-awt`, `render-opengl`, `test-support`
- Requirements: `REQ-FLOOR-001` to `REQ-FLOOR-004`, `REQ-RASTER-002`
- Decision records (the reasons, opened by number): ADR-0136, ADR-0196, ADR-0245, ADR-0250, ADR-0256, ADR-0258, ADR-0259, ADR-0260, ADR-0289, ADR-0297, ADR-0461, ADR-0483, ADR-0506

## What it does

- `PerspectiveLayer` shows an image as a plane, beside the parallax layers. A game tunes how deep the view is and how fast the plane goes, by values that do not depend on each other.
- The plane has no jump, no seam and no reset at any scroll, and every renderer draws the same pixels.
- `DepthFloor` shows an image seen from above as the ground of a world in depth, by the projection that places its sprites: they stand on it when the camera moves sideways, up, or in depth.
- `LineTable` says, for each line drawn, which row of a source it shows, from where and with which step. The source is an image (`CommandBuffer.lines`) or the frame drawn so far (`CommandBuffer.lineScroll`, the line scroll of [`raster-effects.md`](raster-effects.md)).

## Rules

Units: pixels of the logical frame, X to the right, Y down on the screen; the scroll is the position of the view, X to the right and Y up, as for `ParallaxLayer`. A texel is a pixel of the source image, `W` texels wide and `H` rows high, its rows counted from the top. A scale is the width of a texel in frame pixels.

### Model

- The row `i`, `0` at the far edge, has the scale `scale_i = scaleTop + (scaleBottom - scaleTop) * (i + 0.5) / H`. The ratio `scaleBottom / scaleTop` is the depth: `1` is flat. The horizon of a plane that is not flat is `scaleTop * H / (scaleBottom - scaleTop)` rows beyond the far edge.
- The phase, in texels, is `frac((scrollX * nearFactor + drift) / (W * scaleBottom)) * W`, computed from the scroll at each frame. The drift term is what the plane moved by itself and what keeps it in place after a change at a scroll, wrapped modulo `W * scaleBottom`.
- The pixel `x` of a row, from the left edge of the plane, is at `u = ((x + 0.5 - cx) / scale_i + phase) mod W` and shows the texel `floor(u)`; `cx` is the vanishing point.
- The row `i` moves at `nearFactor * scale_i / scaleBottom` times the scroll, so the near edge moves at `nearFactor` times the scroll. All rows come back together after `W * scaleBottom / nearFactor` pixels of scroll.
- Changing `scaleTop` alone leaves the near edge and its speed unchanged.
- `FLOOR`: the row `i` of the plane is drawn `i` rows from its top. `CEILING`: the plane is upside down, its wide rows at the top.
- The top is at `floor(offsetY + scrollY * factorY)`, the left edge at `floor(offsetX)`. The plane is `H` rows high.

### Layer

| Setter | Default | Accepted |
|---|---|---|
| `setScale(top, bottom)` | `1`, `1` | finite and positive |
| `setFactor(near, y)` | `1`, `1` | finite |
| `setOffset(x, y)` | `0`, `0` | finite |
| `setDrift(pixelsPerSecond)`, positive to the right | `0` | finite |
| `setVanishingX(x)`, from the left edge of the plane | the center of its width (`isCentered()`, `getVanishingX()` then giving `0`) | finite |
| `setOrientation` | `FLOOR` | `FLOOR`, `CEILING` |
| `setWidth(pixels)` | the width of the frame | positive |
| `setLayer(layer)` | `0` | any |

- `update(seconds)` advances the drift.
- `setScale(top, bottom, scrollX)` and `setFactor(near, y, scrollX)` change the values while the view has scrolled: the plane keeps its place at that scroll, which is the one the last frame showed. The setters without a scroll place the plane from the scroll with the new values.
- `render(commands, scrollX, scrollY, width, height)` writes the table of the rows and adds one entry. Render a layer once per frame, with one layer per view of a split screen: the buffer refers to its one table.
- `getRowScale(row)`, `getRowStart(row)` and `getRowStep(row)` give the values of the last render, by row of the plane.

### Line table

- `LineTable(lines)` holds, per line, a source row, a start and a step, the last two in `1/4096` of a texel (`LineTable.ONE`). A new table shows each line as it is. A shift to the right by `o` pixels is the start `-o * ONE` with the step `ONE`.
- The pixel `x` of a line shows the column `floor((start + x * step) / 4096)`, computed in whole numbers by every renderer. A plane writes the start `floor(u_0 * 4096)` and the step `round(4096 / scale_i)`: the rounding moves the far end of a row by at most its width divided by 8192, in texels.
- `lines(table, width, wrap)` draws the last entry of the buffer `width` pixels wide and one row per line of the table, from its position rounded down. `WrapMode.REPEAT` takes the column modulo the width of the source rectangle, `CLAMP` repeats its ends. A line whose source row is outside the source rectangle draws nothing, nor does a texel outside the texture.
- The entry is ordered, clipped, tinted, faded and blended as every entry; its scale, rotation, pivot, normal map and raster are not used. Under a lighting, it hides the normals below it, where it covers the frame at half its opacity or more, as an entry without normal map. Sampling is nearest neighbor.
- Every renderer draws both sources; there is no capability query.
- `render-awt` and `render-opengl` draw the same pixels: exactly for an opaque texel of an untinted entry and for a line scroll, within 2 units per channel for a tinted, faded or blended one.

### The floor of a projection

`new DepthFloor(projection, image, texelsPerUnit)`, for a `Projection` ([`two-and-a-half-d.md`](two-and-a-half-d.md)): the ground of a scene whose camera moves in depth too, such as one that pulls back. The world is in meters, X to the right, Y up, Z away from the viewer.

- The image is a map of the horizontal plane: its columns go along X, its rows along Z, the bottom row the nearest. The point `(x, z)` is at `(x - originX) * densityX` texels from its left edge and `(z - originZ) * densityZ` from its bottom edge.
- With `f = zoom * zRef * pixelsPerUnit` and `h = cameraY - height`, the line `y` of the frame shows the plane at the distance `d = h * f / (y + 0.5 - vy)`, the point that the projection draws at the center of the line, one pixel being `d / f` meters wide. The start of the line is computed at the center of the pixel `0`, rounded down, and its step to the nearest: the right end of a line is off by at most the width of the frame divided by 8192, in texels.
- Every line under the horizon is drawn. The near and far limits of the projection, which hide sprites, do not cut the plane.
- A plane above the camera is a ceiling, on the lines above the horizon. At the height of the camera, nothing is drawn, and no entry added.
- The nearest texel is shown: the far lines skip texels, and fine contrasts flicker there. An image with soft colors, or fewer texels per meter along Z than along X, is quieter and smaller: the view flattens the plane along Z.
- The entry takes a tint, no raster.

| Setter | Default | Accepted |
|---|---|---|
| `setDensity(x, z)`, texels per meter | the value of the constructor on both axes | finite and positive |
| `setOrigin(x, z)`, the world point of the bottom-left corner of the image | `0`, `0` | finite |
| `setHeight(y)` | `0` | finite |
| `setWrap(x, z)` | `REPEAT`, `REPEAT` | `REPEAT`; `CLAMP`, the edge of the image goes on: a transparent border ends the plane |
| `setLayer(layer)` | `0` | any |
| `setTint(argb)` | none | any |

`render(commands)`, each frame after `projection.setCamera(...)`, writes the table and adds one entry as wide as the frame of the projection. A floor is rendered once per frame: a split screen has one per view. A renderer draws it in more than one call when its lines repeat a narrow image many times.

### Agreement with a projection

A `PerspectiveLayer` agrees with a projection only while the camera keeps its height and its depth. Under a camera at the height `h` above the floor, with the horizon at the screen line `vy` ([`two-and-a-half-d.md`](two-and-a-half-d.md)), a plane whose top is at the screen line `top > vy`, drawn from an image whose texel is `k` pixels of the reference plane wide, agrees with the objects of the projection when:

- `scaleTop = k * (top - vy) / (h * pixelsPerUnit)` and `scaleBottom = k * (top + H - vy) / (h * pixelsPerUnit)`;
- the scroll is the X of the camera in pixels, and `nearFactor = scaleBottom / k`;
- the vanishing point is that of the projection, `cx = vx - left`.

### Budgets

- `render-awt`: a plane of 96 rows at 640 by 360 pixels costs at most 0.2 ms as a median, and no more than the same image drawn unscaled. `AwtLinesBenchmarkTest` holds both: it runs in the trend job, not in the build of a pull request, and reports a miss of the comparison beyond 20 %. A plane with a tint is measured without a budget.
- `render-opengl`: one draw call for that plane, no texture uploaded, no shader of its own. A plane whose lines give more than 1,024 strips, such as a narrow image at small scales, takes more calls.
- Memory: the image and a table, never a resized row.

## API

Signatures: [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt), [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt).

| Type | Module | Role |
|---|---|---|
| `PerspectiveLayer`, `PerspectiveLayer.Orientation` | `scenery` | the plane |
| `DepthFloor` | `scenery` | the ground of a projection |
| `LineTable`, `WrapMode`, `CommandBuffer.lines`, `CommandBuffer.lineScroll` | `render-api` | a source walked line by line |
| `RecordedLineTable` | `test-support` | the table of a recorded entry or stage, for a test |

Example: `PerspectiveFloorExample`, a floor, a ceiling and mountains tuned with the keys, run by `PerspectiveFloorDesktop` (AWT) and `PerspectiveFloorLwjgl`; `DepthFloorExample`, a paved ground under pillars, seen by a camera that moves and pulls back. In the showcase, Fox Hop shows two planes and a ceiling, Copper Coast writes the table of its road itself, and Crimson Fell fights on a `DepthFloor`.

## Files and formats

A background file (`lionengine.background`) describes planes and parallax layers together: [`background-file.md`](background-file.md).

## Lifecycle and threads

- Runtime thread only. The drift advances in the update, the table is written in the render phase and read by the backend at the present.
- The layer and the floor do not own their image: the caller keeps it loaded and releases it.
- A `LineTable` belongs to the object that writes it; the command buffer refers to it until its next `clear()`.
- Nothing allocates after the creation, but the table of a `DepthFloor` again when the height of the frame of its projection changes.

## Platforms

- `render-opengl` cuts each line into strips read near the centers of their texels, on the desktop and on Android. On a device whose fragment stage has only medium precision, a pixel may show a neighboring texel: no test runs on such a device.
- The parity of the renderers is checked on Mesa llvmpipe and on the Android emulator, not on a hardware GPU.

## Editor impact

None of its own: a plane is edited as a layer of a background file, with its schema; the floor of a projection is code.

## Tests

- `PerspectiveLayerTest`, `PerspectiveLayerPhaseTest`: the model, the speeds, the loop distance, no jump at any speed, scrolls of ten million pixels, the changes at a scroll, the refusals, no allocation.
- `DepthFloorTest`: each line against the inverse of the projection at several cameras, zooms and vanishing points, a sprite of a `DepthLayer` on the texel of its point, the horizon, a ceiling, both wrap modes, the density, the origin, extreme values, the refusals, no allocation. `DepthFloorExampleTest`: the joints of the slabs on `render-awt`. On a device, `DepthTest.testDepthFloor` of `android/verification`.
- `LineTableTest`, `CommandBufferTest`: the table, the entry and the stage.
- `LineBackendContract`: the pixels of both sources against the rule, on `render-awt` (`AwtLineContractTest`), on the recording backend and on OpenGL (`GlLineContractTest`, `LwjglLineContractTest`).
- `GlLinesTest`, `GlLinesPrecisionTest`, `GlLineCallsTest`: the strips, their precision and the calls. `AwtLinesTest`: the CPU loops without allocation. `AwtLinesBenchmarkTest` (tag `benchmark`): the budgets.
- `PerspectiveFloorExampleTest`; with a display (`xvfb-run -a mvn -B verify -Pplatform-tests`), `DesktopRendererParityTest`, `PerspectiveFloorDesktopTest` and `PerspectiveFloorLwjglTest`; on a device, `AndroidLineParityTest` and `AndroidPerspectiveFloorTest`.

## Not done

- A rotation of the view over a plane; a curved or tilted plane, unless the game writes its table.
- A filtered sampling, smaller images for the far lines, a vertical stretch of a `PerspectiveLayer`, a raster palette or a fog on a plane.
- No method sets a `PerspectiveLayer` from a `Projection`, and a background file has no floor of a projection.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 386
-->
