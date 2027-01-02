# Images and sprite sheets

Decoded images shared by a cache, and images cut into numbered cells grouped under ids: the source of the sprites, the animations and the tilesets.

- State: Available
- Modules: `graphics`, `graphics-imageio` (desktop), `graphics-android`, `examples`
- Requirements: `REQ-SHEET-001` to `REQ-SHEET-003`, `REQ-SPRITE-002`, `REQ-SPRITE-009`, `REQ-SPRITE-024`, `REQ-SPRITE-025`, `REQ-RES-004`, `REQ-RES-005`, `REQ-DEF-001`, `REQ-DEF-002`
- Decision records (the reasons, opened by number): ADR-0003, ADR-0005, ADR-0007, ADR-0019, ADR-0026, ADR-0032, ADR-0033, ADR-0047, ADR-0054, ADR-0055, ADR-0105, ADR-0116, ADR-0119, ADR-0120, ADR-0228, ADR-0237, ADR-0461, ADR-0499, ADR-0641

## What it does

- Decodes PNG and GIF images with the same pixels on every platform; other formats by a decoder the game registers.
- Holds each image once, whatever the number of scenes and sprites that draw it.
- Cuts an image into cells, by a grid or by a list of frames, and reads the cells, the animations and the color templates from a file.
- Groups the sheets of a scene, released together.

## Rules

### Pixels and decoders

- A `PixelBuffer` holds `0xAARRGGBB` pixels, row by row from the top-left, straight alpha. It copies what it is given and what it gives.
- An `ImageDecoder` decodes a stream into a new buffer. It does not close the stream, lets its `IOException` through, throws an `ImageDecodingException` for invalid content, and may run on several threads.
- Every decoder refuses, from the header and before the pixels are allocated, a side above 1,000,000 pixels (`PngDecoder.MAX_DIMENSION`) or more pixels than its limit, 89,478,485 by default (ADR-0054).

| Decoder | Reads | Refuses |
|---|---|---|
| `PngDecoder`, registered for `png` | every color type, 1 to 16 bits (16 reduced to the high byte, 1 to 4 scaled so that the largest value is `255`), `tRNS` (compared before the reduction); gamma and color profiles are ignored | interlaced and animated files, a wrong CRC, an unknown critical chunk, a palette index out of range |
| `GifDecoder`, registered for `gif` | the first image, in the size of the logical screen, with its transparency, interlaced or not | a file without image or color table, invalid data |
| `ImageIoDecoder` of `graphics-imageio` | the formats of the JDK readers, first image only, desktop only | what no reader recognizes |
| `BitmapFactoryDecoder` of `graphics-android` | the formats of the Android platform, first image only | what the platform does not decode |

The last two are registered by the game, by extension: `cache.setDecoder("jpg", new ImageIoDecoder())`. A lossy format is not the same bit for bit on every platform.

### The image cache

