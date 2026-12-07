# ADR-0246 — Raster effects batch 1: the signatures and details of the palette, the line program and the tables in `graphics`

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: agent, under the delegation of raster-effects batch 1 (new signatures implementing the VALIDATED [`features/raster-effects.md`](../features/raster-effects.md), `AGENTS.md` section 3, and the priorities of [ADR-0245](0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) decision 15: performance first, then the ease of use for a game), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-RASTER-003`; keeps `REQ-PERF-001` and `REQ-DET-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It applies decisions 3 to 7 and 12 of [ADR-0245](0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md)

## Context

The feature page states the raster palette and its file, the slots of an image, the segments of a line program and its camera line, the resolution into a line palette, and the fillers of the tables of a line scroll. It leaves to the pull request of batch 1 the signatures, and does not say whether the replacement colors of a palette file may be translucent, what a range whose end is not after its start writes, whether a program checks its rows against a palette, what the tables hold before the first write, how the travelling steps are computed, nor when a line scroll is known to need its source rows.

## Decision

1. **`RasterPalette`.** `RasterPalette.of(PixelBuffer)`, `getColorCount()`, `getRowCount()`, `getSource(color)`, `getColor(row, color)` (row `0` gives the source colors), `getSlot(argb)`, `index(PixelBuffer)`, `getSourceKey()`, `MAX_COLORS` (`255`); equal by value. Every pixel of a palette image is opaque, the replacement colors included: a translucent pixel is a mistake of the file, refused with its row and column. The colors are kept `0xRRGGBB`. The source colors are looked up in a table of 512 places with linear probing, built once, so that a slot costs one multiplication and, almost always, one comparison.
2. **Slots.** `getSlot` gives `0` for a pixel whose alpha is `0`, whatever its color, and for a color that is not a source color; otherwise the source color plus one, matched on red, green and blue whatever the alpha. `index` returns a new array of one byte per pixel, read as unsigned. `getSourceKey()` is `raster(RRGGBB,RRGGBB,...)`, upper case, the source colors in their order: the slots depend on nothing else.
3. **Mistakes of a palette image.** `of` refuses with an `IllegalArgumentException` whose message ends with `row R, column C`; `RasterPaletteLoader.load(resources, key)` with a `DefinitionException` whose source is the path of the key, whose line is the row and whose column is the column, without path. Rows and columns count from `1`. An image wider than 255 pixels is reported at row 1, column 256; an image of one row at row 2, column 1; a source color given twice at its second column, the message naming the first.
4. **`RasterPaletteLoader`.** A static `load(Resources, ResourceKey)`: the file is decoded by a `PngDecoder` with its default limits (ADR-0054), whatever its extension; the image is neither cached nor given a texture. A missing or unreadable file is a `ResourceException`, an invalid PNG an `ImageDecodingException` whose message starts with the key, as `ImageCache.load`.
5. **`LineProgram`.** `LineProgram(lines)`, `clear()`, `setCameraY(cameraY)`, `getCameraY()`, `bands(startLine, bandHeight, firstRow, rowCount)`, `split(line, row)`, `none(fromLine, toLine)`, `fill(fromLine, toLine, row)`, `set(line, row)`, `getRow(line)`, `getLineCount()`, `NO_ROW` (`0`). The methods return nothing: a segment is one statement. A range whose end is not after its start, and a line outside the frame given to `set`, write nothing, as the clipped part of any segment. A row is refused only when negative (and bands whose last row would pass the largest `int`): the program knows no palette, and one program may be resolved by several palettes; the resolution checks the rows. The camera line is a state of the program, `0` after `clear()`; lines are computed in `long`, so no pair of values overflows.
6. **`LinePalette`.** `LinePalette(palette, lines)`, `resolve(program)`, `getPalette()`, `getLineCount()`, `getColorCount()`, `getRow(line)`, `getColor(line, color)`. A new table holds the source colors on every line; a table of more values than an array holds is refused. `resolve` first checks every row of the program against the palette, so that a refused program changes nothing, then writes the lines whose row differs from the one resolved before. Batch 4 gives the constructor the texture store.
7. **`LineScroll`.** `LineScroll(lines)`, `clear()`, `setCameraY(cameraY)`, `getCameraY()`, `set(line, offset)`, `fill(fromLine, toLine, offset)`, `wave(fromLine, toLine, amplitude, wavelength, phase, linesPerStep)`, `steps(fromLine, toLine, stripHeight, strips, amplitude, step)`, `setRow(line, row)`, `rows(fromLine, toLine, sourceLine, step)`, `mirror(fromLine, toLine, axisLine)`, `getOffset(line)`, `getRow(line)`, `isMapped()`, `getLineCount()`.
   - Wave: the line `fromLine + i` takes `round(amplitude × sin(2π × (l + phase) / wavelength))`, `l = i − i mod linesPerStep`; the wavelength and the phase are in lines; the sine is the one of the particles (`ParticleAngles`: the angle reduced exactly to an eighth of a turn, then `StrictMath`), which gives the same bits on every platform and, unlike `StrictMath.sin` on a larger angle (32 bytes per call on OpenJDK 25), allocates nothing; `Math.round` rounds a half up; a line whose position over the wavelength is not a finite number of turns takes no offset.
   - Steps: the strip `c = floor(i / stripHeight) mod strips` takes `q` when `q ≤ amplitude` and `2 × amplitude − q` beyond, with `p = floor((step − c) / strips)` and `q = p mod (2 × amplitude)` (`0` for an amplitude of `0`): at each step one strip of each group of `strips` moves by one pixel, each strip one step after the one above it, every offset going from `0` to the amplitude and back.
   - Source rows: `rows` makes the line `fromLine + i` show `sourceLine + i × step`; `mirror` makes the line `axisLine + d` show `axisLine − 1 − d`; a source line may be outside the frame (the stage reads the nearest line of its viewport), and one computed beyond the range of an `int` is kept at the end of that range. With a camera line, the source lines are world lines as the lines written.
   - `isMapped()` is `true` once a line was given another line than itself since the last `clear()`; it stays `true` if that line is written back to itself, so that the test costs nothing per frame.
