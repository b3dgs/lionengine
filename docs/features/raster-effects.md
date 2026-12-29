# Raster effects

A palette per line, line programs and a line scroll: the look of a frame changes line by line, driven by data, without one more image in memory, with the same pixels on every renderer.

- State: Available
- Modules: `graphics`, `scenery` (the line scroll, the raster of the layers), `render-api`, `render-awt`, `render-opengl`, `test-support`, `tilemap`, `examples`
- Requirements: `REQ-RASTER-001` to `REQ-RASTER-005`, `REQ-RASTER-008`, `REQ-RASTER-010`
- Decision records (the reasons, opened by number): ADR-0245, ADR-0246, ADR-0247, ADR-0248, ADR-0249, ADR-0256, ADR-0259, ADR-0260, ADR-0280, ADR-0292, ADR-0452, ADR-0461, ADR-0479, ADR-0483, ADR-0485, ADR-0505, ADR-0618 (with shaders and meshes)

## What it does

- **A palette per line.** The colors of an art are replaced, line by line of the frame, by other sets: a vertical gradient by bands, or the underwater colors below a line that moves every frame. Each object may have its own palette, and so may a layer of the background.
- **A line program.** A few segments, rewritten every frame, say which set of colors each line uses.
- **A line scroll.** After a chosen layer, each line of the frame drawn so far is shifted by some pixels, and may show another line: a wave or a reflection. The layers above it, such as a heads-up display, do not move.

The engine knows nothing of water or gradients here; the water read from a file is `Water` of `scenery` ([`background-file.md`](background-file.md)), built over these pieces.

## Rules

A **line** is a row of pixels of the logical frame, `0` at the top, counted downward, whatever the viewport. Colors are `0xRRGGBB`; a palette never changes the alpha. A **row** of a palette is one set of colors: row `0` holds the source colors, those of the art, and rows `1` to `N` their replacements.

### Raster palette

- `RasterPalette` is an immutable value: `K` source colors (`1` to `255`), all different and opaque, and `N` (at least `1`) replacement rows of `K` colors.
- `RasterPalette.of(pixels)` builds one from a `PixelBuffer`; `new RasterPaletteLoader(resources).load(key)` reads a PNG file.
- `index(pixels)` gives one byte per pixel, its **slot**: `0` for a pixel that is fully transparent or whose color is not a source color, `s + 1` for the source color `s`, whatever its alpha. Colors match exactly. `getSlot(argb)` gives one.
- The slots depend on the source colors and their order only; `getSourceKey()` names them in a cache key.

### Line program

- `LineProgram(lines)` holds a row number per line, `NO_ROW` (`0`, the source colors) at creation and after `clear()`. Each segment overrides what the earlier ones wrote:
  - `bands(startLine, bandHeight, firstRow, rowCount)`: band `i` of `bandHeight` lines takes the row `firstRow + i`;
  - `split(line, row)`: `row` from `line` (included) to the last line;
  - `none(fromLine, toLine)`, `fill(fromLine, toLine, row)`: `fromLine` included, `toLine` excluded;
  - `set(line, row)`.
- Only the lines of a segment inside the frame are written.
- `setCameraY(cameraY)` makes the segments written after it world lines (pixels, Y down), each placed at its line minus `cameraY`. `clear()` sets it back to `0`. One program can so anchor a gradient to the world and its last rows to the screen.
- A count that is not positive, a negative row or bands whose last row passes the largest `int` are refused, nothing written. Whether a row exists in the palette is checked at the resolution.

### Line palette

- `new LinePalette(textures, palette, lines)` holds `K` colors for each line, in the texture store. A line without a row holds the source colors.
- `resolve(program)` writes the colors of the lines whose row changed, tells the store once when one changed, and returns whether one did. A program of another line count or a row above `N` is refused before anything is written.
- `close()` releases it; a closed one refuses `resolve` and `getHandle` with an `IllegalStateException`.

### The raster of sprites and tile maps