- `new ImageCache(resources, textures)`, or with a limit in bytes. An image is cached under its resource key and a discriminator: `ImageCache.DECODED` (empty) for the decoded image, another text for an image derived from it.
- `load(key)` decodes at the first call and shares after. The decoder is chosen by the extension of the key, compared exactly. `loadAsync(key, workers, inbox)` reads and decodes on a worker, and caches at the delivery on the runtime thread.
- `add(key, discriminator, pixels)` caches a copy of pixels as a derived image; the empty discriminator is refused. `acquire(key, discriminator)` shares a cached one without reading anything; `has` tells whether it is there.
- Each call returns a new `Image` handle, released by the code that asked for it. A second release does nothing. The image and its texture leave with the last handle; nothing is evicted. A released handle gives only its key and its discriminator, else an `IllegalStateException`.
- `Image.draw(commands)` and `draw(commands, x, y, width, height)` draw an image or a part of it without a sprite, packed or not.
- The cached pixels never change: `copyToBuffer()` gives a copy to modify.
- The texture is uploaded at the first frame that draws it, or by `prepare()`.
- `getUsedBytes()` counts 4 bytes per pixel. With a limit (none by default), an image that would exceed it is refused with an `IllegalStateException`, and nothing is cached.
- `reload(key)`, for the development, decodes a cached image again and gives every handle its new pixels; the derived images keep theirs, and a failure changes nothing. It is called between two frames. A sheet keeps its cells: when the size of its image changes, it is released and added again. A packed image keeps its size, else the reload is refused.
- Refused with an `IllegalStateException`: an image already cached in `add`, one that is not in `acquire`, and a call on another thread than the owner of the cache, the thread of its first operation. Errors of the content start with the key; a key without a decoder is an `ImageDecodingException`, before anything is read.
- `setPixelsDropped(true)`: the pixels of the images read from a file afterwards, pages of an atlas file included, leave the memory once the graphics card has them. They are decoded again from the file after a lost rendering context, or when the game reads them (`getPixel`, `copyToBuffer`, `bake`, the chunks of a tile map), and then stay until the next upload: read them while the game loads. `false` by default.
- The images made by code always keep their pixels: `add`, `bake`, the pages of `pack`, and a page of an atlas file once one of its images was reloaded.
- A file that cannot be read again throws the exception of `load` out of the frame; one whose size changed, an `ImageDecodingException`. The AWT backend draws from the pixels and keeps them. `getUsedBytes()` does not depend on the choice.
- `setSmooth(true)`: the textures of the images that enter the cache afterwards are smooth, for detailed art drawn under a zoom ([`platform-and-rendering.md`](platform-and-rendering.md), "Sharp and smooth textures"). `false` by default. A game with both kinds of art sets it around the loading of the detailed one; `loadAsync` takes it at the delivery. An image keeps the sampling it entered with, a reload included.

### Sheets

- `SheetGrid(cellWidth, cellHeight, columns, rows, margin, spacing)`, in pixels: the first cell at `(margin, margin)`, the cells `spacing` apart. A count given as `SheetGrid.DERIVED` (`0`) is `(imageSize - margin + spacing) / (cellSize + spacing)`. A grid without a cell, or that leaves the image, is refused.
- `SheetFrames` is the other form: a list of rectangles, trimmed or not ([`texture-atlas.md`](texture-atlas.md)). `isGrid()` tells them apart.
- Cells are numbered from `0`, row by row from the top-left. An index out of range is an `IndexOutOfBoundsException`.
- `getCellX(index)` and `getCellY(index)` are places in the texture of the image, which may be a page of an atlas. `draw(commands, cell)`, with a variant of the image or not, draws a cell without a sprite.
- The pivot is in pixels from the top-left corner of a cell, its center by default.
- A sheet from a file keeps its animations (`getAnimation(name)`) and its color templates (`getTemplate(name)`), an unknown name being an `IllegalStateException`. A sheet added in code has none.

### Groups

- A `SheetGroup` over a cache holds sheets under ids, `ResourceKey`s unique in the group. `add(id, image, grid)` loads the image; `get(id)` finds a sheet. An id already there, or absent, is an `IllegalStateException` that names it. The images belong to the group: the code that reads `getImage()` of a sheet does not release it. A failed `add` leaves nothing in the group nor in the cache.
- `acquire()` gives another handle on the group, for example to a tile map. The last release releases every image of the group.
- `createEmpty()` gives the first handle of another group, empty, over the same cache, released by its caller; neither group sees the ids of the other, nor releases its images. It is for a loader that adds several sheets in one call: it adds them to the empty group first, where a faulty image fails, then to the group it was given, which finds the images in the cache, and releases the empty one in both cases. A group has no removal of one sheet. A released handle, or another thread than the owner of the cache, is an `IllegalStateException` (ADR-0499).

### Sheets reloaded during the development

