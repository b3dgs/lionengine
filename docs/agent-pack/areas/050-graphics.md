# Graphics

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Decode a PNG or GIF image into pixels and make a texture of it

- Module: `graphics`, `resources`, `render-api`
- Types: `PixelBuffer`, `PngDecoder`, `GifDecoder`, `ImageDecoder`, `ImageDecodingException`, `TextureStore`
- Example: `ImageDecodingExample`, `ImageFormatsExample`
- Since: 11.0.0

Open the key through `Resources` and close the stream; `decode` returns a new buffer owned by the caller: packed `0xAARRGGBB`, row-major from the top-left, straight alpha, pixels as unit; every PNG color type and bit depth, 16 bits reduced to 8, `tRNS`; interlaced and animated PNG rejected; images above 1,000,000 pixels of width or height, or above the pixel limit of the decoder (89,478,485 by default, `new PngDecoder(maxPixels)` for less), are refused from the header (ADR-0054); a read failure is an `IOException` (report it as an inaccessible resource), invalid content an `ImageDecodingException`; `copyPixels()` gives the array for `TextureStore.create`; a decoder is thread-safe; games normally load through the image cache, next row (REQ-SPRITE-009, REQ-SPR-001); `new GifDecoder()` (or `new GifDecoder(maxPixels)`) decodes the first image of a GIF file in its logical screen, the uncovered pixels and the transparent color transparent, interlaced or not, the same pixels on every platform; both decoders are registered by default on the `ImageCache` for `png` and `gif` (ADR-0120)

## Write a frame or an image as a PNG file

- Module: `graphics`
- Types: `PngEncoder`, `PixelBuffer`
- Example: *(the screenshot example of frame-capture batch 4)*
- Since: 11.0.0

`new PngEncoder().encode(pixels, output)` writes a `PixelBuffer` (for example a capture copied into one with `setPixels`) to a stream the caller opened, flushes nothing and closes nothing; RGB (color type 2) when every pixel is opaque, RGBA (6) with straight alpha otherwise, 8 bits per channel, no interlace, the filter None; an image wider or higher than `PngDecoder.MAX_DIMENSION`, or above the pixel limit (`PngDecoder.DEFAULT_MAX_PIXELS`, or `new PngEncoder(maxPixels)`), is an `IllegalArgumentException` before any byte is written; `PngDecoder` reads the file back to equal pixels; one instance may encode on several threads; the game chooses the key and opens it with `Resources.openWrite` (REQ-FE-004, ADR-0199)

## Check that a captured frame looks like a reference picture, ignoring a score, allowing a small difference per color channel, and see where it differs

- Module: `graphics`
- Types: `FrameComparison`, `FrameDifference`, `PixelBuffer`, `PngDecoder`, `PngEncoder`
- Example: `FrameComparisonExample`
- Since: 11.0.0

`new FrameComparison(red, green, blue, alpha, maxShare)` (each tolerance in `[0, 255]`, the share in `[0, 1]`, all `0` for `new FrameComparison()`) then `compare(pixels, width, height, reference, mask)` (the `int[]` of a capture, or `compare(PixelBuffer, reference, mask)`) gives a `FrameDifference`: `passed()`, `reason()`, the sizes, the counts of compared, masked and different pixels, the largest difference of each channel, the box of the different pixels, `getShare()`; the reference is read by the caller with `PngDecoder`; the mask is a `PixelBuffer` of the size of the reference, a pixel of alpha `0` is not compared, `null` for none; a pixel differs when one channel differs by more than its tolerance, the comparison passes when the share of different pixels is at most `maxShare` (no compared pixel: passed); a frame of another size does not pass, with its reason and no exception; `difference(pixels, width, height, reference, mask)` draws a new `PixelBuffer` of the size of the reference: red for a different pixel, blue for a masked one, the reference at a quarter of its brightness in grey elsewhere (for `PngEncoder`); a `null`, an array shorter than its size, a mask of another size or a value out of range is an `IllegalArgumentException`; pure and linear in the pixels (REQ-FE-005, ADR-0432)

## Decode JPEG or BMP images on desktop

- Module: `graphics-imageio` (contract in `graphics`)
- Types: `ImageIoDecoder`, `ImageDecoder`, `ImageCache.setDecoder`
- Example: `ImageFormatsExample`, `DesertRunDesktop`
- Since: 11.0.0

Register one `new ImageIoDecoder()` (or `new ImageIoDecoder(maxPixels)`) for each extension, for example `cache.setDecoder("jpg", decoder)`; the format is recognized from the content; same pixels layout, limits, errors and thread-safety as `PngDecoder`; first frame only (animated GIF); lossy results depend on the JDK; desktop only, never in an Android build (ADR-0105, REQ-SPRITE-009); GIF stays on the built-in `GifDecoder` unless the game registers this decoder for `gif` (ADR-0120)

## Decode JPEG, BMP or WebP images on Android

- Module: `graphics-android` (contract in `graphics`)
- Types: `BitmapFactoryDecoder`, `ImageDecoder`, `ImageCache.setDecoder`
- Example: `DesertRunAndroid`
- Since: 11.0.0

Register one `new BitmapFactoryDecoder()` (or `new BitmapFactoryDecoder(maxPixels)`) for each extension, for example `cache.setDecoder("jpg", decoder)`; every format of the platform `BitmapFactory`, recognized from the content (JPEG, GIF, BMP, WebP lossy, lossless and with alpha); straight-alpha pixels decoded unpremultiplied, sRGB; GIF stays on the built-in `GifDecoder` by default (ADR-0120); same limits (checked from the header before any pixel exists), errors and thread-safety as `PngDecoder`; the stream is read to its end; first frame only (animated GIF; an animated WebP may be refused on older versions); lossy results depend on the device; PNG stays on `PngDecoder`; Android only (ADR-0116, REQ-SPRITE-009)

## Load images once and share them between scenes, with their textures

- Module: `graphics`
- Types: `ImageCache`, `Image`, `PixelBuffer`
- Example: `ImageCacheExample`
- Since: 11.0.0

Create one cache with `Resources` and the backend's `TextureStore`; `load(key)` decodes at the first acquisition and shares the pixels and the texture afterwards; every acquisition returns a new `Image` handle that its acquirer releases (idempotent), normally the scene on exit; the image and its texture leave with the last handle, `size()` shows leaks; `add(key, discriminator, pixels)` caches a modified copy as a derived image; decoders by extension, `png` built in, `setDecoder` for others or a lower pixel limit; `getUsedBytes()` counts 4 bytes per pixel, `new ImageCache(resources, textures, maxBytes)` refuses an image above an opt-in limit; `reload(key)` decodes a changed image again between frames, for development; runtime thread only, checked: the thread of the first operation owns the cache (ADR-0055) (REQ-SPRITE-002, REQ-SPR-001, REQ-RES-004, REQ-RES-005, REQ-RT-003, REQ-RT-005)

