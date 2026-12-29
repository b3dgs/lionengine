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
- Example: *(the screenshot example)*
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

Create a `SheetGroup` with the `ImageCache`, then `add(id, imageKey, grid)` per sheet; ids are resource keys unique in the group (duplicate refused by `add`, unknown refused by `get`, both `IllegalStateException`); cells numbered row by row from `0` at the top-left, `sheet.draw(commands, cell)` adds an entry with the source rectangle of a cell, whether its image is packed or not, and returns the buffer, to set its position and the other fields (`draw(commands, cell, variant)` reads the cell in a color variant of the image; a cell without pixels refused; ADR-0461); sizes, margin and spacing in pixels; columns and rows `SheetGrid.DERIVED` from the image as in Tiled; `acquire()` gives another user (a tile map) its own handle; each handle released by its acquirer, the last release frees every image; `createEmpty()` gives another group, empty, over the same cache (no example: for the author of a loader, which adds several sheets there first, then to the group of its caller, so that a faulty image leaves that group unchanged, and releases the empty one; ADR-0499); runtime thread only (REQ-SHEET-001, REQ-SHEET-002)

## Pack images into a texture atlas so that sprites of several sheets draw in one batch

- Module: `graphics`
- Types: `ImageCache.pack`, `ImageAtlas`, `Image.draw`
- Example: `AtlasExample`
- Since: 11.0.0

Before creating the sheets, give `cache.pack(keys)` (or `pack(keys, pageSize)`) the images drawn together; it decodes them at once and packs them into pages of at most `ImageAtlas.DEFAULT_PAGE_SIZE` (2048) pixels, cut to their content, each image with a border of one pixel repeating its edges (`ImageAtlas.SPACING`, 2 pixels between images); every later `load` of a listed key, a `SheetGroup`, a font, particle or tile map loader shares the packed image, so sheets and drawing code do not change and the engine drawers read the page; code that draws an image itself writes `image.draw(commands)`, or `image.draw(commands, x, y, width, height)` for a rectangle in pixels of the image (outside it refused), each returning the buffer, never `(0, 0)` of the texture (ADR-0461; `getTextureX()` and `getTextureY()` are for tools); `get(key)`, `isPacked(key)` (an image larger than a page, or cached before the pack, keeps its own texture), `getPageCount()`; the layout is deterministic; the pack is atomic against a missing image and the limit; `getUsedBytes()` counts each page once; the page leaves with its last image; `release()` the atlas with the scene; a normal map must be packed at the same place (same sizes in the same order in a second atlas); `reload` keeps the place of a packed image of the same size; runtime thread only (REQ-ATLAS-001, REQ-ATLAS-002, ADR-0228)

## Pack the images and trimmed sprite sheets of a scene when the game is built, and load them from the atlas file

- Module: `graphics`, `editor` (desktop only, for the command)
- Types: `AtlasLoader`, `AtlasBuilder`, `BuiltAtlas`, `ImageAtlas`, `SheetLoader`, `SheetGroup`
- Example: `PackedAtlasExample`
- Since: 11.0.0

Write a packing file `{"format": "lionengine.packing", "version": 1, "atlas": "atlas/stage.json", "images": [...], "sheets": [...], "sheetFolders": [...]}` and run `EditorLauncher` with `pack <resources> <output> <packing>...` in the build; the scene then calls `new AtlasLoader(resources).load(cache, atlasKey)` before its sheets and images, which are loaded by their usual keys, and releases the `ImageAtlas` at its exit; a sheet of `sheets` or `sheetFolders` comes trimmed when its grid is the one packed: `isGrid()` is `false`, `Sprite`, `AnimatedSprite`, `ParticleEmitter` and `SpriteSheet.draw` draw it the same, code that adds a cell itself adds `getCellOffsetX(cell)` and `getCellOffsetY(cell)`; list in `images`, which packs whole, the tilesets, the grid fonts, the normal maps with their images and the sheets whose pixels a game reads; `AtlasBuilder` (`addImage`, `addSheet`, `build(key)`) and `BuiltAtlas` (`toBytes()`, `getPages()`, `getPageKeys()`, `getLeftAlone()`) are for a tool of a game; runtime thread only (REQ-ATLAS-005, REQ-ATLAS-006, ADR-0568)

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

