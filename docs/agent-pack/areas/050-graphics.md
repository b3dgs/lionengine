# Graphics

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Decode a PNG or GIF image into pixels and make a texture of it

- Module: `graphics`, `resources`, `render-api`
- Types: `PixelBuffer`, `PngDecoder`, `GifDecoder`, `ImageDecoder`, `ImageDecodingException`, `TextureStore`
- Example: `ImageDecodingExample`, `ImageFormatsExample`
- Since: 11.0.0

Games normally load through the image cache (row below). Open the key through `Resources` and close the stream; `decode` returns a new buffer owned by the caller: `0xAARRGGBB` straight alpha, row by row from the top-left; `copyPixels()` gives the array for `TextureStore.create`. `PngDecoder` reads every color type and bit depth, but neither interlaced nor animated files; `GifDecoder` the first image of a GIF file. `new PngDecoder(maxPixels)` lowers the pixel limit. Invalid content is an `ImageDecodingException`. A decoder is thread-safe

## Write a frame or an image as a PNG file

- Module: `graphics`
- Types: `PngEncoder`, `PixelBuffer`
- Example: *(the screenshot example)*
- Since: 11.0.0

`new PngEncoder().encode(pixels, output)` writes a `PixelBuffer` (for example a capture copied into one with `setPixels`) to a stream the caller opened, flushes nothing and closes nothing; RGB (color type 2) when every pixel is opaque, RGBA (6) with straight alpha otherwise, 8 bits per channel, no interlace, the filter None; an image wider or higher than `PngDecoder.MAX_DIMENSION`, or above the pixel limit (`PngDecoder.DEFAULT_MAX_PIXELS`, or `new PngEncoder(maxPixels)`), is an `IllegalArgumentException` before any byte is written; `PngDecoder` reads the file back to equal pixels; one instance may encode on several threads; the game chooses the key and opens it with `Resources.openWrite`

## Check that a captured frame looks like a reference picture, ignoring a score, allowing a small difference per color channel, and see where it differs

- Module: `graphics`
- Types: `FrameComparison`, `FrameDifference`, `PixelBuffer`, `PngDecoder`, `PngEncoder`
- Example: `FrameComparisonExample`
- Since: 11.0.0

`new FrameComparison(red, green, blue, alpha, maxShare)` (the tolerance of each channel, the share of pixels allowed to differ; all `0` without arguments), then `compare(pixels, width, height, reference, mask)` with the `int[]` of a capture, or a `PixelBuffer`, gives a `FrameDifference`: `passed()`, `reason()`, the counts, the largest difference per channel, the box of the different pixels, `getShare()`. Read the reference with `PngDecoder`; the mask has its size, a pixel of alpha `0` is not compared, `null` for none. A frame of another size does not pass. `difference(pixels, width, height, reference, mask)` draws the differences in red, for `PngEncoder`

## Decode JPEG or BMP images on desktop

- Module: `graphics-imageio` (contract in `graphics`)
- Types: `ImageIoDecoder`, `ImageDecoder`, `ImageCache.setDecoder`
- Example: `ImageFormatsExample`, `DesertRunDesktop`
- Since: 11.0.0

Register one `new ImageIoDecoder()` (or `new ImageIoDecoder(maxPixels)`) for each extension, for example `cache.setDecoder("jpg", decoder)`; the format is recognized from the content; same pixels layout, limits, errors and thread-safety as `PngDecoder`; first frame only (animated GIF); lossy results depend on the JDK; desktop only, never in an Android build; GIF stays on the built-in `GifDecoder` unless the game registers this decoder for `gif`

## Decode JPEG, BMP or WebP images on Android

- Module: `graphics-android` (contract in `graphics`)
- Types: `BitmapFactoryDecoder`, `ImageDecoder`, `ImageCache.setDecoder`
- Example: `DesertRunAndroid`
- Since: 11.0.0

Register one `new BitmapFactoryDecoder()` (or `new BitmapFactoryDecoder(maxPixels)`) for each extension, for example `cache.setDecoder("jpg", decoder)`; every format of the platform `BitmapFactory`, recognized from the content (JPEG, GIF, BMP, WebP lossy, lossless and with alpha); straight-alpha pixels decoded unpremultiplied, sRGB; GIF stays on the built-in `GifDecoder` by default; same limits (checked from the header before any pixel exists), errors and thread-safety as `PngDecoder`; the stream is read to its end; first frame only (animated GIF; an animated WebP may be refused on older versions); lossy results depend on the device; PNG stays on `PngDecoder`; Android only

## Load images once and share them between scenes, with their textures

- Module: `graphics`
- Types: `ImageCache`, `Image`, `PixelBuffer`
- Example: `ImageCacheExample`
- Since: 11.0.0

One cache for the game, created with `Resources` and the backend's `TextureStore`. `load(key)` decodes at the first acquisition and shares the pixels and the texture afterwards; every acquisition returns a new `Image` handle that its acquirer releases, normally the scene on exit, and the image leaves with the last one: `size()` shows leaks. `add(key, discriminator, pixels)` caches a modified copy. `png` and `gif` are built in, `setDecoder` for others. `getUsedBytes()` counts 4 bytes per pixel, and `new ImageCache(resources, textures, maxBytes)` sets a limit. `setPixelsDropped(true)` before loading frees the pixels of the image files once uploaded (OpenGL, Android, web): read pixels while loading only, a later read decodes the file again. `reload(key)` decodes a changed image again, for development. Its thread is the one of its first operation