## Cut an image into a grid of cells and group sheets by id

- Module: `graphics`
- Types: `SpriteSheet`, `SheetGrid`, `SheetGroup`
- Example: `SpriteSheetExample`
- Since: 11.0.0

Create a `SheetGroup` with the `ImageCache`, then `add(id, imageKey, grid)` per sheet; ids are resource keys unique in the group (duplicate refused by `add`, unknown refused by `get`, both `IllegalStateException`); cells numbered row by row from `0` at the top-left, `sheet.draw(commands, cell)` adds an entry with the source rectangle of a cell, whether its image is packed or not, and returns the buffer, to set its position and the other fields (`draw(commands, cell, variant)` reads the cell in a color variant of the image; a cell without pixels refused; ADR-0461); sizes, margin and spacing in pixels; columns and rows `SheetGrid.DERIVED` from the image as in Tiled; `acquire()` gives another user (a tile map) its own handle; each handle released by its acquirer, the last release frees every image; runtime thread only (REQ-SHEET-001, REQ-SHEET-002)

## Pack images into a texture atlas so that sprites of several sheets draw in one batch

- Module: `graphics`
- Types: `ImageCache.pack`, `ImageAtlas`, `Image.draw`
- Example: `AtlasExample`
- Since: 11.0.0

Before creating the sheets, give `cache.pack(keys)` (or `pack(keys, pageSize)`) the images drawn together; it decodes them at once and packs them into pages of at most `ImageAtlas.DEFAULT_PAGE_SIZE` (2048) pixels, cut to their content, each image with a border of one pixel repeating its edges (`ImageAtlas.SPACING`, 2 pixels between images); every later `load` of a listed key, a `SheetGroup`, a font, particle or tile map loader shares the packed image, so sheets and drawing code do not change and the engine drawers read the page; code that draws an image itself writes `image.draw(commands)`, or `image.draw(commands, x, y, width, height)` for a rectangle in pixels of the image (outside it refused), each returning the buffer, never `(0, 0)` of the texture (ADR-0461; `getTextureX()` and `getTextureY()` are for tools); `get(key)`, `isPacked(key)` (an image larger than a page, or cached before the pack, keeps its own texture), `getPageCount()`; the layout is deterministic; the pack is atomic against a missing image and the limit; `getUsedBytes()` counts each page once; the page leaves with its last image; `release()` the atlas with the scene; a normal map must be packed at the same place (same sizes in the same order in a second atlas); `reload` keeps the place of a packed image of the same size; runtime thread only (REQ-ATLAS-001, REQ-ATLAS-002, ADR-0228)

## Draw the frames of a packed or trimmed image: rectangles anywhere in the image with their offsets in a common frame size

- Module: `graphics`
- Types: `SheetFrame`, `SheetFrames`, `SheetGroup`, `SpriteSheet`
- Example: `FrameSheetExample`
- Since: 11.0.0

`new SheetFrames(frameWidth, frameHeight, List.of(new SheetFrame(x, y, width, height, offsetX, offsetY), ...))` lists the frames in cell order (each fitting in the frame size, a size of `0` for an empty frame), then `group.add(id, imageKey, frames)` (pivot at the center of the frame size) or `add(id, imageKey, frames, pivotX, pivotY)`; a frame outside the image is refused and the image released; `isGrid()` is `false`, `getCellWidth()`/`getCellHeight()` give the frame size, `getCellWidth(index)`, `getCellHeight(index)`, `getCellOffsetX(index)`, `getCellOffsetY(index)` the rectangle and offset of a frame (the cell size and `0` on a grid), columns, rows, margin and spacing `0`; `Sprite`, `AnimatedSprite` and `ParticleEmitter` draw the trimmed rectangle at its offset under the pivot of the full frame, the picture of the untrimmed frame under any scale, rotation and flip, and no entry for an empty frame; `TileMap` and the grid constructor of `BitmapFont` refuse a frame sheet (`IllegalArgumentException`); no animation or template: the Aseprite loader brings them (REQ-ATLAS-003, ADR-0237)

## Load a sprite sheet exported by Aseprite, with its tags as animations

- Module: `graphics`, `core`
- Types: `AsepriteLoader`, `SheetGroup`, `SpriteSheet`, `Animation`, `DefinitionException`
- Example: `AsepriteExample`
- Since: 11.0.0

Export the sheet from Aseprite with its JSON data (hash or array form, tags and slices listed), put both files side by side in the game data, then `new AsepriteLoader(resources).load(group, dataKey)` adds a frame sheet under the key of the data file: the frames in file order, trimmed ones with their offset, `meta.image` resolved beside the data file and of the size of `meta.size`; `getAnimation(tag)` gives each tag, its frame durations in seconds, `forward` and `reverse` looped, `pingpong` and `pingpong_reverse` ping-pong, a repeat count unrolled into one animation played once; the pivot is the first slice key with a pivot (bounds plus pivot), else the frame center; a rotated frame is refused; unknown fields are ignored and every mistake is a `DefinitionException` with the file, line, path and field (REQ-ATLAS-004, ADR-0241)

## Load a sprite sheet from its definition file

- Module: `graphics`, `core`
- Types: `SheetLoader`, `SheetDefinition`, `SheetGroup`, `SpriteSheet`, `DefinitionException`
- Example: `SheetLoaderExample`
- Since: 11.0.0

JSON file of format `lionengine.sheet` version 1: `image`, `cellWidth`, `cellHeight`, optional `columns`, `rows`, `margin`, `spacing`, `pivotX`, `pivotY` (pixels, default the cell center), `animations` (`frames`, `frameDuration` in seconds, optional `frameDurations`, `loop` `once`/`loop`/`ping-pong`, kept as `Animation` values: `getAnimation(name)`, `getAnimationNames()`), `templates` (`#RRGGBB` opaque or `#AARRGGBB` key and target colors, a key once, kept as `ColorMapping` values: `getTemplate(name)`, `getTemplateNames()`), `comment`; any other field is an error; `load(group, key)` adds the sheet under the key of the file; errors give file, line, column and JSON path, and a failed load changes nothing; runtime thread only (REQ-SHEET-003, REQ-DEF-002); `loader.read(key)` gives the `SheetDefinition` of the file alone (image key, grid, pivot, animations, templates), without its image, for rules and tools that draw nothing (ADR-0461)