`SheetLoader.loadAnimations(sheet, key)` reads the animations of a changed file without changing anything. It refuses a sheet made of a list of frames, and a file whose cells or pivot are not those of the sheet: `Cells differ from the sheet <id>, load a new sheet`. `SpriteSheet.setAnimations(map)` then replaces them, and `AnimatedSprite.replace(animation)` goes on with the new one in place: the state, the frame, the time spent in it and the direction of a ping-pong are kept; a shorter animation puts the sprite on its last frame, one that is not a ping-pong plays forward, a finished one stays finished ([`animated-sprite.md`](animated-sprite.md)).

## API

Signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt).

| Type | Role | Example |
|---|---|---|
| `ImageCache`, `Image` | shared images | `ImageCacheExample` |
| `PixelBuffer`, `ImageDecoder`, `PngDecoder`, `GifDecoder` | pixels and decoders | `ImageDecodingExample`, `ImageFormatsExample` |
| `SheetGrid`, `SpriteSheet`, `SheetGroup` | cells and groups | `SpriteSheetExample` |
| `SheetGroup.createEmpty` | several sheets added all or none, for the author of a loader | none: the Tiled and LDtk loaders and `LevelMaps.create` use it |
| `SheetLoader`, `SheetDefinition` | the definition file, with its image or without (`read`) | `SheetLoaderExample` |

## Files and formats

`lionengine.sheet`, version `1`; the key of the file is the id of the sheet in its group.

| Member | Default | Meaning |
|---|---|---|
| `image` | required | resource key of the image |
| `cellWidth`, `cellHeight` | required | pixels, positive |
| `columns`, `rows` | from the image | positive |
| `margin`, `spacing` | `0` | pixels |
| `pivotX`, `pivotY` | the center of the cell | pixels, any number |
| `animations` | none | by name: `frames` (cell numbers, at least one), `frameDuration` (seconds, positive), `frameDurations` (optional, one per frame), `loop` (`once`, `loop` or `ping-pong`) |
| `templates` | none | by name: key colors to target colors, `#RRGGBB` (opaque) or `#AARRGGBB`; a key color once, whatever its form |

`comment` is accepted at every level, and any other member is refused. A mistake is a `DefinitionException` with the file, the line, the column and the path. The grid and the frames are checked against the image, and a failed load adds and caches nothing.

## Lifecycle and threads

- The cache and the groups run on the runtime thread. The images are released after the loop: once the thread that owned the cache has ended, the next one becomes its owner (ADR-0119).
- A lost rendering context needs nothing from the cache: the texture store keeps the pixels, or reads them again from their file when the game asked to drop them, at the first frame that draws the image.
- A decoder holds no state.

## Platforms

The same pixels on the desktop and on Android for PNG and GIF. `graphics` uses no `java.awt` nor `javax.imageio`.

## Editor impact

The schema of `lionengine.sheet` is exported and checked by the command line, a sheet has its tab in the desktop editor ([`object-editors.md`](object-editors.md)), and a sheet saved while the game runs is reloaded in place ([`in-game-editor.md`](in-game-editor.md)).

## Tests

- `ImageDecoderContract`, in the test JAR, run by every decoder; `PngDecoderTest`, `PngChunksTest`, `GifDecoderTest`, `GifLzwTest`; `PngWriter` and `GifWriter` make images in memory for the tests.
- `ImageCacheConventionTest`, `ImageCacheTest`, `ImageCachePackTest`, `ImagePixelsTest` (the pixels dropped and read again, the smooth images), `ImageDrawTest`, `PixelBufferTest`.
- `SheetGridTest`, `SheetFramesTest`, `SpriteSheetTest`, `SheetGroupTest`, `SheetDefinitionTest`, `SheetLoaderTest`, `SheetReloadTest`.
- One test per example in `examples`.
- On an Android device or emulator: `GraphicsTest` and `BitmapFactoryDecoderTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- Interlaced PNG files, animated PNG and GIF files beyond the first image.
- Dropping the pixels of images made by code, or reading them again on a loading worker.
- A live reload that changes the cells of a sheet.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 80
-->