## Cut an image into a grid of cells and group sheets by id

- Module: `graphics`
- Types: `SpriteSheet`, `SheetGrid`, `SheetGroup`
- Example: `SpriteSheetExample`
- Since: 11.0.0

Create a `SheetGroup` with the `ImageCache`, then `add(id, imageKey, grid)` per sheet, ids unique in the group. Cells are numbered row by row from `0` at the top-left; a `SheetGrid` gives sizes, margin and spacing in pixels, columns and rows `SheetGrid.DERIVED` from the image as in Tiled. `sheet.draw(commands, cell)` adds an entry with the rectangle of a cell and returns the buffer to set its position (`draw(commands, cell, variant)` in a color variant of the image). `acquire()` gives another user (a tile map) its own handle; the last release frees every image. For the author of a loader, `createEmpty()` gives an empty group over the same cache

## Pack images into a texture atlas so that sprites of several sheets draw in one batch

- Module: `graphics`
- Types: `ImageCache.pack`, `ImageAtlas`, `Image.draw`
- Example: `AtlasExample`
- Since: 11.0.0

Before creating the sheets, `cache.pack(keys)` with the images drawn together (`pack(keys, pageSize)`; pages of 2048 pixels by default); every later `load` of a listed key, a `SheetGroup`, a font, particle or tile map loader then shares the page, so sheets and drawing code do not change. Code that draws an image itself writes `image.draw(commands)` or `image.draw(commands, x, y, width, height)`, never `(0, 0)` of the texture. An image larger than a page, or cached before the pack, keeps its own texture (`isPacked(key)`). `release()` the atlas with the scene; the page leaves with its last image. Pack normal maps in a second atlas, the same sizes in the same order

## Pack the images and trimmed sprite sheets of a scene when the game is built, and load them from the atlas file

- Module: `graphics`, `editor` (desktop only, for the command)
- Types: `AtlasLoader`, `AtlasBuilder`, `BuiltAtlas`, `ImageAtlas`, `SheetLoader`, `SheetGroup`
- Example: `PackedAtlasExample`
- Since: 11.0.0

Write a packing file `{"format": "lionengine.packing", "version": 1, "atlas": "atlas/stage.json", "images": [...], "sheets": [...], "sheetFolders": [...]}` and run `EditorLauncher` with `pack <resources> <output> <packing>...` in the build. The scene calls `new AtlasLoader(resources).load(cache, atlasKey)` before its sheets and images, loaded by their usual keys, and releases the `ImageAtlas` at its exit. A sheet of `sheets` or `sheetFolders` comes trimmed: `Sprite`, `AnimatedSprite`, `ParticleEmitter` and `SpriteSheet.draw` draw it the same, code that adds a cell itself adds `getCellOffsetX(cell)` and `getCellOffsetY(cell)`. List in `images`, which packs whole, the tilesets, the grid fonts, the normal maps with their images and the sheets whose pixels a game reads. A tool of a game may use `AtlasBuilder`

## Draw the frames of a packed or trimmed image: rectangles anywhere in the image with their offsets in a common frame size

- Module: `graphics`
- Types: `SheetFrame`, `SheetFrames`, `SheetGroup`, `SpriteSheet`
- Example: `FrameSheetExample`
- Since: 11.0.0

`new SheetFrames(frameWidth, frameHeight, List.of(new SheetFrame(x, y, width, height, offsetX, offsetY), ...))` lists the frames in cell order (a size of `0` for an empty one), then `group.add(id, imageKey, frames[, pivotX, pivotY])`, the pivot in the full frame, its center by default. `Sprite`, `AnimatedSprite` and `ParticleEmitter` draw each rectangle at its offset, under any scale, rotation and flip. `isGrid()` is `false`; `getCellWidth(index)`, `getCellOffsetX(index)` and the like give a frame. `TileMap` and the grid constructor of `BitmapFont` refuse such a sheet. The Aseprite loader makes one, with its animations

## Load a sprite sheet exported by Aseprite, with its tags as animations

- Module: `graphics`, `core`
- Types: `AsepriteLoader`, `SheetGroup`, `SpriteSheet`, `Animation`, `DefinitionException`
- Example: `AsepriteExample`
- Since: 11.0.0

Export the sheet from Aseprite with its JSON data (hash or array form, tags and slices listed), put both files side by side in the game data, then `new AsepriteLoader(resources).load(group, dataKey)` adds a frame sheet under the key of the data file: the frames in file order, trimmed ones with their offset, `meta.image` resolved beside the data file and of the size of `meta.size`; `getAnimation(tag)` gives each tag, its frame durations in seconds, `forward` and `reverse` looped, `pingpong` and `pingpong_reverse` ping-pong, a repeat count unrolled into one animation played once; the pivot is the first slice key with a pivot (bounds plus pivot), else the frame center; a rotated frame is refused; unknown fields are ignored and every mistake is a `DefinitionException` with the file, line, path and field