## Read a TrueType font (`.ttf`) while the game runs, at any size, for any characters: no baking tool, translated texts, names typed by the player

- Module: `graphics`, `core`, `resources`
- Types: `TrueTypeLoader`, `TrueTypeSettings`, `BitmapFont`, `SheetGroup`, `DefinitionException`
- Example: `TrueTypeFontExample`
- Since: 11.0.0

With the scene, `new TrueTypeLoader(resources).load(group, id, fileKey, new TrueTypeSettings(size, characters))` gives a `BitmapFont` for `draw`, `TextBox`, `UiTheme` and the others; `size` in pixels per em (1 to 512), `characters` a set (`TrueTypeSettings.LATIN`, `ASCII`, `range(first, last)`) or the texts of the game one after the other; a third argument `false` for hard edges. One `id` per file and size: load each size drawn instead of scaling the text. White glyphs: `tint` gives the color. A character the font does not have is left out (`font.has(c)`). The image is released with the group. Refused with a `DefinitionException` naming the table, nothing added: PostScript outlines (`.otf`), a collection (`.ttc`), a damaged file, no space, more glyphs than an image of 2048 by 2048 holds (REQ-TEXT-005, REQ-TEXT-006, ADR-0606)

## Draw a text in Arabic, Hebrew or Hindi, or mixed with one: letters joined, order from right to left; place a caret or a selection in it

- Module: `graphics`, `core`
- Types: `TrueTypeLoader`, `BitmapFont`, `TextStyle`, `TextBox`, `GlyphLine`, `TextDirection`, `BidiLevels`, `TextClusters`
- Example: `ScriptTextExample`
- Since: 11.0.0

Load a font file of the language with `new TrueTypeSettings(size, texts)`, then `font.draw`, `TextBox`, the widgets and `TextField` as for any text: nothing else to do. The direction is that of the first letter; `new TextStyle().direction(TextDirection.RIGHT_TO_LEFT)` or `box.setDirection(...)` impose one. The alignment stays the game's: `TextAlign.RIGHT` for a menu read from right to left. One file per font: a mixed text needs a file with both scripts. A font of an image is ordered, not joined. For a caret of the game: `GlyphLine line = new GlyphLine()` once, `line.layout(font, text, TextDirection.AUTO)`, `getWidth()`, `getCaretX(index)`, `getIndexAt(x)`, `select(from, to)` then `getLeft(part)` and `getRight(part)`, `draw(commands, x, y, style)`; no allocation once grown (REQ-TEXT-007, REQ-TEXT-009, ADR-0607)

## Put pictures inside a text: emoji, hearts, icons of the buttons of a gamepad

- Module: `graphics`
- Types: `TextPictures`, `BitmapFont`, `SpriteSheet`
- Example: `ScriptTextExample`
- Since: 11.0.0

`BitmapFont text = font.withPictures(new TextPictures(sheet, List.of(...)))`: the string `i` gives the characters the cell `i` of the sheet is drawn for, one emoji, several (the longest match wins), or a character of the private use area the game chooses (`(char) 0xE000` to `0xF8FF`) for an icon, which its strings files may hold. A picture is as wide as its cell, centered in the line, in its own colors (only the opacity of the tint applies), one stop of the caret. U+FE0F is ignored, an unknown skin tone left out. The sheet stays owned by its group (REQ-TEXT-008, ADR-0608)

## Build a proportional font in code, from glyphs the game drew or a format of its own

- Module: `graphics`
- Types: `BitmapFontBuilder`, `FontGlyph`, `BitmapFont`, `SheetGroup`, `PixelBuffer`
- Example: *(none; `BitmapFontBuilderTest`)*
- Since: 11.0.0