- `ImageCache.bakeIndexMap(image, palette)` gives an `IndexMap`, the slots of an image: computed once, shared by the palettes of the same source colors, one byte per pixel in the memory of the cache, placed as the image in its texture (a packed image too), released with its last handle.
- An index map belongs to the image it was computed from: after the image was cached again, packed or reloaded, the next call computes another one, and the earlier handles keep theirs. The code that drew with the earlier one sets the new one.
- `Sprite.setRaster(indexMap, linePalette)` and `TileMap.setRaster(...)` write the raster on every entry; both `null` clear it, one alone is refused. An animated sprite takes it through `getSprite()`. The index map must have the size and the place of the image (of the tileset image for a map) and as many colors as the line palette; a released one is an `IllegalStateException`. The sprite and the map release nothing.
- `TileMapChunks` bakes an index map beside each chunk, and bakes the chunks again when the index map of the map changes, not when its line palette alone does: a game swaps palettes without baking.

### The raster of the scenery

- `ParallaxLayer.setRaster(indexMap, linePalette)` has the meaning, the refusals and the removal of `Sprite.setRaster`. Every copy and every band of the image takes it, in both renderings (by the scroll, by a distance), and the tint of the layer applies after. The index map is that of `getImage()`. Rendering with a released index map or a closed line palette is an `IllegalStateException`, nothing drawn.
- The layers of a background file are reached by their names: `layer = background.getParallax("hills")`, then `layer.setRaster(cache.bakeIndexMap(layer.getImage(), palette), colors)`. The raster is not in the file, and a new definition keeps it.
- A `DepthLayer` draws each sprite with the raster the sprite has, whatever its distance, and so do the objects a `DepthObjects` feeds it.
- With the line palette of a theme cycle ([`themes.md`](themes.md)), whose source colors are those of the background and of its props, a whole stage takes the colors of the hour: `program.clear()`, `cycle.apply(program, 0)` and `cycle.getLinePalette().resolve(program)` once per frame, before the present. The line `0` of the gradation is then the top of the frame. A theme gives its tint and its raster to nothing by itself: the game chooses the layers.
- What is drawn through a line table (a `PerspectiveLayer`, a `DepthFloor`) takes no raster: it is tinted. A ground that needs a palette per line is a mesh of one strip per line (example `GroundExample`).

### The raster of an entry

- `CommandBuffer.raster(indexMap, linePalette)` sets the raster of the last entry; each entry starts with `NO_RASTER` (`0`).
- For a pixel of line `y` drawn from a texel of slot `s`:
  - `s` is `0` outside the rectangle of the index map, and a texel of slot `0` keeps its color;
  - when `s` is at least `1`, its red, green and blue become the color `s - 1` of the line `min(y, lines - 1)` of the palette; its alpha is kept;
  - then the shader of the entry, which reads replaced colors only, and the colors of the vertices of its mesh ([`materials-and-meshes.md`](materials-and-meshes.md));
  - then the tint, the alpha and the blend mode apply as for every entry.
- The line is that of the pixel on the frame, also for a scaled or rotated entry, on a mesh and inside a viewport.
- An entry drawn through a line table ignores its raster ([`perspective-floor.md`](perspective-floor.md)). An entry whose index map or line palette is not alive, or whose two resources do not have the same number of colors, is drawn without raster. Its normal map is not changed by the raster.
- A split screen gives each view its own line palette, written from its own camera.
- A CPU backend rounds each channel half up; a GPU backend agrees within 2 units per channel, and exactly for an opaque texel of an untinted entry at full opacity. Where a pixel center falls exactly between two texels, a GPU may take either, with and without raster.

### Line scroll

- `CommandBuffer.lineScroll(layer, table)` adds a stage in the current viewport. It runs after the entries of its layer and below; the higher layers are drawn over its result, unmoved.
- The `LineTable` ([`perspective-floor.md`](perspective-floor.md)) gives, for each line of the frame, the line it shows, a start and a step in 1/4096 of a pixel. It has at least as many lines as the logical frame, else it is refused. It is read at the present, not copied: it is left unchanged until then.
- With `[left, right) x [top, bottom)` the viewport of the stage clipped to the frame and `s` the frame before the stage, a pixel becomes, for whole offsets, `s(clamp(x - offset(y), left, right - 1), clamp(row(y), top, bottom - 1))`: the columns uncovered repeat the edge pixel of the line, and nothing is read outside the viewport. Every backend draws the same pixels exactly.
- **Guard band** (`REQ-RASTER-008`): `CommandBuffer.setGuard(columns)`, `0` by default, at most the width of the frame, kept by `clear()`. The backend draws on a target wider by that many columns on each side and presents the logical frame only. With a viewport that covers the band, an uncovered column shows the band in place of the repeated edge. The game draws the band itself, with a wider viewport and its camera moved (ADR-0452).
- A stage of lights after a line scroll reads the normals where the entries drew them: the scroll does not move them.