## Draw a sprite: an image or a sheet frame, moved, scaled and rotated about its pivot

- Module: `graphics`, `render-api`
- Types: `Sprite`, `Image`, `SpriteSheet`, `CommandBuffer`
- Example: `SpriteExample`
- Since: 11.0.0

`new Sprite(image)` shows the whole image, `new Sprite(sheet)` its cells as frames (`setFrame(index)`); the sprite holds no image: the image stays owned by its acquirer (the cache handle or the sheet group) and a released image cannot be drawn (`IllegalStateException`); change it in the update phase: `setPosition`, `setScale` (negative mirrors), `setRotation` (degrees, counter-clockwise on screen, not normalized), `setPivot` (pixels from the frame top-left, default the image center or the sheet pivot), `setLayer`, `setTint` and `setAlpha` (per frame, next rows for color transforms); each frame `render(commands)` adds one command at its position, `render(commands, x, y)` at a position computed for the frame (interpolated, or from the camera) without changing it; scale, then rotation, then translation about the pivot; logical-frame pixels, Y down; nothing allocated (REQ-SPRITE-001, REQ-SPRITE-003, REQ-SPRITE-006, REQ-SPRITE-007)

## Draw text with a bitmap font: labels, scores and times

- Module: `graphics`, `render-api`
- Types: `BitmapFont`, `TextAlign`, `SpriteSheet`, `CommandBuffer`
- Example: `BitmapFontExample`
- Since: 11.0.0

Cut the font image into a sheet (`SheetGroup.add(id, imageKey, new SheetGrid(cellWidth, cellHeight))`), then `new BitmapFont(sheet, characters, advance)`: the character of each cell in cell order (each once, at most one per cell), the advance in pixels at scale 1; the font never changes: once per kind of text, `TextStyle style = new TextStyle().align(TextAlign.CENTER).scale(2).tint(argb).layer(layer)` (left, `1`, `CommandBuffer.NO_TINT` and `0` by default); each frame `font.draw(commands, text, x, y, style)`: one command per character, the position the top edge and the left edge, center or right edge, a whole scale, a tint (`CommandBuffer.NO_TINT` for the glyph colors); `getWidth(text, scale)` is length times advance times scale, `getLineHeight()` the cell height; a missing character is drawn as its upper-case form, else `?`, else not drawn (`getGlyph(c)`, `BitmapFont.NO_GLYPH`); a space only advances; the text is a `CharSequence` read without copy: append numbers to a reused `StringBuilder` and draw it, nothing allocated; one line, monospaced; the font holds no image: a released sheet cannot be drawn (`IllegalStateException`); refusals `IllegalArgumentException`; runtime thread only (REQ-SPRITE-011, ADR-0111)

## Read a proportional font from a BMFont text file: letters of their own widths, kerning

- Module: `graphics`, `core`, `resources`
- Types: `FontLoader`, `BitmapFont`, `SheetGroup`, `DefinitionException`
- Example: `ProportionalFontExample`
- Since: 11.0.0

`new FontLoader(resources).load(group, key)` on the runtime thread reads the text form of BMFont (`.fnt`, written by BMFont, Hiero and Littera), at most 1 MiB, UTF-8, and returns a `BitmapFont` drawn as above (`draw`, `getWidth`, `getAdvance(c)`, `getLineHeight()`); the page image (the folder of the file followed by `file` of the `page` line) joins the group as a sheet of one cell under the key of the font file, released with the group. Read: `common` (`lineHeight`, `scaleW`, `scaleH`, `pages=1`), `page` (`id=0`, `file`), `char` (`id`, `x`, `y`, `width`, `height`, `xoffset`, `yoffset`, `xadvance`, optional `page=0`; the space `id=32` required; ids outside `0` to `65535` skipped), `kerning` (`first`, `second`, `amount`; pairs of characters not listed skipped); other tags and keys ignored, `\r\n` accepted. Refused with a `DefinitionException` giving file, line, column and path `<tag>.<key>`, nothing added: another form (XML, binary), several pages, a missing or invalid value, a glyph outside the page, a character, pair or key given twice, no space, an unterminated quote, a page image smaller than the page; a missing file or image `ResourceException` (REQ-TEXT-002, ADR-0195)

## Lay out text in a box: wrapped at spaces and line breaks, aligned, paged for a dialogue box

- Module: `graphics`
- Types: `TextBox`, `VerticalAlign`, `TextAlign`, `BitmapFont`
- Example: `TextBoxExample`
- Since: 11.0.0

`new TextBox(font, width, height, lineCapacity)` once (the line arrays allocated then), then `setSize`, `setAlign(TextAlign)` (`LEFT` by default), `setVerticalAlign(VerticalAlign)` (`TOP`, `MIDDLE`, `BOTTOM`; `TOP` by default), `setSpacing(pixels)` (`0`), `setScale(factor)` (`1`), `setTint(argb)` (`NO_TINT`); `measure(text, start)` or `draw(commands, text, start, x, y)` (`(x, y)` the top-left corner of the box, the layer that of `setLayer(layer)`, `0` by default) lay the text out again from `start` without copying it, then `getLineCount()`, `getTextWidth()`, `getTextHeight()` and `getEnd()` answer for that layout. Breaks after spaces (U+0020) and at `\n` or `\r\n`; a word wider than the box broken, a line holding at least one character; trailing spaces not measured, spaces after a `\n` kept; lines limited by the capacity and the height, at least one while text remains; a dialogue draws the next page from `getEnd()`, the last page ending at the length. Every offset a whole number of pixels, nothing clipped, nothing allocated per call. Refused with `IllegalArgumentException`, the last layout kept: `null` arguments, a size, capacity or scale below `1`, a negative spacing, `start` outside `0` to the length, a position not finite; `IllegalStateException` from `draw` when the image of the font is released (REQ-TEXT-003, ADR-0195)

## Draw a background in parallax: sky, mountains, clouds scrolling slower than the world

- Module: `graphics`, `render-api`
- Types: `ParallaxLayer`, `Image`, `CommandBuffer`
- Example: `ParallaxExample`
- Since: 11.0.0