`SheetGroup.add(id, discriminator, pixels, new SheetGrid(width, height))` makes a sheet on a `PixelBuffer` of the game, then `new BitmapFontBuilder(lineHeight).glyph(character, new FontGlyph(x, y, width, height, offsetX, offsetY, advance))...kerning(first, second, amount)...build(sheet)`; the space needs a glyph, each character and pair comes once (REQ-TEXT-004, ADR-0606)

## Lay out text in a box: wrapped at spaces and line breaks, aligned, paged for a dialogue box

- Module: `graphics`
- Types: `TextBox`, `VerticalAlign`, `TextAlign`, `BitmapFont`
- Example: `TextBoxExample`
- Since: 11.0.0

`new TextBox(font, width, height, lineCapacity)` once (the line arrays allocated then), then `setSize`, `setAlign(TextAlign)` (`LEFT` by default), `setVerticalAlign(VerticalAlign)` (`TOP`, `MIDDLE`, `BOTTOM`; `TOP` by default), `setSpacing(pixels)` (`0`), `setScale(factor)` (`1`), `setTint(argb)` (`NO_TINT`); `measure(text, start)` or `draw(commands, text, start, x, y)` (`(x, y)` the top-left corner of the box, the layer that of `setLayer(layer)`, `0` by default) lay the text out again from `start` without copying it, then `getLineCount()`, `getTextWidth()`, `getTextHeight()` and `getEnd()` answer for that layout. Breaks after spaces (U+0020) and at `\n` or `\r\n`; a word wider than the box broken, a line holding at least one character; trailing spaces not measured, spaces after a `\n` kept; lines limited by the capacity and the height, at least one while text remains; a dialogue draws the next page from `getEnd()`, the last page ending at the length. Every offset a whole number of pixels, nothing clipped, nothing allocated per call. Refused with `IllegalArgumentException`, the last layout kept: `null` arguments, a size, capacity or scale below `1`, a negative spacing, `start` outside `0` to the length, a position not finite; `IllegalStateException` from `draw` when the image of the font is released (REQ-TEXT-003, ADR-0195)

## Flash the screen on a hit, or fade to a color between scenes

- Module: `graphics`, `render-api`
- Types: `ScreenFlash`, `Easing`, `CommandBuffer`, `TextureStore`
- Example: `ScreenFlashExample`
- Since: 11.0.0

`new ScreenFlash(textures)` (one white texture, released by `close()`); `flash(rgb, seconds, peak)` (from the peak to nothing) and `fade(rgb, seconds, fromOpacity, toOpacity)` (out to a color `0` to `1`, in `1` to `0`; the end value is kept), both linear, or `start(rgb, seconds, fromOpacity, toOpacity, easing)` with a monotone `Easing`; `update(unscaledSeconds)` each frame; `render(commands, width, height, layer)` adds one entry over the frame, nothing at opacity `0`; `isActive()`, `getOpacity()`, `clear()`; runtime thread only (REQ-SPRITE-013, ADR-0142, ADR-0461)

## Draw particles: sparks, smoke, dust, rain, fire

- Module: `graphics`, `core`, `render-api`
- Types: `ParticleEmitter`, `ParticleDefinitionBuilder`, `ParticleDefinition`, `ParticleRange`, `ParticleArea`, `ParticleFrames`, `ParticleContact`, `ParticleLoader`
- Example: `ParticleExample`, `ParticleLoaderExample`, `ParticleGroundExample`, `ParticleWindExample`
- Since: 11.0.0

