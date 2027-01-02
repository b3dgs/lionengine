# Texture atlas, frame sheets and Aseprite import

Images packed into a few shared textures, at load or when the game is built, so that a renderer draws a layer of mixed sprites in one call; sheets of trimmed frames; and the sprite sheets Aseprite exports.

- State: Available
- Modules: `graphics`; the command `pack` in `editor`; its drawers in `tilemap`, `scenery`, `ui`, `inventory-ui`
- Requirements: `REQ-ATLAS-001` to `REQ-ATLAS-006`
- Decision records (the reasons, opened by number): ADR-0018, ADR-0026, ADR-0032, ADR-0055, ADR-0058, ADR-0209, ADR-0228, ADR-0237, ADR-0241, ADR-0461, ADR-0568, ADR-0641

## What it does

- Packs a list of images into pages when the game asks; every sheet, font, particle and tile map loaded afterwards uses the page, with the same pixels on the screen.
- Packs images and trimmed sprite sheets when the game is built, with the editor command `pack`, into an atlas file the game loads in one line. A game that does not use it changes nothing.
- Describes a sheet as a list of rectangles anywhere in its image, trimmed or not.
- Reads an Aseprite export (image and JSON data) as such a sheet, its tags as animations.

## Rules

Units: pixels of the images and of the textures.

### Packing

- `ImageCache.pack(keys)`, or `pack(keys, pageSize)`, decodes the listed images at once and returns an `ImageAtlas`, which holds one handle on each. Nothing is packed unless a game asks.
- While a listed image is cached, every other acquisition of its key (`load`, `loadAsync`, the sheet, font, particle and tile map loaders) shares it. So a scene packs first, then loads.
- An image already cached when it is listed stays as it is, packed or not, and is not decoded again.
- A page is at most `ImageAtlas.DEFAULT_PAGE_SIZE` (2048) pixels a side, or the size given, from `1` to `ImageAtlas.MAX_PAGE_SIZE` (16384), and is cut to its content. A renderer whose largest texture is smaller than a page draws nothing of it.
- Each image has a border of one pixel that repeats its edges, corners included: two images are `ImageAtlas.SPACING` (2) pixels apart. An image whose bordered size exceeds the page keeps its own texture (`isPacked` is `false`).
- Layout: the images by descending bordered height, then width, then the order of the list; each one in the first page with room, at the lowest top edge of the skyline, then the leftmost; a new page when none has room. The same list gives the same pages and places.
- A pack is atomic: a missing or invalid image, a key without decoder or the limit of the cache throws as `load` does and caches nothing.
- `getUsedBytes()` counts each page once, 4 bytes per pixel, borders included. A page leaves the memory with the last of its images.
- Refused, with an `IllegalArgumentException`: a `null` list, a `null` or repeated key, a page size out of range. An empty list gives an empty atlas. `get` of a key the atlas does not hold, and `has`, `get` or `isPacked` on a released atlas, are an `IllegalStateException`. `release()` twice does nothing more.
- `ImageCache.reload` of a packed image of the same size changes its pixels in the page, every image keeping its place. Another size is an `IllegalStateException`, the image unchanged.

### Atlas packed when the game is built