`LineScroll(lines)` of `scenery` writes the table from an offset (whole pixels, positive to the right) and a source row per line. `clear()` gives no shift and each line itself; `setCameraY` works as in a line program; `render(commands, layer)` adds the stage. Its fillers, over the lines from `fromLine` (included) to `toLine` (excluded):

- `wave(fromLine, toLine, amplitude, wavelength, phase, linesPerStep)`: `round(amplitude * sin(2 * PI * (l + phase) / wavelength))`, with `l` the line from `fromLine` rounded down to a multiple of `linesPerStep`, the wavelength and the phase in lines. The sine is that of `core`, the bits of `StrictMath`, without allocation (ADR-0292).
- `steps(fromLine, toLine, stripHeight, strips, amplitude, step)`: strips of `stripHeight` lines whose offsets repeat every `strips` strips and climb one pixel per pass from `0` to `amplitude` and back, each strip one step later than the one before.
- `fill(fromLine, toLine, offset)` and `set(line, offset)`: raw offsets.
- `rows(fromLine, toLine, sourceLine, step)`, `mirror(fromLine, toLine, axisLine)` and `setRow(line, row)`: source rows, for a squash or a reflection (the line under the axis shows the one above it).

### Budgets

- `render-awt`: a tile layer with a raster costs no more than its Java2D drawing without one; a line scroll no more than one row copy and one edge fill per shifted line, plus one copy of the viewport when lines show other lines (ADR-0280). Measured values and the tolerance of the trend job: [`../testing.md`](../testing.md).
- `render-opengl`: no CPU fallback; an entry with a raster uploads its texture, its index map and its line palette once, then one upload per line palette updated and drawn.
- An index map holds one byte per texel; no copy of an image is made per set of colors.
- Writing, resolving, updating and presenting the tables allocates nothing in steady state.

## API

| Type | Module | Role | Example |
|---|---|---|---|
| `RasterPalette`, `RasterPaletteLoader` | `graphics` | the sets of colors | `RasterEffectsExample` |
| `LineProgram`, `LinePalette` | `graphics` | a row per line, and its colors in the texture store | `RasterEffectsExample` |
| `IndexMap`, `ImageCache.bakeIndexMap`, `Sprite.setRaster` | `graphics` | the slots of an image, and a sprite drawn with them | `RasterEffectsExample` |
| `TileMap.setRaster` | `tilemap` | a map drawn with a palette per line | `RasterEffectsExample` |
| `ParallaxLayer.setRaster`, `getImage` | `scenery` | a layer of a background drawn with a palette per line, beside the sprites of a `DepthLayer` | `RasterBackgroundExample` |
| `LineScroll` | `scenery` | offsets and source rows of the lines | `RasterEffectsExample` |
| `CommandBuffer.raster`, `lineScroll`, `setGuard` | `render-api` | an entry, a stage and the band of a frame | `RasterEffectsExample` |
| `TextureStore.createIndexMap`, `createLinePalette`, `update`, `RasterResources` | `render-api` | the resources of a backend and their checks | |

Signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt), [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt), [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt). The launchers of the example are `RasterEffectsDesktop` and `RasterEffectsLwjgl`. In the showcase, Crimson Fell gives one palette of the hour to the layers of its background and to the sprites of its stage.

### For a render backend