## Load a sprite sheet from its definition file

- Module: `graphics`, `core`
- Types: `SheetLoader`, `SheetDefinition`, `SheetGroup`, `SpriteSheet`, `DefinitionException`
- Example: `SheetLoaderExample`
- Since: 11.0.0

A `lionengine.sheet` file, version 1: `image`, `cellWidth`, `cellHeight`, optional `columns`, `rows`, `margin`, `spacing`, `pivotX`, `pivotY` (pixels, the cell center by default), `animations` (`frames`, `frameDuration` in seconds, optional `frameDurations`, `loop` `once`, `loop` or `ping-pong`; read by `getAnimation(name)`), `templates` (key and target colors, `#RRGGBB` or `#AARRGGBB`; read as a `ColorMapping` by `getTemplate(name)`), `comment`. `load(group, key)` adds the sheet under the key of the file; a failed load changes nothing. `loader.read(key)` gives the `SheetDefinition` alone, without its image, for rules and tools that draw nothing

## Draw a sprite: an image or a sheet frame, moved, scaled and rotated about its pivot

- Module: `graphics`, `render-api`
- Types: `Sprite`, `Image`, `SpriteSheet`, `CommandBuffer`
- Example: `SpriteExample`
- Since: 11.0.0

`new Sprite(image)` shows the whole image, `new Sprite(sheet)` its cells (`setFrame(index)`). The image stays owned by its acquirer, and a released one cannot be drawn. In the update phase: `setPosition`, `setScale` (negative mirrors), `setRotation` (degrees, counter-clockwise on screen), `setPivot` (pixels from the frame top-left; the image center or the sheet pivot by default), `setLayer`, `setTint`, `setAlpha`. Each frame `render(commands)` at its position, or `render(commands, x, y)` at one computed for the frame (interpolated, or from the camera), without changing it. Logical-frame pixels, Y down; scale, then rotation, then translation about the pivot

## Draw text with a bitmap font: labels, scores and times

- Module: `graphics`, `render-api`
- Types: `BitmapFont`, `TextAlign`, `SpriteSheet`, `CommandBuffer`
- Example: `BitmapFontExample`
- Since: 11.0.0

`SheetGroup.add(id, imageKey, new SheetGrid(cellWidth, cellHeight))`, then `new BitmapFont(sheet, characters, advance)`: the character of each cell in cell order, the advance in pixels at scale 1. Once per kind of text, `TextStyle style = new TextStyle().align(TextAlign.CENTER).scale(2).tint(argb).layer(layer)` (left, 1, no tint and layer 0 by default). Each frame `font.draw(commands, text, x, y, style)`, one line, the position being the top edge and the left, center or right edge; `getWidth(text, scale)`, `getLineHeight()`. A missing character is drawn as its upper-case form, else `?`, else not drawn (`getGlyph(c)`). The text is a `CharSequence`: append numbers to a reused `StringBuilder`

## Read a proportional font from a BMFont text file: letters of their own widths, kerning

- Module: `graphics`, `core`, `resources`
- Types: `FontLoader`, `BitmapFont`, `SheetGroup`, `DefinitionException`
- Example: `ProportionalFontExample`
- Since: 11.0.0

`new FontLoader(resources).load(group, key)` reads the text form of a BMFont file (`.fnt`, written by BMFont, Hiero and Littera; at most 1 MiB, one page, the space character required) and returns a `BitmapFont` drawn as above, with the width of each letter and the kerning; its page image joins the group under the key of the font file, released with the group. The XML and binary forms, several pages and an invalid value are refused with a `DefinitionException` at their line

## Read a TrueType font (`.ttf`) while the game runs, at any size, for any characters: no baking tool, translated texts, names typed by the player

- Module: `graphics`, `core`, `resources`
- Types: `TrueTypeLoader`, `TrueTypeSettings`, `BitmapFont`, `SheetGroup`, `DefinitionException`
- Example: `TrueTypeFontExample`
- Since: 11.0.0

With the scene, `new TrueTypeLoader(resources).load(group, id, fileKey, new TrueTypeSettings(size, characters))` gives a `BitmapFont` for `draw`, `TextBox`, `UiTheme` and the others; `size` in pixels per em (1 to 512), `characters` a set (`TrueTypeSettings.LATIN`, `ASCII`, `range(first, last)`) or the texts of the game one after the other; a third argument `false` for hard edges. One `id` per file and size: load each size drawn instead of scaling the text. White glyphs: `tint` gives the color. A character the font does not have is left out (`font.has(c)`). The image is released with the group. Refused with a `DefinitionException` naming the table, nothing added: PostScript outlines (`.otf`), a collection (`.ttc`), a damaged file, no space, more glyphs than an image of 2048 by 2048 holds

## Draw a text in Arabic, Hebrew or Hindi, or mixed with one: letters joined, order from right to left; place a caret or a selection in it