`new ParallaxLayer(image)`, `setFactor(x, y)` (part of the scroll followed: `0` still, `1` with the world; `1` by default), `setOffset(x, y)` (pixels, Y down), `setDrift(x, y)` (pixels per second, X right, Y up), `setRepeat(x, y)` (X only by default), `setLayer(layer)`; each frame `layer.update(seconds)` for the drift and `layer.render(commands, camera.getPixelX(alpha), camera.getPixelY(alpha), width, height)`; the image is drawn at `offsetX - scrollX * factorX + driftX`, rounded down, repeated to cover the frame; `setBands(lines, factors)` cuts the image into bands of rows from its top, each following its own part of the horizontal scroll, the rows under the last band the factor of the layer (`ParallaxExample.runBands`, ADR-0461); the caller keeps the image loaded; no allocation (REQ-SPRITE-012, ADR-0136)

## Draw a floor or a ceiling in perspective: each row of an image at its own horizontal scale and speed, without seam at any scroll

- Module: `graphics`, `render-api`
- Types: `PerspectiveLayer`, `Image`, `CommandBuffer`
- Example: `PerspectiveFloorExample`
- Since: 11.0.0

`new PerspectiveLayer(image)` over an image drawn in perspective by its artist (its row `i` is the row `i` of the plane, the far edge first), kept loaded by the caller; `setScale(top, bottom)` (frame pixels per texel at the far and at the near edge: their ratio is the depth, `1` and `1` by default), `setFactor(near, y)` (the speed of the near edge relative to the horizontal scroll, every other row following from its scale; the part of the vertical scroll), `setScale(top, bottom, scrollX)` and `setFactor(near, y, scrollX)` to change them while the view has scrolled without moving the plane (it keeps its place at that scroll, the one the last frame showed: the start of the step for a scene that draws between two steps; without the scroll, a change of `bottom` or `near` moves the whole plane at once), `setOffset(x, y)`, `setDrift(pixelsPerSecond)` with `update(seconds)` (clouds; positive to the right, as a `ParallaxLayer`), `setVanishingX(x)` (the center of the width by default), `setOrientation(PerspectiveLayer.Orientation.FLOOR or CEILING)`, `setWidth(pixels)` (the frame width by default), `setLayer(layer)`; each frame `render(commands, scrollX, scrollY, width, height)` adds one entry drawn line by line, once per frame (one layer per view of a split screen); every row comes back to its start after the scroll travels the image width times `bottom` over `near`; `getRowScale(row)`, `getRowStart(row)` and `getRowStep(row)` give the values of a row of the plane at the last render; nothing allocated after the creation (drawn by the renderers from the batches 2 and 3 of the feature, ADR-0258)

## Build a background of parallax layers and planes in perspective from a definition file, and give it new values while it runs

- Module: `graphics`, `core`, `render-api`
- Types: `BackgroundLoader`, `BackgroundDefinition`, `Background`, `ParallaxLayer`, `PerspectiveLayer`, `Unit`
- Example: `BackgroundExample`
- Since: 11.0.0

JSON file of format `lionengine.background`, version `1` (ADR-0355): `horizon` (pixels, Y down, the row the members anchored to it are placed from); `parallax`, the list of the `ParallaxLayer`s (`name` and `image` required, `factor` {`x`, `y`} in [0, 2], `follow` the name of a plane whose far edge the layer follows horizontally in place of `factor.x`, `x`, `y` in pixels, `anchor` `TOP` or `HORIZON`, `align` `TOP` or `BOTTOM` (the bottom edge of the image at `y`), `drift` {`x`, `y`} in pixels per second (`Unit.PIXELS_PER_SECOND`), `repeat` {`x`, `y`}, `layer`, `bands` [{`lines` at least 1, `factor` in [0, 2]}]: the image cut into bands of rows from its top, each following its own part of the horizontal scroll, the rows under the last band the factor of the layer, ADR-0439); `perspective`, the list of the `PerspectiveLayer`s (`name`, `image`, `orientation` `FLOOR` or `CEILING`, `factor` {`near`, `y`} in [0, 2], `scale` {`far`, `near`} above 0, `x`, `y`, `anchor`, `drift` in pixels per second, `vanishing` and `width` in pixels, `layer`); every member optional with the default of its setter but the names (unique among both lists) and the images; a mistake is a `DefinitionException` with the file, line, column, path and field. `new BackgroundLoader(resources).load(key)` gives an immutable `BackgroundDefinition` (`getHorizon()`, `getParallaxCount()`, `getPerspectiveCount()`; no image loaded); `new Background(definition, cache)` loads the images through the cache, on its thread, and builds the layers; each frame `update(seconds)` and `render(commands, scrollX, scrollY, width, height)` (the parallax layers then the planes, in the order of the file; no allocation); `getParallax(name)` and `getPerspective(name)` give a layer; `setDefinition(next)` applies a definition of the same layers (the same counts, and at each index the same name and image, else `IllegalArgumentException` and nothing changed; `checkDefinition(next)` checks without changing): a plane keeps its place at the scroll of the last render, a parallax layer goes to the place of its new factor, the drift is kept; `close()` releases the images, every other method but `isClosed()` then throws `IllegalStateException`; runtime thread only; `BackgroundLoader.getSchema()` publishes the schema, registered by the `editor` (REQ-EDIT-002, REQ-DEF-002, REQ-SPRITE-012, REQ-FLOOR-001)

## Draw a water from a definition file: a surface moved by a tide, the rows of the water in a line program, a wave, a tint and a surface line, given new values while it runs

- Module: `graphics`, `render-api`
- Types: `WaterLoader`, `WaterDefinition`, `Water`, `LineProgram`, `LineScroll`, `CommandBuffer`
- Example: `WaterExample`
- Since: 11.0.0

JSON file of format `lionengine.water`, version `1` (ADR-0357), every member optional with the default of Fox Hop's water: `line` (the rest line of the surface, a level line from the top of the level, Y down, `440`), `band` (lines per band, `7`), `tide` {`lines` `2`, `seconds` `6`}, `ripple` {`amplitude` `2` pixels, `length` `14` lines, `speed` `20` lines per second, `strip` `2` lines}, `tint` {`color` `#3896E6`, `opacity` `0.15`}, `surface` {`color` `#ECFAFF`, `opacity` `0.75`}, `layer` `0`; a mistake is a `DefinitionException` with the file, line, column, path and field. `new WaterLoader(resources).load(key)` gives an immutable `WaterDefinition` (`getLine()`); `new Water(definition, frameHeight, shapes)` (a `Shapes` of the game, closed after the water); each frame `resolve(cameraLine, time)` (the surface `line + round(tide.lines * sin(2 pi time / tide.seconds))`, its frame line `getWaterLine()`, the phase of the wave), then, after the game wrote its segments and `setCameraY(cameraLine)` on its `LineProgram`, `apply(program, deepRow, firstRow, count)` (the deepest row from the surface down, `count` bands of `band` lines over it, rows of the game), and `render(commands, width)` after the layers it covers (the wave as a line-scroll stage after `layer`, a rectangle of the tint from the surface down and a one-pixel surface line, nothing when the surface is under the frame; no allocation); `getSurface()`, `getShift(line)`; `setDefinition(next)` makes the next resolve, apply and render follow it; `close()` releases its state only, every other method but `isClosed()` then throws `IllegalStateException`; runtime thread only; `WaterLoader.getSchema()` publishes the schema, registered by the `editor` (REQ-EDIT-002, REQ-DEF-002, REQ-RASTER-002, REQ-RASTER-003)