Build a definition in code: `new ParticleDefinitionBuilder().rate(20.0).area(ParticleArea.RECTANGLE, w, h).direction(90.0, 30.0).speed(new ParticleRange(1.0, 3.0)).life(ParticleRange.of(2.0)).gravity(0.0, -9.8).drag(0.5).size(start, end).color(startRgb, endRgb).opacity(1.0, 0.0).easing(Easing.SMOOTHSTEP).blend(BlendMode.ADDITIVE).build()` (meters, seconds, degrees, Y up; the defaults of `ParticleDefinition`); `new ParticleEmitter(definition, capacity, random, textures)` (squares of a white pixel it owns, made by its first render without a painter and released by `close()`, ADR-0531) or `(..., sheet)` (the cells of a sheet, frames `RANDOM` or `LIFE`); `setTint(argb)` multiplies the colors and the opacity of its particles at any frame, `CommandBuffer.NO_TINT` by default (the light of the scene, REQ-PART-005, ADR-0508); `setGround(y)`, `ParticleEmitter.NO_GROUND` by default, gives it a horizontal floor in meters, and `.ground(ParticleContact.STAY, bounces, restitution, friction)` of the builder says what happens there: the particle bounces, then dies (`DIE`, the default) or stays until its life ends (`STAY`); after `update`, `getLandingCount()` and `getLandingX(i)` give where particles landed in it, and `getLandingSize(i)` their size there, for a mark, a splash or a sound (REQ-PART-006, ADR-0508, ADR-0531); `setGround(low, high)` gives the ground a depth, as a floor seen from the side: each particle lands on a height of its own between the two, `getLandingY(i)` gives it, `getGround()` is the lowest and `getGroundHigh()` the highest, `keepAboveGround()` removes the particles in flight under theirs (REQ-PART-011, ADR-0512); `setWind(x, y)`, at any step, is the velocity of the air in m/s to which the drag brings each particle in flight (it tends to `wind + gravity / drag`; no effect without drag, REQ-PART-007), `setRateScale(scale)` multiplies the rate, `0` to stop, `1` by default, not the bursts (REQ-PART-008), and `.aligned(true)` of the builder turns an image drawn pointing to the right where its particle goes (REQ-PART-009, ADR-0509); `setVelocity(x, y)` is added to that of the next particles, `burst(n, width, height)` throws in a rectangle around the position, `setSizeVelocity(x, y)` makes the largest particles faster than the smallest, `keepInside(left, bottom, right, top)` removes those outside a rectangle and `keepOutside(first, left, bottom, right, top, seconds)` the newest ones inside one, `getReach()` is half the diagonal of the largest image (ADR-0510; a rain or a snow over a view is `Precipitation` of `scenery`); `setPosition(x, y)`, `setLayer`, `burst(n)`, `start()` and `stop()` for the rate; `setDefinition(newDefinition)` gives a running emitter a new definition (for example a file edited; REQ-EDIT-004): the capacity, position, layer, tint, ground, floor and its gap, wind, velocity, velocity by size, scale of the rate, random source, carried fraction and emitting state are kept, the next update emits at the new rate, the particles alive keep their drawn values (position, velocity, age, life, sizes, rotation, spin, frame) while gravity, drag, contact with the ground, colors, opacities, curve and blend follow the new definition, a `null` definition or other first or last frames is refused (`IllegalArgumentException`) and a closed emitter too (`IllegalStateException`), no allocation; `update(stepSeconds)` in each update step; `render(commands, view.scale(), view.offsetX(), view.offsetY(), alpha)` adds one entry per particle; a full pool drops and counts (`getDropped()`); the same seed gives the same particles; no allocation after creation; runtime thread only (REQ-PART-001 to REQ-PART-003, ADR-0211). Read the definition from a file: `new ParticleLoader(resources).load(new ResourceKey("particles/sparks.json"))` of format `lionengine.particles`, version `1`, every member optional with its default, named like the builder methods (`rate`, `area` {`shape`, `width`, `height`}, `direction` {`angle`, `spread`}, `speed`, `life`, `gravity` `[x, y]`, `drag`, `ground` {`contact`, `bounces`, `restitution`, `friction`}, `size`, `color` and `opacity` {`start`, `end`}, `easing`, `rotation` {`start`, `spin`, `aligned`}, `frames` {`first`, `last`, `choice`}, `blend`), a range a number or `[min, max]`, a color `"#RRGGBB"`, an enumeration by its upper-case name; a mistake is a `DefinitionException` with the file, line, column, path and field (REQ-PART-004, ADR-0214)