8. **Allocation.** Every method but the constructors, `RasterPalette.of`, `index` and the loader allocates nothing.

## Options considered

- **Taken**: the decisions above.
- Decision 1: ignoring the alpha of the replacement colors (a transparent padding pixel would silently become black); a binary search of the source colors (more comparisons per pixel of a bake).
- Decision 3: one exception type for both (`of` has no file to name; the loaders of the module report a file with `DefinitionException`).
- Decision 5: chained methods returning the program (shorter statements, but a setter returning its object is unusual in the module, and `clear()` would be the one exception); refusing a row above a palette at the call (the program would need its palette, and could not be shared); a camera line as a parameter of every segment (five `int` parameters in a row).
- Decision 6: one pass checking and writing (a refused program would leave the table half written).
- Decision 7: steps given as an array of offsets per strip advanced by the game (every game would write the same stepping); an exact `isMapped()` recomputed over the lines at each frame.

## Consequences

- Positive consequences: a game describes a gradient, a split and a wave in a few statements; a frame whose program did not change costs one comparison per line; the tables are the same on every platform.
- Costs / constraints: a palette file with a translucent pixel is refused; `isMapped()` may stay `true` for tables written back to themselves.
- Impact on modules and APIs: `graphics` (`RasterPalette`, `RasterPaletteLoader`, `LineProgram`, `LinePalette`, `LineScroll`). No new dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `RasterPaletteTest`, `RasterPaletteLoaderTest`, `LineProgramTest`, `LinePaletteTest`, `LineScrollTest`; the feature page, the API index, the traceability matrix. Android/DEX: `int`, `long` and `double` arithmetic, arrays, `Arrays.fill`, `System.arraycopy`, `Math.round`, `StrictMath.sin` and `StrictMath.cos` (API 1), `Math.floorDiv` and `Math.floorMod` on `long` (API 24), `Double.isFinite` (already run on API 26) and `Math.clamp` on `long` and on `double` (verified on API 26, ADR-0044; the probe of the Android job runs its `long` form); no new JDK API.

## Validation

ACCEPTED on 2026-12-07 under the delegation stated above; reviewed in the pull request of the batch.