## Give a level a theme from a definition file (a sky in bands of colors, the colors of the tiles by level line, tints by group, a background and a water), and fade to another theme by time or as the camera moves, in 8 or 4 bits per component

- Module: `graphics`, `render-api`
- Types: `ThemeLoader`, `ThemeDefinition`, `Theme`, `ThemeFade`, `ThemeView`, `LineProgram`, `LinePalette`, `ColorTransform`
- Example: `ThemeFadeExample`, `ThemeChangeExample`
- Since: 11.0.0

JSON file of format `lionengine.theme`, version `1` (ADR-0439), every member optional: `colorDepth` `8` or `4` (every color read or interpolated rounded to a multiple of 17 per component at 4), `steps` of a fade in [2, 64] (`16`), `sky` {`anchor` `TOP` or `HORIZON`, `band` lines (`1`), `stops` [{`line`, `color`}] strictly increasing}, `gradation` {`palette` the key of a raster palette image (required), `band` level lines (`16`), `colors` [{`source` a source color of the palette, `stops` in level lines}]}, `tints` [{`group`, `color`, `amount` (`0.5`)}], `background` and `water` the keys of a `lionengine.background` and a `lionengine.water` file read with it; a mistake is a `DefinitionException` with the file, line and field, a missing named file the `ResourceException` of its loader. `new ThemeLoader(resources).load(key)` gives a `ThemeDefinition` (`getColorDepth()`, `getSteps()`, `getBackgroundKey()`, `getWaterKey()`, `getPaletteKey()`); `new Theme(definition, cache, textures, frameHeight)` loads the background, creates the line palette of the gradation and one texel for the sky; each frame `update(seconds)`, `render(commands, scrollX, scrollY, width, height)` (the sky in `Theme.SKY_LAYER`, under every layer, then the background), `apply(program, cameraY)` (the rows of the bands of the gradation from the level line `0`, anchored to the world) then `getLinePalette().resolve(program)`, the line palette given once to the tile map with `TileMap.setRaster`; `getTint(group)` (`ColorTransform.NONE.withMask(color, amount)`, `NONE` for a group not listed), `getWater()` resolved with `getTime()`. `Theme` and `ThemeFade` are `ThemeView`s: keep one field of that type, the fade during the change and the second theme after it (ADR-0461, `ThemeChangeExample`). `new ThemeFade(first, second)` (both of the same lines and the same source colors of gradation, or none) computes `steps + 1` steps once: `start(seconds)` then `update(seconds)`, or `follow(from, to, position)` (clamped, walking back fades back); `getWeight()`, `getStep()`; it draws, applies and tints as a theme, two backgrounds of other files at the opacities `1 - t` and `t`, the water of the second from the half; it owns its line palette only; no allocation and no texture created while it fades; `ThemeLoader.getSchema()` publishes the schema, registered by the `editor` (REQ-RASTER-006, REQ-DEF-002)

## Generate a theme file from a few key colors (the sky from `skyTop` to `skyHorizon`, each source color of a raster palette moved toward `light` at the top of the level and toward `shade` at the bottom by a `contrast` in [0, 1], optionally at 4 bits per component), the same colors giving the same bytes

- Module: `graphics`
- Types: `ThemeGenerator`
- Example: `ThemeGenerateExample`
- Since: 11.0.0

`new ThemeGenerator(skyTop, skyHorizon, light, shade)` (contrast `0.5`, 8 bits) or `new ThemeGenerator(skyTop, skyHorizon, light, shade, contrast, colorDepth)` (colors `0xRRGGBB`, a contrast outside [0, 1] or a depth other than `8` or `4` is an `IllegalArgumentException`); `generate(palette, sources, skyLines, levelLines)` gives the UTF-8 bytes of a `lionengine.theme` file (ADR-0439) with `colorDepth`, `sky` (two stops, lines `0` and `skyLines`), `gradation` (two stops per source color, level lines `0` and `levelLines`, the source colors moved at most half way, `MAX_SHIFT_PERCENT`) and no tints; written to a file, read by `ThemeLoader`, or merged into a document by the theme tab of the editor as one undoable change (REQ-RASTER-007, ADR-0441)

## Flash the screen on a hit, or fade to a color between scenes

- Module: `graphics`, `render-api`
- Types: `ScreenFlash`, `Easing`, `CommandBuffer`, `TextureStore`
- Example: `ScreenFlashExample`
- Since: 11.0.0

`new ScreenFlash(textures)` (one white texture, released by `close()`); `flash(rgb, seconds, peak)` (from the peak to nothing) and `fade(rgb, seconds, fromOpacity, toOpacity)` (out to a color `0` to `1`, in `1` to `0`; the end value is kept), both linear, or `start(rgb, seconds, fromOpacity, toOpacity, easing)` with a monotone `Easing`; `update(unscaledSeconds)` each frame; `render(commands, width, height, layer)` adds one entry over the frame, nothing at opacity `0`; `isActive()`, `getOpacity()`, `clear()`; runtime thread only (REQ-SPRITE-013, ADR-0142, ADR-0461)

## Draw particles: sparks, smoke, dust, rain, fire

- Module: `graphics`, `core`, `render-api`
- Types: `ParticleEmitter`, `ParticleDefinitionBuilder`, `ParticleDefinition`, `ParticleRange`, `ParticleArea`, `ParticleFrames`, `ParticleLoader`
- Example: `ParticleExample`, `ParticleLoaderExample`
- Since: 11.0.0