- Module: `graphics`, `core`
- Types: `TrueTypeLoader`, `BitmapFont`, `TextStyle`, `TextBox`, `GlyphLine`, `TextDirection`, `BidiLevels`, `TextClusters`
- Example: `ScriptTextExample`
- Since: 11.0.0

Load a font file of the language with `new TrueTypeSettings(size, texts)`, then `font.draw`, `TextBox`, the widgets and `TextField` as for any text: nothing else to do. The direction is that of the first letter; `new TextStyle().direction(TextDirection.RIGHT_TO_LEFT)` or `box.setDirection(...)` impose one. The alignment stays the game's: `TextAlign.RIGHT` for a menu read from right to left. One file per font: a mixed text needs a file with both scripts. A font of an image is ordered, not joined. For a caret of the game: `GlyphLine line = new GlyphLine()` once, `line.layout(font, text, TextDirection.AUTO)`, `getWidth()`, `getCaretX(index)`, `getIndexAt(x)`, `select(from, to)` then `getLeft(part)` and `getRight(part)`, `draw(commands, x, y, style)`; no allocation once grown

## Put pictures inside a text: emoji, hearts, icons of the buttons of a gamepad

- Module: `graphics`
- Types: `TextPictures`, `BitmapFont`, `SpriteSheet`
- Example: `ScriptTextExample`
- Since: 11.0.0

`BitmapFont text = font.withPictures(new TextPictures(sheet, List.of(...)))`: the string `i` gives the characters the cell `i` of the sheet is drawn for, one emoji, several (the longest match wins), or a character of the private use area the game chooses (`(char) 0xE000` to `0xF8FF`) for an icon, which its strings files may hold. A picture is as wide as its cell, centered in the line, in its own colors (only the opacity of the tint applies), one stop of the caret. U+FE0F is ignored, an unknown skin tone left out. The sheet stays owned by its group

## Build a proportional font in code, from glyphs the game drew or a format of its own

- Module: `graphics`
- Types: `BitmapFontBuilder`, `FontGlyph`, `BitmapFont`, `SheetGroup`, `PixelBuffer`
- Example: *(none; `BitmapFontBuilderTest`)*
- Since: 11.0.0

`SheetGroup.add(id, discriminator, pixels, new SheetGrid(width, height))` makes a sheet on a `PixelBuffer` of the game, then `new BitmapFontBuilder(lineHeight).glyph(character, new FontGlyph(x, y, width, height, offsetX, offsetY, advance))...kerning(first, second, amount)...build(sheet)`; the space needs a glyph, each character and pair comes once

## Lay out text in a box: wrapped at spaces and line breaks, aligned, paged for a dialogue box

- Module: `graphics`
- Types: `TextBox`, `VerticalAlign`, `TextAlign`, `BitmapFont`
- Example: `TextBoxExample`
- Since: 11.0.0

`new TextBox(font, width, height, lineCapacity)` once, then `setSize`, `setAlign(TextAlign)`, `setVerticalAlign(VerticalAlign)`, `setSpacing(pixels)`, `setScale(factor)`, `setTint(argb)`, `setLayer(layer)`. `measure(text, start)`, or `draw(commands, text, start, x, y)` (the top-left corner of the box), lays the text out from `start` without copying it; then `getLineCount()`, `getTextWidth()`, `getTextHeight()` and `getEnd()` answer for that layout. Lines break after spaces and at `\n`, a word wider than the box is broken, and the lines stop at the capacity and the height: a dialogue draws its next page from `getEnd()`, the last page ending at the length of the text. Nothing is clipped

## Flash the screen on a hit, or fade to a color between scenes

- Module: `graphics`, `render-api`
- Types: `ScreenFlash`, `Easing`, `CommandBuffer`, `TextureStore`
- Example: `ScreenFlashExample`
- Since: 11.0.0

`new ScreenFlash(textures)` (one white texture, released by `close()`); `flash(rgb, seconds, peak)` (from the peak to nothing) and `fade(rgb, seconds, fromOpacity, toOpacity)` (out to a color `0` to `1`, in `1` to `0`; the end value is kept), both linear, or `start(rgb, seconds, fromOpacity, toOpacity, easing)` with a monotone `Easing`; `update(unscaledSeconds)` each frame; `render(commands, width, height, layer)` adds one entry over the frame, nothing at opacity `0`; `isActive()`, `getOpacity()`, `clear()`; runtime thread only

## Draw particles: sparks, smoke, dust, rain, fire

- Module: `graphics`, `core`, `render-api`
- Types: `ParticleEmitter`, `ParticleDefinitionBuilder`, `ParticleDefinition`, `ParticleRange`, `ParticleArea`, `ParticleFrames`, `ParticleContact`, `ParticleLoader`
- Example: `ParticleExample`, `ParticleLoaderExample`, `ParticleGroundExample`, `ParticleWindExample`
- Since: 11.0.0