## Play an effect of several emitters with one call: an explosion with its flash, its sparks and its smoke

- Module: `graphics`
- Types: `ParticleEffect`, `ParticleEffectLoader`, `ParticleEffectDefinition`, `ParticleEffectPart`, `ParticleEffectTiming`, `ParticleEmitter`
- Example: `ParticleEffectExample`
- Since: 11.0.0

JSON file of format `lionengine.particle-effect`, version `1`: `parts`, each with `particles` (the key of a `lionengine.particles` file), `sheet`, `capacity` (`64`, over every play), `burst`, `delay` and `duration` in seconds or `endless`, `offset` `[x, y]` in meters, `layer`. `new ParticleEffectLoader(resources).load(key)`, then `new ParticleEffect(definition, plays, random, textures)` (`plays` at once at most; with a function from the id of a sheet to the `SpriteSheet` loaded before `textures` when a part names one: load those of `definition.getSheets()`); `play(x, y)` in meters at each explosion, its handle kept only to `move(play, x, y)` or `stop(play)` it, `ParticleEffect.NO_PLAY` when every play is taken; each step `update(seconds)`, each frame `render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha)`; `getEmitter(part)` for a ground, a wind or a tint; `close()` with the scene. Nothing allocated after the creation (REQ-PART-015, ADR-0556)

## Make a rain, debris or drops land on the tiles and the slopes of a level, and hide behind a floor to show again under it

- Module: `graphics`
- Types: `ParticleFloor`, `ParticleEmitter`, `ParticleRange`
- Example: `ParticleFloorExample`
- Since: 11.0.0

`emitter.setFloor((x, fromY, toY) -> ...)`, beside `setGround`: return the highest floor of the level in `[toY, fromY]` at `x`, in meters, Y up, both ends included, or `ParticleEmitter.NO_GROUND`; asked once by `update` for each particle that goes down, at its `x` at the end of the step, met from above only, the highest of floor and ground first; `null` removes it. Alone, the contact of the definition (`.ground(...)` of the builder) applies as on the ground. With `setFloorGap(new ParticleRange(min, max))`, in meters, the particle lands there (`getLandingCount()`, `getLandingX(i)`, `getLandingY(i)`, `getLandingSize(i)`: a splash), goes on hidden for a way drawn from the range, then is shown again; hidden, it still counts in `getCount()`, is not drawn and is not told as a landing. Create the floor once, no allocation in it. A landing does not give the index of its particle; a `Precipitation` also fills the view under the floors (REQ-PART-012, ADR-0527)

## Draw particles by the game's own picture: streaks of whole pixels, a cell chosen by velocity or size

- Module: `graphics`, `render-api`
- Types: `ParticlePainter`, `ParticleEmitter`, `ParticleValues`, `CommandBuffer`
- Example: `ParticleFloorExample`
- Since: 11.0.0

`emitter.render(commands, scale, offsetX, offsetY, factor, (buffer, emitter, index, x, y) -> ...)` calls the painter for each particle not hidden, the oldest first, with its interpolated center in pixels of the frame; the painter adds its entries to `buffer` and sets their layer, tint, blend mode and opacity itself, those of the emitter are not applied; `emitter.getParticles()`, a `ParticleValues`, always the same object, gives by index: `getVelocityX`, `getVelocityY` (m/s, Y up), `getSize` (the start size drawn at birth, in meters), `getShare` (age by life, in `[0, 1)`), `getWay` (meters since it was shown again under a floor, infinite if never hidden: `Math.min(1.0, way / fade)` for an opacity). Create the painter once, no allocation in it (REQ-PART-013, ADR-0527, ADR-0541)

## Keep the emitters of the effects of a scene together: one by particle file, thrown by index, updated, drawn and closed at once