- A texture store holds index maps and line palettes in the handle space of its textures; `prepare` and `release` apply to them. A store without them keeps the default methods, which throw `UnsupportedOperationException`.
- `createIndexMap(x, y, width, height, colors, slots)`: the slots of a rectangle of a texture, row by row; the array is shared read-only.
- `createLinePalette(colors, lines, rgb)`: the color `c` of line `y` at `y * colors + c`. The array stays the caller's: it rewrites it, then calls `update(linePalette)`, and the new colors are drawn from the next present; a change without `update` may or may not be drawn.
- `RasterResources` holds the refusals of every store: a size or a count not positive, `colors` above `255`, a `null` or short array, a slot above `colors`, all with an `IllegalArgumentException`, as the `update` of a handle that is not a living line palette.
- A backend reads the raster of an entry with `RenderCommand.getIndexMap()` and `getLinePalette()`.
- `render-awt` draws an entry with a raster by a loop over the pixels of the frame. The fast path takes an entry that is not rotated, at scale `1` or `-1`, without tint, at full opacity, in the `NORMAL` mode, whose source rectangle lies in its index map; any other entry takes a much slower path, over the pixels whose center falls inside it. An entry that is only translated is placed on the nearest whole pixel, a half going up, as without raster.
- `render-opengl` draws them with a program of their own; a batch breaks where the raster changes. With high precision in the fragment stage, the limits are 255 colors and the largest texture of the device. With medium precision only, the line is exact up to a logical height of 1,024 lines and the color up to 127 source colors. A pixel center exactly between two texels may then take its color from one and its slot from the other.
- `TextureStore.prepare` refuses, with an `IllegalArgumentException` that gives the sizes, an index map that starts beyond the largest texture of the current context, and a line palette larger than it (ADR-0479). Without `prepare`, such an entry is drawn without raster.

## Files and formats

A palette is a PNG image: its width is `K`, its row `0` the source colors as they appear in the art, its rows `1` to `N` the replacements. Refused: a width above `255`, a height below `2`, a pixel that is not opaque, a source color given twice. `of` throws an `IllegalArgumentException` that ends with `row <row>, column <column>`, the loader a `DefinitionException` with the key, the row as its line and the column, all counted from `1`.

## Lifecycle and threads

- Runtime thread only. The game writes its programs and tables, resolves them before the present, and the backend reads them in `present`.
- The image cache owns the index maps (reference counted). The code that creates a `LinePalette` closes it. `LineProgram` and `LineScroll` are plain memory.
- A GPU backend uploads the index maps and the line palettes at the first frame that draws them, or at `prepare`, and again after a lost context.

## Platforms

The same pixels on the desktop and on Android, within the precision above. The shaders are GLSL ES 1.00, compiled as `#version 100` and `#version 120`; OpenGL ES 2.0 is enough.

## Editor impact

None: a palette is an image, and the programs and the scrolls are code. The water of a file has its schema and its tool in [`background-file.md`](background-file.md).

## Tests

- `RasterPaletteTest`, `RasterPaletteLoaderTest`, `LineProgramTest`, `LinePaletteTest`, `IndexMapTest`, `SpriteRasterTest` (`graphics`), `LineScrollTest` (`scenery`), `TileMapRasterTest` (`tilemap`: the chunks against the map drawn tile by tile).
- `LayerRasterTest` (`scenery`): the raster on every copy and band of a parallax layer by the scroll and by a distance, on a layer of a background and on the sprites of a depth layer, the refusals, the releases, no allocation. `RasterBackgroundExampleTest` (`examples`): the pixels of `render-awt` at three hours.
- `RasterBackendContract`, bound by `render-awt`, the recording backend, `render-opengl` over a fake OpenGL and on desktop OpenGL (platform tests, `-Pplatform-tests`): the resources and every pixel rule. `MaterialBackendContract`: the same rules through a shader and on a mesh.
- `AwtRasterTest`, `GlRasterTest`, `GlRastersTest`: the paths, the uploads, the medium precision simulated, no allocation. `AwtRasterBenchmarkTest`, `AwtLinesBenchmarkTest` (tag `benchmark`): the budgets.
- `DesktopRendererParityTest`, `RasterEffectsLwjglTest` (platform tests): `render-awt` against desktop OpenGL.
- `RasterEffectsExampleTest`, `RasterEffectsAllocationTest` (`examples`).
- On an Android device or emulator: `AndroidRasterParityTest`, `AndroidRasterEffectsTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- A palette of the layers in the background file, or layers that take the palette of their theme by themselves.
- A raster palette on what is drawn through a line table, or on the entries drawn into a texture.
- Color cycling as a feature (a game writes another row, or keeps several palettes), colors matched with a tolerance or a mask, a palette per column or per pixel.
- Sub-pixel shifts by `LineScroll`, and the scroll of one layer alone.
- A check on a hardware GPU: the tests run on software OpenGL.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 380
-->