A definition: `new ParticleDefinitionBuilder().rate(20.0).area(ParticleArea.RECTANGLE, w, h).direction(90.0, 30.0).speed(new ParticleRange(1.0, 3.0)).life(ParticleRange.of(2.0)).gravity(0.0, -9.8).drag(0.5).size(start, end).color(startRgb, endRgb).opacity(1.0, 0.0).easing(Easing.SMOOTHSTEP).blend(BlendMode.ADDITIVE).build()` (meters, seconds, degrees, Y up), or a file `new ParticleLoader(resources).load(key)` of format `lionengine.particles`, version 1, its members optional and named like the builder methods. `new ParticleEmitter(definition, capacity, random, textures)` draws squares, `(..., sheet)` the cells of a sheet. `setPosition(x, y)`, `setLayer`, `start()`, `stop()`, `burst(n[, width, height])`, `setRateScale(scale)`, `setTint(argb)`, `setWind(x, y)` (m/s, brought by the drag), `setVelocity(x, y)` added to the next particles, `setDefinition(newDefinition)` while it runs. `setGround(y)`, or `setGround(low, high)` for a floor with a depth, with `.ground(ParticleContact.STAY, bounces, restitution, friction)`; after `update`, `getLandingCount()`, `getLandingX(i)`, `getLandingY(i)`, `getLandingSize(i)` give the landings, for a splash or a sound. `.aligned(true)` turns an image the way its particle goes. `update(stepSeconds)` in each step; `render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha)` each frame. A full pool drops particles (`getDropped()`). `close()` it

## Play an effect of several emitters with one call: an explosion with its flash, its sparks and its smoke

- Module: `graphics`
- Types: `ParticleEffect`, `ParticleEffectLoader`, `ParticleEffectDefinition`, `ParticleEffectPart`, `ParticleEffectTiming`, `ParticleEmitter`
- Example: `ParticleEffectExample`
- Since: 11.0.0

A `lionengine.particle-effect` file, version 1: `parts`, each with `particles` (the key of a `lionengine.particles` file), `sheet`, `capacity` (64, over every play), `burst`, `delay` and `duration` in seconds or `endless`, `offset` `[x, y]` in meters, `layer`. `new ParticleEffectLoader(resources).load(key)`, then `new ParticleEffect(definition, plays, random, textures)` (`plays` at once at most; a function from the id of a sheet to its `SpriteSheet` before `textures` when a part names one: load those of `definition.getSheets()`). `play(x, y)` in meters at each explosion, its handle kept only to `move(play, x, y)` or `stop(play)` it, `ParticleEffect.NO_PLAY` when every play is taken. Each step `update(seconds)`, each frame `render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha)`; `getEmitter(part)` for a ground, a wind or a tint; `close()` with the scene

## Make a rain, debris or drops land on the tiles and the slopes of a level, and hide behind a floor to show again under it

- Module: `graphics`
- Types: `ParticleFloor`, `ParticleEmitter`, `ParticleRange`
- Example: `ParticleFloorExample`
- Since: 11.0.0

`emitter.setFloor((x, fromY, toY) -> ...)`, beside `setGround`: return the highest floor of the level in `[toY, fromY]` at `x`, in meters, or `ParticleEmitter.NO_GROUND`; it is asked for each particle that goes down, so allocate nothing in it. The contact of the definition applies as on the ground. With `setFloorGap(new ParticleRange(min, max))`, in meters, the particle lands there (`getLandingCount()`, `getLandingX(i)`...: a splash), goes on hidden for a way drawn from the range, then is shown again: a rain behind the platforms. A `Precipitation` also fills the view under the floors

## Draw particles by the game's own picture: streaks of whole pixels, a cell chosen by velocity or size

- Module: `graphics`, `render-api`
- Types: `ParticlePainter`, `ParticleEmitter`, `ParticleValues`, `CommandBuffer`
- Example: `ParticleFloorExample`
- Since: 11.0.0

`emitter.render(commands, scale, offsetX, offsetY, factor, (buffer, emitter, index, x, y) -> ...)` calls the painter for each particle not hidden, the oldest first, with its interpolated center in pixels of the frame; the painter adds its entries to `buffer` and sets their layer, tint, blend mode and opacity itself, those of the emitter are not applied; `emitter.getParticles()`, a `ParticleValues`, always the same object, gives by index: `getVelocityX`, `getVelocityY` (m/s, Y up), `getSize` (the start size drawn at birth, in meters), `getShare` (age by life, in `[0, 1)`), `getWay` (meters since it was shown again under a floor, infinite if never hidden: `Math.min(1.0, way / fade)` for an opacity). Create the painter once, no allocation in it

## Keep the emitters of the effects of a scene together: one by particle file, thrown by index, updated, drawn and closed at once

- Module: `graphics`, `resources`, `render-api`
- Types: `ParticleBank`, `ParticleEmitter`
- Example: `ParticleBankExample`
- Since: 11.0.0

`new ParticleBank(resources, textures)` (or `new ParticleBank(resources)` when all are drawn from sheets), then `add(file, capacity, random, layer)` or `add(file, capacity, random, layer, sheet)` for each: its index is its rank, the order of the updates and of the drawing; `burst(index, count, x, y)` when something happens; `owed = emit(index, owed + rate * seconds, x, y)` for what emits all the time, one `owed` by thing, the fraction returned; `update(seconds)`, `render(commands, scale, offsetX, offsetY, factor)`, `clear()`, `getCount()`, `getDropped()`, `close()` with the scene; `get(index)` for a ground, a floor, a wind, a tint; never update or close an emitter of the bank yourself