- Module: `graphics`, `resources`, `render-api`
- Types: `ParticleBank`, `ParticleEmitter`
- Example: `ParticleBankExample`
- Since: 11.0.0

`new ParticleBank(resources, textures)` (or `new ParticleBank(resources)` when all are drawn from sheets), then `add(file, capacity, random, layer)` or `add(file, capacity, random, layer, sheet)` for each: its index is its rank, the order of the updates and of the drawing; `burst(index, count, x, y)` when something happens; `owed = emit(index, owed + rate * seconds, x, y)` for what emits all the time, one `owed` by thing, the fraction returned; `update(seconds)`, `render(commands, scale, offsetX, offsetY, factor)`, `clear()`, `getCount()`, `getDropped()`, `close()` with the scene; `get(index)` for a ground, a floor, a wind, a tint; never update or close an emitter of the bank yourself (REQ-PART-014, ADR-0527)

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

In the `enter` of a loading scene, `cache.loadAsync(key, workers, inbox)` with the platform's worker pool and the loop's inbox, then `group.add(handle)`; each update read `group.getState()`: `READY` hands the values over (`get()`) and switches scene, `FAILED` gives `getFailure()`; draw `getProgress()` in `[0, 1]`; states change only at inbox delivery; `cancel()` is best effort and a cancelled load caches nothing; the values of ready handles are owned and released by the requester; a module writes its own request with `AsyncLoading.submit(workers, inbox, work, completion)`, the work only reading and decoding, and a fifth argument, `AsyncDiscard`, for a result that holds an open file or a native object, freed when the request is cancelled or the loop ends before its delivery (ADR-0473, ADR-0533; `LongSound.prepareAsync` uses it); runtime thread only (REQ-RT-004, REQ-RT-010)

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

## Draw a figure made of parts that move by their joints (cutout animation): a fighter, a robot, a boss, with animations by keys, blends, gear, aimed bones and limbs that come off

- Module: `graphics` (package `graphics.skeleton`), `core`
- Types: `Skeleton`, `SkeletonDefinition`, `SkeletonDefinitionBuilder`, `SkeletonBone`, `SkeletonSlot`, `SkeletonPicture`, `SkeletonAnimation`, `SkeletonAnimationBuilder`, `SkeletonTurn`, `SkeletonPlayer`, `SkeletonLoader`, `SheetLoader`
- Example: `SkeletonExample`
- Since: 11.0.0

One definition per kind of figure: `new SkeletonLoader(resources).load(key)`, a file of format `lionengine.skeleton` (`sheet`, `bones` {`name`, `parent`, `x`, `y`, `rotation`}, a parent before its children, `slots` {`name`, `bone`, `attachments`, `empty`} from the back to the front, `animations` {`duration`, `loop`, `bones`}, a key {`time`, `rotation`, `x`, `y`, `scaleX`, `scaleY`, `easing`, `turn`}), or `new SkeletonDefinitionBuilder().bone(...).slot(...).animation(name, animation).build()`; pixels of the art, Y down, degrees counter-clockwise on the screen, `0` as drawn, the keys added to the bone at rest. Load the sheets of `definition.getSheets()` into a `SheetGroup`, then one `new Skeleton(definition, sheets)` per figure. `getBase().play(name)`, or `play(name, blendSeconds)` when the state of the game changes, not at each step; `getOverlay()` plays a second animation over the bones it has keys for; `setSpeed(0.0)` and `setTime(seconds)` for a pose driven by the rules; `update(step)` once per update step. `setBoneOffset(bone, degrees)`, `setBoneAim(bone, degrees)`; `setAttachment(slot, name)`, `null` for none; `setSlotVisible`, `setBoneVisible(bone, false)` for a limb with what follows it, `createSprite(slot)` for the part that leaves; `setVariant(sheet, image)` for the colors of a team; `getBoneX`, `getBoneY`, `getBoneRotation` for an emitter or a trail, a bone without slot being a marker. `setPosition`, `setScale`, `setMirrored`, `setRotation`, `setTint`, `setAlpha`, `setLayer`, then `render(commands)`, or `render(commands, x, y, scale)` with a place computed for the frame; one entry per slot shown; no allocation but `createSprite`; an unknown name is an `IllegalStateException`; runtime thread only (REQ-SKEL-001 to REQ-SKEL-007, ADR-0501)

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