Build a definition in code: `new ParticleDefinitionBuilder().rate(20.0).area(ParticleArea.RECTANGLE, w, h).direction(90.0, 30.0).speed(new ParticleRange(1.0, 3.0)).life(ParticleRange.of(2.0)).gravity(0.0, -9.8).drag(0.5).size(start, end).color(startRgb, endRgb).opacity(1.0, 0.0).easing(Easing.SMOOTHSTEP).blend(BlendMode.ADDITIVE).build()` (meters, seconds, degrees, Y up; the defaults of `ParticleDefinition`); `new ParticleEmitter(definition, capacity, random, textures)` (squares of a white pixel it owns, released by `close()`) or `(..., sheet)` (the cells of a sheet, frames `RANDOM` or `LIFE`); `setPosition(x, y)`, `setLayer`, `burst(n)`, `start()` and `stop()` for the rate; `setDefinition(newDefinition)` gives a running emitter a new definition (for example a file edited; REQ-EDIT-004): the capacity, position, layer, random source, carried fraction and emitting state are kept, the next update emits at the new rate, the particles alive keep their drawn values (position, velocity, age, life, sizes, rotation, spin, frame) while gravity, drag, colors, opacities, curve and blend follow the new definition, a `null` definition or other first or last frames is refused (`IllegalArgumentException`) and a closed emitter too (`IllegalStateException`), no allocation; `update(stepSeconds)` in each update step; `render(commands, view.scale(), view.offsetX(), view.offsetY(), alpha)` adds one entry per particle; a full pool drops and counts (`getDropped()`); the same seed gives the same particles; no allocation after creation; runtime thread only (REQ-PART-001 to REQ-PART-003, ADR-0211). Read the definition from a file: `new ParticleLoader(resources).load(new ResourceKey("particles/sparks.json"))` of format `lionengine.particles`, version `1`, every member optional with its default, named like the builder methods (`rate`, `area` {`shape`, `width`, `height`}, `direction` {`angle`, `spread`}, `speed`, `life`, `gravity` `[x, y]`, `drag`, `size`, `color` and `opacity` {`start`, `end`}, `easing`, `rotation` {`start`, `spin`}, `frames` {`first`, `last`, `choice`}, `blend`), a range a number or `[min, max]`, a color `"#RRGGBB"`, an enumeration by its upper-case name; a mistake is a `DefinitionException` with the file, line, column, path and field (REQ-PART-004, ADR-0214)

## Share one image between many sprites and users, and draw a modified copy

- Module: `graphics`
- Types: `Sprite`, `Image`, `ImageCache`, `PixelBuffer`
- Example: `SpriteSharingExample`
- Since: 11.0.0

Any number of sprites over one handle, and the sprites of every user that loads the same key (a cache hit, a handle of its own), draw one texture decoded once; each user releases its own handle, normally on exit, and its sprites then refuse to draw (`IllegalStateException`) even while another user keeps the image; the texture leaves with the last handle; for modified pixels, `copyToBuffer()`, change the copy, `ImageCache.add(key, discriminator, copy)` and draw it with its own sprites: the cached image never changes; after `reload(key)` every sprite draws the new texture (REQ-SPRITE-002, REQ-SPR-001)

## Tint, fade, flash or gray a sprite with a color transform

- Module: `graphics`, `render-api`
- Types: `ColorTransform`, `ColorMatrix`, `ImageCache`, `Sprite`
- Example: `ColorTransformExample`
- Since: 11.0.0

Build a `ColorTransform` from `ColorTransform.NONE`: `withMapping(ColorMapping)` (next row), `withGrading(ColorMatrix)` (4 by 5 matrix, `ColorMatrix.saturation(0.0)` for gray), `withMask(rgb, amount)` (silhouette fill, alpha kept: a hit flash), `withTint(argb)`, `withAlpha(alpha)`; applied in that order. Tint and alpha are per frame: `sprite.setTint`, `sprite.setAlpha`, no allocation. Mapping, grading and mask are baked once: `cache.bake(image, transform.getBakedPart())` returns a shared cached variant to draw and release like any image, then set the tint and the alpha of `transform.getFramePart()` on the sprite; `cache.bake(image, transform)` puts the tint and the alpha in the pixels too; `new Sprite(sheet, variant)` draws the frames of a sheet from a variant; a sprite never bakes (REQ-SPRITE-004, ADR-0056, ADR-0479)

## Draw color variants of one sprite, such as team colors, from the templates of its sheet

- Module: `graphics`
- Types: `ColorMapping`, `SpriteSheet`, `ColorTransform`, `ImageCache`, `Sprite`
- Example: `TeamColorExample`
- Since: 11.0.0

The `templates` of a sheet definition map exact key colors to target colors (`#RRGGBB` is opaque; the four channels must match, alpha included); `sheet.getTemplateNames()` in the order of the file, `sheet.getTemplate(name)` (`IllegalStateException` if absent) gives a `ColorMapping`, or build one in code from `ColorMapping.NONE.with(key, target)`; `cache.bake(sheet.getImage(), ColorTransform.NONE.withMapping(mapping))` returns a variant computed once and shared by every code baking the same mapping, whatever the template name; draw it with `new Sprite(sheet, variant)` and release it like any image; the mapping applies first, once per pixel from the source colors (a swap works), then grading, mask, tint and alpha; a sprite never bakes (REQ-SPRITE-005, ADR-0057)

## Load in the background behind a loading screen

- Module: `core`, `graphics`
- Types: `AsyncHandle`, `AsyncState`, `LoadGroup`, `AsyncLoading`, `AsyncWork`, `AsyncCompletion`, `AsyncDiscard`, `WorkerPool`, `Inbox`, `ImageCache`
- Example: `LoadingScreenExample`
- Since: 11.0.0

In the `enter` of a loading scene, `cache.loadAsync(key, workers, inbox)` with the platform's worker pool and the loop's inbox, then `group.add(handle)`; each update read `group.getState()`: `READY` hands the values over (`get()`) and switches scene, `FAILED` gives `getFailure()`; draw `getProgress()` in `[0, 1]`; states change only at inbox delivery; `cancel()` is best effort and a cancelled load caches nothing; the values of ready handles are owned and released by the requester; a module writes its own request with `AsyncLoading.submit(workers, inbox, work, completion)`, the work only reading and decoding, and a fifth argument, `AsyncDiscard`, for a result that holds an open file or a native object, freed when the request is cancelled (ADR-0473; `LongSound.prepareAsync` uses it); runtime thread only (REQ-RT-004, REQ-RT-010)

## Define the animations of a sprite in code or in its sheet definition

- Module: `graphics`
- Types: `Animation`, `AnimationLoop`, `SpriteSheet`, `SheetLoader`
- Example: `AnimationDefinitionExample`
- Since: 11.0.0