- The command `pack <resources> <output> <packing>...` of the editor writes the atlas file and the pages of each packing file below the output folder, over those of the last run. The same sources give the same atlas file and the same pixels; the bytes of a PNG file depend on the Java runtime, so a test that packs again compares its decoded pixels. A mistake in any of them writes nothing.
- `AtlasLoader.load(cache, key)` decodes the pages and gives an `ImageAtlas`, with the rules of `ImageCache.pack`: a scene loads the atlas first, then its sheets, fonts and images by their usual keys, and releases the atlas at its exit. The image files of what is packed are not read.
- A sheet listed in the packing file is trimmed: the visible part of each cell, with one transparent pixel around it, is moved into a smaller image. `SheetLoader` and `SheetGroup.add` with a grid give this trimmed sheet when the atlas holds the image with the same grid. It is a frame sheet: `isGrid()` is `false` and the drawing is the same, pixel by pixel. With another grid, the sheet is read from its image file.
- An image listed in `images`, or the image of a sheet that trimming does not make smaller, is packed whole. An image larger than a page is left out and the command says so: it keeps its own texture.
- To list in `images`, never in `sheets` nor `sheetFolders`: a tileset and a grid font, which refuse a frame sheet; a normal map and its image; a sheet whose pixels or rows a game reads itself.
- A game that draws a cell with `SpriteSheet.draw` or the engine drawers changes nothing. One that adds a cell to the commands itself adds `getCellOffsetX(cell)` and `getCellOffsetY(cell)`, and reads the size with an index.
- `ImageCache.load` of the image of a trimmed sheet reads its image file; `has`, `get` and `isPacked` of the atlas know the images packed whole only.
- The pages follow `ImageCache.setPixelsDropped` (`PackedAtlasExample`); those of `ImageCache.pack` keep their pixels, which no file holds.
- The pages follow `ImageCache.setSmooth` too. An image of a smooth page drawn smaller than its size shows a trace of its neighbors: do not pack the images that a view zooms out on.
- `AtlasBuilder` and `BuiltAtlas` are what the command uses, for a tool of a game.

### Drawing a packed image

- `Image.getTexture()` is the texture of the page, `getTextureX()` and `getTextureY()` the place of the image in it, `0` for an image with its own texture. The size, the pixels, the copies and the bakes are those of the image itself.
- `SpriteSheet.getCellX` and `getCellY` are in the texture: code that reads the pixels of a cell subtracts the place of the image.
- A game draws an image or a cell, packed or not, with `Image.draw` and `SpriteSheet.draw`; the engine drawers do the same.
- A normal map must have the size of its image and the same place in its texture: a packed image takes the map packed at the same place, by a second atlas of images of the same sizes in the same order. Any other is an `IllegalArgumentException`. The same holds for an index map.
- A derived image (a color variant, a modified copy) has a texture of its own, so it breaks a batch of sprites.

### Frame sheets

- `SheetFrame(x, y, width, height, offsetX, offsetY)` is a rectangle of the image and its offset in the full frame, `0` by default; `SheetFrames(frameWidth, frameHeight, frames)` is a list of at least one, each inside the frame size. The index of a cell is its place in the list.
- `SheetGroup.add(id, image, frames)` puts the pivot at the center of the frame size, or takes one. A frame outside the image is refused and the image released.
- `isGrid()` is `false`, the columns, rows, margin and spacing are `0`, `getCellWidth()` and `getCellHeight()` give the frame size; the same getters with an index, and `getCellOffsetX` and `getCellOffsetY`, give each frame. On a grid they give the cell size and `0`.
- `Sprite`, `AnimatedSprite` and `ParticleEmitter` draw the trimmed rectangle at its offset under the pivot of the full frame: the same picture as the untrimmed grid sheet, under scale, rotation and flip. An empty frame adds no command.
- `TileMap` and the grid font refuse a frame sheet with an `IllegalArgumentException`. The sheet definition file describes grids only ([`sprite-sheet.md`](sprite-sheet.md)).

## API

Module `graphics`; signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt).

| Type | Role | Example |
|---|---|---|
| `ImageCache.pack`, `ImageAtlas` | packing | `AtlasExample` |
| `AtlasLoader`, `AtlasBuilder`, `BuiltAtlas` | atlas packed when the game is built | `PackedAtlasExample` |
| `SheetFrame`, `SheetFrames`, `SheetGroup.add` | frame sheet | `FrameSheetExample` |
| `AsepriteLoader` | Aseprite export | `AsepriteExample` |

## Files and formats

The packing file, `"format": "lionengine.packing"`, `"version": 1`, is written by hand and stays out of the game package:

- `atlas`: the key of the atlas file written; its pages are beside it, `<name>-0.png` and the next numbers.
- `pageSize`: the largest side of a page, from `1` to `16384`, `2048` by default.
- `images`: the keys of the images packed whole. `sheets`: the keys of the sheet files packed trimmed. `sheetFolders`: folders of the resources whose sheet files, at any depth and in name order, are packed trimmed. At least one entry in one of them. An image in `images` is not trimmed, even when a sheet names it.