## Find the members, units and ranges of a sprite sheet or a particle definition file

- Module: `graphics`, `core`
- Types: `SheetLoader`, `ParticleLoader`, `Schema`, `Parameter`, `Alternatives`
- Example: `SheetLoaderExample`, `ParticleLoaderExample`
- Since: 11.0.0

The two formats declare their parameters in schemas (ADR-0331, ADR-0338), published by `SheetLoader.getSchema()` and `ParticleLoader.getSchema()`: a sheet declares the grid in pixels, the pivot in pixels, its `animations` as a map of animation names to the object of an animation (`frames`, `frameDuration` and `frameDurations` in seconds, `loop` one of `once`, `loop`, `ping-pong`) and its `templates` as a map of names to maps of key colors to target colors; a particle file declares `rate`, `area`, `direction` in degrees, `speed` in m/s, `life` in seconds, `gravity` in m/s squared, `ground`, `size` in meters, `color`, `opacity`, `rotation` in degrees, `frames` and the choices `easing` and `blend`, with the ranges its builder checks. A `comment` stays allowed in the `animations` and the `templates` of a sheet (REQ-EDIT-002, REQ-SHEET-003, REQ-PART-004)

## Find the members of a sprite sheet or a particle definition file from the format

- Module: `graphics`, `core`
- Types: `SheetLoader`, `ParticleLoader`, `Schema`
- Example: `SheetLoaderExample`, `ParticleLoaderExample`
- Since: 11.0.0

`getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it). The `editor` registers it for `schema`, which writes `<format>.schema.json`: `SheetLoader.getSchema()` and `ParticleLoader.getSchema()` (the frames and the grid of the sheet are checked against its image) (REQ-EDIT-010, REQ-EDIT-002, ADR-0341 decision 7)

## Follow a sprite sheet file changed while the game runs (the in-game editor)

- Module: `graphics`
- Types: `SheetLoader`, `SpriteSheet`, `AnimatedSprite`, `Animator`
- Example: `SheetReloadExample`
- Since: 11.0.0

`loader.loadAnimations(sheet, key)` reads the file again and returns its animations by name, checked against the sheet, changing nothing (`IllegalArgumentException` for a frame sheet or other cells than the sheet: cell size, columns, rows, margin, spacing, pivot; `DefinitionException` for a frame outside the cells; the image of the file is not read again); `sheet.setAnimations(map)` replaces the animations of the sheet (copied; every frame a cell, else `IllegalArgumentException` and nothing changed); `animator.replace(animation)` and `animated.replace(animation)` replace the animation being played in place, keeping the state, the frame index, the time spent in the frame and the direction of a ping-pong (fewer frames: the last frame, no time spent; `IllegalStateException` before the first play; `animated` also checks the frames against the sprite and shows the new frame), no allocation; `SheetReloader` of `edit-live` does these for the sprites of a changed file (REQ-EDIT-004, `features/sprite-sheet.md`)

## Write a color as the definition files do and read it back, in a tool that shows or asks a color

- Module: `graphics`
- Types: `Argb`
- Example: *(no example: for the author of a tool; the editor uses it)*
- Since: 11.0.0

colors packed `0xAARRGGBB`; `Argb.toText(argb)` (`#RRGGBB` when opaque, else `#AARRGGBB`), `toRgbText(rgb)` (the alpha dropped), `toArgbText(argb)` (always eight digits), in upper case; `isColor(text)` then `parse(text)`, in either case, which refuses another text with an `IllegalArgumentException`; `multiply(first, second)` tints a color by another without allocation; `mix(from, to, weight)`: row "Follow a value smoothly" of `core`; a game reads the colors of its files through their schema (ADR-0483)