`new Animation(frames, frameDuration, loop)` or `new Animation(frames, frameDurations, loop)`: frames are cell indices of a sheet (at least one, zero or positive, may repeat), durations in seconds (positive, finite), `AnimationLoop.ONCE`, `LOOP` or `PING_PONG`; invalid values are an `IllegalArgumentException`; arrays copied, value equality. From a definition: `sheet.getAnimationNames()` in the order of the file, `sheet.getAnimation(name)` (`IllegalStateException` if absent), frames already checked against the cells, `frameDurations` overriding `frameDuration`; an animation only describes, playing it comes with the animator (REQ-ANIM-001); a drawing driven by the time of a rule needs no animator: `animation.getDuration()`, `getFrameAt(seconds)` and `getFrameAtProgress(progress)` give the cell to show, without state (ADR-0461)

## Play an animation from the update step: play, pause, resume, stop

- Module: `graphics`
- Types: `Animator`, `AnimatorState`, `Animation`
- Example: `AnimatorExample`
- Since: 11.0.0

`new Animator()` is stopped without animation; `play(animation)` starts from the first frame in every state (call it when the game's own state changes, not at every step), `stop()` returns to the first frame in every state, `pause()` only while playing, `resume()` only while paused (`IllegalStateException` otherwise, nothing changed); call `update(stepSeconds)` once per update step with the constant step (zero or positive, finite): the time left over by a frame carries into the next, several frames may pass in one step; `loop` restarts, `ping-pong` turns back (end frames once per turn), `once` ends `FINISHED` on its last frame after its duration; the render phase reads `getFrame()`, the cell to draw; reading never changes it, nothing allocated; runtime thread only (REQ-ANIM-002, REQ-ANIM-003, ADR-0058)

## Display and animate a sprite in the game loop

- Module: `graphics`, `runtime`
- Types: `AnimatedSprite`, `Sprite`, `Animation`, `Animator`, `SpriteSheet`
- Example: `AnimatedSpriteExample`
- Since: 11.0.0

`new AnimatedSprite(sheet)` (or `new AnimatedSprite(new Sprite(sheet, variant))` for a color variant); `play(animation)` checks every frame against the cells of the sprite (`IllegalArgumentException`), then plays from the first frame; `pause`, `resume`, `stop` as the animator; in the update step move `getSprite()` and call `update(stepSeconds)` with the constant step: the frame follows the animation; in the render phase `render(commands, x, y)` at the position interpolated with the loop's `alpha`: rendering only reads, the animation advances with the steps alone (REQ-LOOP-006); the image stays owned by its acquirer; nothing allocated; runtime thread only (REQ-ANIM-003, REQ-SPR-002)

## Make the animation of an object follow its state (idle, run, jump, an attack back to idle)

- Module: `graphics`, `core`
- Types: `AnimationStates`, `AnimationStatesBuilder`, `StateMachine`, `StateTrack`, `Animator`, `AnimatedSprite`
- Example: `AnimationStatesExample`
- Since: 11.0.0

One definition per kind of object, immutable, shared: `new AnimationStatesBuilder<>(Mode.class)`, `animation(state, animation)`, or `animation(state, animation, next)` for an attack that returns to `next` (the animation `ONCE`, any other refused with `IllegalArgumentException`), `build()`; a state without an animation leaves the animator as it is; in each step call the machine's `update`, then `states.update(machine, track, animator)` (or `sprite` for an `AnimatedSprite`), then the animator's `update`, and once after the machine's `start`: the state entered in the last update plays its animation from its first frame, also on a re-entry; a finished `ONCE` animation requests its next state unless a request is pending, entered at the next update of the machine (a transition the machine does not allow throws `IllegalStateException`); the handlers need no animation code; runtime thread only, nothing allocated (REQ-ANIM-004, ADR-0230, ADR-0238)

## Give a sprite a normal map, so that a light lights it by the direction it faces

- Module: `graphics`, `render-api`
- Types: `Sprite`, `AnimatedSprite`, `Image`, `CommandBuffer`
- Example: `LightsExample`
- Since: 11.0.0

Load or add the normal map as any image (`ImageCache.load`, `ImageCache.add`; the engine imposes no file name), of the size of the image the frames are drawn from, then `sprite.setNormalMap(image)` (`animated.getSprite().setNormalMap(image)` for an animated sprite): every entry of the sprite carries it and the cells of the normals are those of the colors; `getNormalMap()` reads it, `null` clears it, none by default; an image of another size is an `IllegalArgumentException` and a released one an `IllegalStateException`, nothing changed; the sprite releases nothing, and once the normal map is released `render` adds nothing and throws an `IllegalStateException`; a lighting stage of the buffer (`lighting`, `light`) is what the normal map is for, see the lights rows of the display part; no allocation (REQ-SPRITE-017, ADR-0209, ADR-0223, ADR-0226)

## Describe the colors of each line of the screen for an image of a few colors: read a raster palette, write a line program, resolve it

- Module: `graphics`
- Types: `RasterPalette`, `RasterPaletteLoader`, `LineProgram`, `LinePalette`
- Example: `RasterEffectsExample`
- Since: 11.0.0

`new RasterPaletteLoader(resources).load(key)` reads a palette image (a PNG file `K` pixels wide, at most 255: its first row the source colors as they appear in the art, all different, each next row the colors that replace them; every pixel opaque), or `RasterPalette.of(pixels)` builds it from a `PixelBuffer`; a mistake is refused with its row and column (`DefinitionException` with the key of the file from the loader, `IllegalArgumentException` from `of`). `palette.getSlot(argb)` and `index(pixels)` give the slot of a pixel, one byte: `0` for a transparent pixel or another color, the source color plus one otherwise, whatever the alpha; `getSourceKey()` names the source colors. Each frame: `program.clear()`, then segments in frame lines, line `0` at the top (after `setCameraY(cameraY)`, in world lines, Y down): `bands(startLine, bandHeight, firstRow, rowCount)` for a gradient, `split(line, row)` for everything below a line, `none(fromLine, toLine)`, `fill` and `set` for raw rows; a later segment overrides an earlier one and a segment is clipped to the frame; row `0` (`LineProgram.NO_ROW`) keeps the source colors. `linePalette.resolve(program)` writes the colors of the lines whose row changed and tells whether one did (a program of another line count or a row above the rows of the palette is refused, nothing changed); `getColor(line, color)` reads them. Nothing is allocated per frame; runtime thread. The line palette is created with the texture store of the render backend, `new LinePalette(textures, palette, lines)`, and closed by its creator; a sprite or a tile map draws with it through `setRaster` (the next row; ADR-0245, ADR-0246, ADR-0249, REQ-RASTER-003)

## Draw a sprite with a palette per line of the screen: a gradient, colors that change under a water line, without another image

- Module: `graphics`, `render-api`
- Types: `ImageCache`, `IndexMap`, `LinePalette`, `Sprite`, `AnimatedSprite`
- Example: `RasterEffectsExample`
- Since: 11.0.0

Once: `RasterPalette palette = new RasterPaletteLoader(resources).load(key)`; `IndexMap map = cache.bakeIndexMap(image, palette)` (the slot of each pixel of the image among the source colors of the palette, computed once, shared by every bake of that image for palettes of the same source colors, one byte per pixel counted by `getUsedBytes()`; `IllegalArgumentException` for an image of another cache, `IllegalStateException` for a released one or beyond the limit of the cache); `LinePalette colors = new LinePalette(textures, palette, frameHeight)` with the texture store of the render backend; `sprite.setRaster(map, colors)` (`animated.getSprite().setRaster` for an animated sprite). Each frame, before the present: write the `LineProgram` (`clear()`, `bands`, `split`, ...) and `colors.resolve(program)`, which tells the store once when a line changed and nothing otherwise; the sprite is then drawn with the colors of each frame line, at any position, mirrored or scaled. `setRaster(null, null)` clears it; one `null` alone, an index map of another size or place than the image of the sprite, or of another number of colors than the line palette, is an `IllegalArgumentException`, a released index map or a closed line palette an `IllegalStateException`, nothing changed; `getIndexMap()`, `getLinePalette()`. The sprite releases nothing: `map.release()` and `colors.close()` when the scene ends (`render` throws once one is gone). Each drawer has its own index map and line palette: a frame shows as many palettes as it needs. Same pixels on `render-awt` and `render-opengl`

## Fill the offsets and the source rows of a line scroll: a wave, steps travelling from strip to strip, a reflection

- Module: `graphics`, `render-api`
- Types: `LineScroll`, `CommandBuffer`
- Example: `RasterEffectsExample`
- Since: 11.0.0

`new LineScroll(lines)` for the height of the logical frame; each frame `clear()`, then by ranges of frame lines (world lines after `setCameraY`): `wave(fromLine, toLine, amplitude, wavelength, phase, linesPerStep)` (`round(amplitude * sin(2 * pi * (l + phase) / wavelength))`, the wavelength and the phase in lines, `linesPerStep` lines sharing an offset; the same on every platform), `steps(fromLine, toLine, stripHeight, strips, amplitude, step)` (one strip of each group of `strips` moves by one pixel at each step, from `0` to `amplitude` and back), `fill` and `set` for raw offsets in whole pixels, positive to the right; `mirror(fromLine, toLine, axisLine)` (the line under the axis shows the line above it), `rows(fromLine, toLine, sourceLine, step)` and `setRow` for the line each line shows; `getOffset(line)`, `getRow(line)`, `isMapped()` (a line shows another one); then `render(commands, layer)` adds the line scroll to the frame, once per frame, run after the entries of that layer inside the viewport of the next entries (drawn by the renderers from the batches 2 and 3 of the perspective floor). To shift real pixels in at the borders instead of repeating the edge pixel, call `commands.getGuardBand().setColumns(n)` with `n` the largest shift, draw the layers under the scroll and add the scroll in `new Viewport(-n, 0, width + 2 * n, height)` with the camera `n` columns further left, and draw the heads-up display after `resetViewport()`: the band is never shown (ADR-0452, REQ-RASTER-008). Nothing is allocated per frame (ADR-0245, ADR-0246, ADR-0258, REQ-RASTER-002, REQ-RASTER-003)

## Find the members, units and ranges of a sprite sheet or a particle definition file

- Module: `graphics`, `core`
- Types: `SheetLoader`, `ParticleLoader`, `Schema`, `Parameter`, `Alternatives`
- Example: `SheetLoaderExample`, `ParticleLoaderExample`
- Since: 11.0.0

The two formats declare their parameters in schemas (parameter-schemas batch 3, ADR-0331, ADR-0338), published by `SheetLoader.getSchema()` and `ParticleLoader.getSchema()` since editor-command-line batch 2: a sheet declares the grid in pixels, the pivot in pixels, its `animations` as a map of animation names to the object of an animation (`frames`, `frameDuration` and `frameDurations` in seconds, `loop` one of `once`, `loop`, `ping-pong`) and its `templates` as a map of names to maps of key colors to target colors; a particle file declares `rate`, `area`, `direction` in degrees, `speed` in m/s, `life` in seconds, `gravity` in m/s squared, `size` in meters, `color`, `opacity`, `rotation` in degrees, `frames` and the choices `easing` and `blend`, with the ranges its builder checks. A value valid before is valid now, with the same refusals, at the same place; nothing changes in a definition file. A `comment` stays allowed in the `animations` and the `templates` of a sheet (REQ-EDIT-002, REQ-SHEET-003, REQ-PART-004)

## Find the members of a sprite sheet or a particle definition file from the format

- Module: `graphics`, `core`
- Types: `SheetLoader`, `ParticleLoader`, `Schema`
- Example: `SheetLoaderExample`, `ParticleLoaderExample`
- Since: 11.0.0

Added by editor-command-line batch 2 (REQ-EDIT-010, REQ-EDIT-002, ADR-0341 decision 7): `getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it); the files read and their errors do not change. The `editor` registers it for `schema`, which writes `<format>.schema.json`: `SheetLoader.getSchema()` and `ParticleLoader.getSchema()` (the sheet is registered by the game registries of batch 3, its frames and grid being checked against the image).

## Follow a sprite sheet file changed while the game runs (the in-game editor)

- Module: `graphics`
- Types: `SheetLoader`, `SpriteSheet`, `AnimatedSprite`, `Animator`
- Example: `SheetReloadExample`
- Since: 11.0.0

Added by in-game-editor batch 8 (REQ-EDIT-004, `features/sprite-sheet.md`): `loader.loadAnimations(sheet, key)` reads the file again and returns its animations by name, checked against the sheet, changing nothing (`IllegalArgumentException` for a frame sheet or other cells than the sheet: cell size, columns, rows, margin, spacing, pivot; `DefinitionException` for a frame outside the cells; the image of the file is not read again); `sheet.setAnimations(map)` replaces the animations of the sheet (copied; every frame a cell, else `IllegalArgumentException` and nothing changed); `animator.replace(animation)` and `animated.replace(animation)` replace the animation being played in place, keeping the state, the frame index, the time spent in the frame and the direction of a ping-pong (fewer frames: the last frame, no time spent; `IllegalStateException` before the first play; `animated` also checks the frames against the sprite and shows the new frame), no allocation; `SheetReloader` of `edit-live` does these for the sprites of a changed file