The atlas file, `"format": "lionengine.atlas"`, `"version": 1`, is written by the command, never by hand: `pages`, and `images`, each with its key, its page, its place, and for a trimmed sheet the grid it was cut from and six integers per cell (the rectangle in the image, then its offset in the cell).

### In the build of a game

- The build runs the command before it packages the resources, with the class path of the module `editor` and the launcher `com.b3dgs.lionengine.editor.EditorLauncher`, the output being a generated folder added to the resources of the game. The Android, iOS and web builds take the same folder.
- The image files that every scene reads from an atlas may be left out of the package. An image also read by its key, such as one drawn by code or a sheet loaded with another grid, stays.
- The atlas file does not exist before the first run of the command: a game started from its sources in a development tool runs the build once.
- What it is worth depends on the sheets: the memory falls with the empty borders of the cells, and the loading time with the number of files. The command prints both pixel counts; measure before adopting it.

### Aseprite

`new AsepriteLoader(resources).load(group, key)` reads the JSON data exported by Aseprite, in the hash or the array form, into a frame sheet under the key of the data file. The unknown fields are ignored.

- `meta.image` is the image, beside the data file, of the size of `meta.size`.
- `frames`, at least one, in the order of the file: `frame`, the rectangle inside `meta.size`; `spriteSourceSize`, the offset, of the size of `frame`; `sourceSize`, the same for all; `duration`, positive, in milliseconds, read as seconds; `rotated`, refused when true.
- `meta.frameTags`, optional, are the animations, by unique name, from `from` to `to`. Without `repeat`, or with `0`, `forward` and `reverse` loop, `pingpong` and `pingpong_reverse` play ping-pong. With a count, the passes are unrolled into one animation played once, at most 65535 frames.
- The pivot is the one of the first slice key of `meta.slices` that has one, `bounds` plus `pivot`; else the center of the frame.

A mistake is a `DefinitionException` with the file, the line, the path and the field. A failed load adds nothing to the group.

## Lifecycle and threads

- The game owns an atlas: it packs the images of a scene at its entry and releases the atlas at its exit, with the sheets, the fonts and the images it acquired meanwhile.
- Packing is synchronous, on the runtime thread: the loading screen is shown before the call.
- Drawing allocates nothing.

## Platforms

Arrays and collections at load time only, the same on the desktop and on Android. Every OpenGL ES device the engine targets draws a page of 2048 by 2048.

## Editor impact

The command `pack`, and the formats `lionengine.packing` and `lionengine.atlas` registered with their schemas: `validate` reads the images and sheets a packing file names, and the pages of an atlas file. The sheets the editor writes are the grid definition files; it always shows an image from its file, never from an atlas.

## Tests

- `AtlasPackerTest`, `ImageCachePackTest`: the layout, the borders, the memory, the sharing, the atomic failures, the reload.
- `AtlasDrawingTest`, `ParallaxLayerAtlasTest`, `TileMapAtlasTest`, `NineSliceRenderTest`, `InventoryPanelTest`: each drawer reads the same pixels from a page as from its own texture; the rule of the normal maps.
- `SheetFramesTest`, `FrameSheetTest`, `FrameSheetDrawingTest`: a trimmed sheet against its untrimmed one, pixel by pixel; no allocation.
- `AtlasLoaderTest`: a sheet and its color variant drawn from an atlas against the image file, pixel by pixel; the other grid, the cached image, the limit, the refusals, each mistake of the file.
- `PackCommandTest`: the files written, twice the same; the images left out; each mistake, nothing written; the exit codes; `validate` on both formats.
- `AsepriteLoaderTest`: both forms, each direction and count, each mistake with its place.
- `PackedAtlasExampleTest`: the scene with and without its atlas, and the atlas packaged against a new one.
- `AtlasExampleTest`, `FrameSheetExampleTest`, `AsepriteExampleTest`; `PackedImagesTest` of the showcase game Grim Hollow, which packs every image it loads: its menu and a frame of play counted in texture changes.

## Not done

- Packing on a loading worker, packing derived images, adding an image to an existing page.
- Rotating an image to pack it, mipmaps, compressed textures.
- Trimming a frame sheet or an Aseprite export, whose frames are trimmed by their tool.
- Converting sounds when the game is built.
- Reading the atlas files of other tools and the `.aseprite` files.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 355
-->