## Share one image between many sprites and users, and draw a modified copy

- Module: `graphics`
- Types: `Sprite`, `Image`, `ImageCache`, `PixelBuffer`
- Example: `SpriteSharingExample`
- Since: 11.0.0

Any number of sprites over one handle, and the sprites of every user that loads the same key (a cache hit, a handle of its own), draw one texture decoded once; each user releases its own handle, normally on exit, and its sprites then refuse to draw (`IllegalStateException`) even while another user keeps the image; the texture leaves with the last handle; for modified pixels, `copyToBuffer()`, change the copy, `ImageCache.add(key, discriminator, copy)` and draw it with its own sprites: the cached image never changes; after `reload(key)` every sprite draws the new texture

## Tint, fade, flash or gray a sprite with a color transform

- Module: `graphics`, `render-api`
- Types: `ColorTransform`, `ColorMatrix`, `ImageCache`, `Sprite`
- Example: `ColorTransformExample`
- Since: 11.0.0

Build a `ColorTransform` from `ColorTransform.NONE`: `withMapping(ColorMapping)` (next row), `withGrading(ColorMatrix)` (4 by 5 matrix, `ColorMatrix.saturation(0.0)` for gray), `withMask(rgb, amount)` (silhouette fill, alpha kept: a hit flash), `withTint(argb)`, `withAlpha(alpha)`; applied in that order. Tint and alpha are per frame: `sprite.setTint`, `sprite.setAlpha`, no allocation. Mapping, grading and mask are baked once: `cache.bake(image, transform.getBakedPart())` returns a shared cached variant to draw and release like any image, then set the tint and the alpha of `transform.getFramePart()` on the sprite; `cache.bake(image, transform)` puts the tint and the alpha in the pixels too; `new Sprite(sheet, variant)` draws the frames of a sheet from a variant; a sprite never bakes

## Draw color variants of one sprite, such as team colors, from the templates of its sheet

- Module: `graphics`
- Types: `ColorMapping`, `SpriteSheet`, `ColorTransform`, `ImageCache`, `Sprite`
- Example: `TeamColorExample`
- Since: 11.0.0

The `templates` of a sheet definition map exact key colors to target colors (`#RRGGBB` is opaque; the four channels must match, alpha included); `sheet.getTemplateNames()` in the order of the file, `sheet.getTemplate(name)` (`IllegalStateException` if absent) gives a `ColorMapping`, or build one in code from `ColorMapping.NONE.with(key, target)`; `cache.bake(sheet.getImage(), ColorTransform.NONE.withMapping(mapping))` returns a variant computed once and shared by every code baking the same mapping, whatever the template name; draw it with `new Sprite(sheet, variant)` and release it like any image; the mapping applies first, once per pixel from the source colors (a swap works), then grading, mask, tint and alpha; a sprite never bakes

## Load in the background behind a loading screen

- Module: `core`, `graphics`
- Types: `AsyncHandle`, `AsyncState`, `LoadGroup`, `AsyncLoading`, `AsyncWork`, `AsyncCompletion`, `AsyncDiscard`, `WorkerPool`, `Inbox`, `ImageCache`
- Example: `LoadingScreenExample`
- Since: 11.0.0

In the `enter` of a loading scene, `cache.loadAsync(key, workers, inbox)` with the worker pool of the platform and the inbox of the loop, then `group.add(handle)`; each update read `group.getState()`: `READY` hands the values over (`get()`), owned and released by the requester; `FAILED` gives `getFailure()`; draw `getProgress()` in `[0, 1]`; `cancel()` caches nothing. For a request of your own: `AsyncLoading.submit(workers, inbox, work, completion)`, the work only reading and decoding, with an `AsyncDiscard` as fifth argument when the result holds an open file or a native object

## Define the animations of a sprite in code or in its sheet definition

- Module: `graphics`
- Types: `Animation`, `AnimationLoop`, `SpriteSheet`, `SheetLoader`
- Example: `AnimationDefinitionExample`
- Since: 11.0.0

`new Animation(frames, frameDuration, loop)` or `new Animation(frames, frameDurations, loop)`: frames are cell indices of a sheet (at least one, zero or positive, may repeat), durations in seconds (positive, finite), `AnimationLoop.ONCE`, `LOOP` or `PING_PONG`; invalid values are an `IllegalArgumentException`; arrays copied, value equality. From a definition: `sheet.getAnimationNames()` in the order of the file, `sheet.getAnimation(name)` (`IllegalStateException` if absent), frames already checked against the cells, `frameDurations` overriding `frameDuration`; an animation only describes, playing it comes with the animator; a drawing driven by the time of a rule needs no animator: `animation.getDuration()`, `getFrameAt(seconds)` and `getFrameAtProgress(progress)` give the cell to show, without state

## Play an animation from the update step: play, pause, resume, stop

- Module: `graphics`
- Types: `Animator`, `AnimatorState`, `Animation`
- Example: `AnimatorExample`
- Since: 11.0.0

`new Animator()` is stopped without animation; `play(animation)` starts from the first frame in every state (call it when the game's own state changes, not at every step), `stop()` returns to the first frame in every state, `pause()` only while playing, `resume()` only while paused (`IllegalStateException` otherwise, nothing changed); call `update(stepSeconds)` once per update step with the constant step (zero or positive, finite): the time left over by a frame carries into the next, several frames may pass in one step; `loop` restarts, `ping-pong` turns back (end frames once per turn), `once` ends `FINISHED` on its last frame after its duration; the render phase reads `getFrame()`, the cell to draw; reading never changes it, nothing allocated; runtime thread only

## Display and animate a sprite in the game loop

- Module: `graphics`, `runtime`
- Types: `AnimatedSprite`, `Sprite`, `Animation`, `Animator`, `SpriteSheet`
- Example: `AnimatedSpriteExample`
- Since: 11.0.0

`new AnimatedSprite(sheet)` (or `new AnimatedSprite(new Sprite(sheet, variant))` for a color variant); `play(animation)` checks every frame against the cells of the sprite (`IllegalArgumentException`), then plays from the first frame; `pause`, `resume`, `stop` as the animator; in the update step move `getSprite()` and call `update(stepSeconds)` with the constant step: the frame follows the animation; in the render phase `render(commands, x, y)` at the position interpolated with the loop's `alpha`: rendering only reads, the animation advances with the steps alone; the image stays owned by its acquirer; nothing allocated; runtime thread only

## Make the animation of an object follow its state (idle, run, jump, an attack back to idle)

- Module: `graphics`, `core`
- Types: `AnimationStates`, `AnimationStatesBuilder`, `StateMachine`, `StateTrack`, `Animator`, `AnimatedSprite`
- Example: `AnimationStatesExample`
- Since: 11.0.0

One definition per kind of object, immutable, shared: `new AnimationStatesBuilder<>(Mode.class)`, `animation(state, animation)`, or `animation(state, animation, next)` for an attack that returns to `next` (the animation `ONCE`), `build()`. Each step call the `update` of the machine, then `states.update(machine, track, animator)` (or an `AnimatedSprite`), then the `update` of the animator; also once after the `start` of the machine. The state entered plays its animation from its first frame; a finished `ONCE` animation requests its next state unless a request is pending, and the machine must allow that change. A state without an animation leaves the animator as it is

## Draw a figure made of parts that move by their joints (cutout animation): a fighter, a robot, a boss, with animations by keys, blends, gear, aimed bones and limbs that come off

- Module: `graphics` (package `graphics.skeleton`), `core`
- Types: `Skeleton`, `SkeletonDefinition`, `SkeletonDefinitionBuilder`, `SkeletonBone`, `SkeletonSlot`, `SkeletonPicture`, `SkeletonAnimation`, `SkeletonAnimationBuilder`, `SkeletonTurn`, `SkeletonPlayer`, `SkeletonLoader`, `SheetLoader`
- Example: `SkeletonExample`
- Since: 11.0.0

One definition per kind of figure: `new SkeletonLoader(resources).load(key)`, a `lionengine.skeleton` file (`sheet`, `bones` {`name`, `parent`, `x`, `y`, `rotation`}, a parent before its children, `slots` {`name`, `bone`, `attachments`, `empty`} from the back, `animations` {`duration`, `loop`, `bones`}, a key {`time`, `rotation`, `x`, `y`, `scaleX`, `scaleY`, `easing`, `turn`} added to the bone at rest), or `new SkeletonDefinitionBuilder()`; pixels of the art, Y down, degrees counter-clockwise on the screen. Load the sheets of `definition.getSheets()` into a `SheetGroup`, then one `new Skeleton(definition, sheets)` per figure. `getBase().play(name[, blendSeconds])` when the state of the game changes, not at each step; `getOverlay()` plays a second animation over the bones it has keys for; `update(step)`. `setBoneOffset(bone, degrees)`, `setBoneAim(bone, degrees)`, `setAttachment(slot, name)`, `setSlotVisible`, `setBoneVisible`, `createSprite(slot)` for a part that leaves, `setVariant(sheet, image)`; `getBoneX`, `getBoneY`, `getBoneRotation` for an emitter. Then the setters of a sprite, `setMirrored`, and `render(commands)` or `render(commands, x, y, scale)`

## Give a sprite a normal map, so that a light lights it by the direction it faces

- Module: `graphics`, `render-api`
- Types: `Sprite`, `AnimatedSprite`, `Image`, `CommandBuffer`
- Example: `LightsExample`
- Since: 11.0.0

Load or add the normal map as any image (`ImageCache.load`, `ImageCache.add`; the engine imposes no file name), of the size of the image the frames are drawn from, then `sprite.setNormalMap(image)` (`animated.getSprite().setNormalMap(image)` for an animated sprite): every entry of the sprite carries it and the cells of the normals are those of the colors; `getNormalMap()` reads it, `null` clears it, none by default; an image of another size is an `IllegalArgumentException` and a released one an `IllegalStateException`, nothing changed; the sprite releases nothing, and once the normal map is released `render` adds nothing and throws an `IllegalStateException`; a lighting stage of the buffer (`lighting`, `light`) is what the normal map is for, see the lights rows of the display part; no allocation

## Describe the colors of each line of the screen for an image of a few colors: read a raster palette, write a line program, resolve it

- Module: `graphics`
- Types: `RasterPalette`, `RasterPaletteLoader`, `LineProgram`, `LinePalette`
- Example: `RasterEffectsExample`
- Since: 11.0.0

`new RasterPaletteLoader(resources).load(key)` reads a PNG file at most 255 pixels wide, every pixel opaque: its first row the source colors as they appear in the art, all different, each next row the colors that replace them (`RasterPalette.of(pixels)` in code). `new LinePalette(textures, palette, lines)`, closed by its creator. Each frame: `program.clear()`, then segments in frame lines, `0` at the top (world lines after `setCameraY(cameraY)`): `bands(startLine, bandHeight, firstRow, rowCount)` for a gradient, `split(line, row)` for everything below a line, `none(fromLine, toLine)`, `fill`, `set`; a later segment overrides an earlier one, and row `0` keeps the source colors. Then `linePalette.resolve(program)`. A sprite or a tile map draws with it through `setRaster` (next row)

## Draw a sprite with a palette per line of the screen: a gradient, colors that change under a water line, without another image

- Module: `graphics`, `render-api`
- Types: `ImageCache`, `IndexMap`, `LinePalette`, `Sprite`, `AnimatedSprite`
- Example: `RasterEffectsExample`
- Since: 11.0.0

Once: a `RasterPalette` and a `LinePalette` as in the row above, `IndexMap map = cache.bakeIndexMap(image, palette)`, then `sprite.setRaster(map, colors)` (`animated.getSprite().setRaster` for an animated one; `(null, null)` clears it). Each frame, before the present, write the `LineProgram` and `colors.resolve(program)`: the sprite is drawn with the colors of each line of the screen, at any position, mirrored or scaled. The index map must be the one of the image of the sprite, for as many colors as the line palette. The sprite releases nothing: `map.release()` and `colors.close()` when the scene ends. A frame may show several line palettes, one per drawer

## Find the members, units and ranges of a sprite sheet or a particle definition file

- Module: `graphics`, `core`
- Types: `SheetLoader`, `ParticleLoader`, `Schema`, `Parameter`, `Alternatives`
- Example: `SheetLoaderExample`, `ParticleLoaderExample`
- Since: 11.0.0

The two formats declare their parameters in schemas, published by `SheetLoader.getSchema()` and `ParticleLoader.getSchema()`: a sheet declares the grid in pixels, the pivot in pixels, its `animations` as a map of animation names to the object of an animation (`frames`, `frameDuration` and `frameDurations` in seconds, `loop` one of `once`, `loop`, `ping-pong`) and its `templates` as a map of names to maps of key colors to target colors; a particle file declares `rate`, `area`, `direction` in degrees, `speed` in m/s, `life` in seconds, `gravity` in m/s squared, `ground`, `size` in meters, `color`, `opacity`, `rotation` in degrees, `frames` and the choices `easing` and `blend`, with the ranges its builder checks. A `comment` stays allowed in the `animations` and the `templates` of a sheet

## Find the members of a sprite sheet or a particle definition file from the format

- Module: `graphics`, `core`
- Types: `SheetLoader`, `ParticleLoader`, `Schema`
- Example: `SheetLoaderExample`, `ParticleLoaderExample`
- Since: 11.0.0

`getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it). The `editor` registers it for `schema`, which writes `<format>.schema.json`: `SheetLoader.getSchema()` and `ParticleLoader.getSchema()` (the frames and the grid of the sheet are checked against its image)

## Follow a sprite sheet file changed while the game runs (the in-game editor)

- Module: `graphics`
- Types: `SheetLoader`, `SpriteSheet`, `AnimatedSprite`, `Animator`
- Example: `SheetReloadExample`
- Since: 11.0.0

For a tool; `SheetReloader` of `edit-live` does this for the sprites of a changed file. `loader.loadAnimations(sheet, key)` reads the file again and returns its animations, checked against the sheet, changing nothing (`IllegalArgumentException` for other cells; the image is not read again); `sheet.setAnimations(map)` replaces those of the sheet; `animator.replace(animation)` and `animated.replace(animation)` replace the one being played, keeping its frame, its time and its direction

## Write a color as the definition files do and read it back, in a tool that shows or asks a color

- Module: `graphics`
- Types: `Argb`
- Example: *(no example: for the author of a tool; the editor uses it)*
- Since: 11.0.0

colors packed `0xAARRGGBB`; `Argb.toText(argb)` (`#RRGGBB` when opaque, else `#AARRGGBB`), `toRgbText(rgb)` (the alpha dropped), `toArgbText(argb)` (always eight digits), in upper case; `isColor(text)` then `parse(text)`, in either case, which refuses another text with an `IllegalArgumentException`; `multiply(first, second)` tints a color by another without allocation; `mix(from, to, weight)`: row "Follow a value smoothly" of `core`; a game reads the colors of its files through their schema
