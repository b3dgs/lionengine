# Texture atlas, frame sheets and Aseprite import

Images packed at load into a few shared textures, so that a renderer draws a layer of mixed sprites in one call; sheets of trimmed frames; and the sprite sheets Aseprite exports.

- State: Available
- Modules: `graphics`; its drawers in `tilemap`, `scenery`, `ui`, `inventory-ui`
- Requirements: `REQ-ATLAS-001` to `REQ-ATLAS-004`
- Decision records (the reasons, opened by number): ADR-0018, ADR-0026, ADR-0032, ADR-0055, ADR-0058, ADR-0209, ADR-0228, ADR-0237, ADR-0241, ADR-0461

## What it does

- Packs a list of images into pages when the game asks; every sheet, font, particle and tile map loaded afterwards uses the page, with the same pixels on the screen.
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
| `SheetFrame`, `SheetFrames`, `SheetGroup.add` | frame sheet | `FrameSheetExample` |
| `AsepriteLoader` | Aseprite export | `AsepriteExample` |

## Files and formats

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

None: an atlas is made by code and an Aseprite file by Aseprite. The sheets the editor writes are the grid definition files.

## Tests

- `AtlasPackerTest`, `ImageCachePackTest`: the layout, the borders, the memory, the sharing, the atomic failures, the reload.
- `AtlasDrawingTest`, `ParallaxLayerAtlasTest`, `TileMapAtlasTest`, `NineSliceRenderTest`, `InventoryPanelTest`: each drawer reads the same pixels from a page as from its own texture; the rule of the normal maps.
- `SheetFramesTest`, `FrameSheetTest`, `FrameSheetDrawingTest`: a trimmed sheet against its untrimmed one, pixel by pixel; no allocation.
- `AsepriteLoaderTest`: both forms, each direction and count, each mistake with its place.
- `AtlasExampleTest`, `FrameSheetExampleTest`, `AsepriteExampleTest`; `PackedImagesTest` of the showcase game Grim Hollow, which packs every image it loads: its menu and a frame of play counted in texture changes.

## Not done

- Packing on a loading worker, packing derived images, adding an image to an existing page.
- Rotating an image to pack it, mipmaps.
- Reading the atlas files of other tools and the `.aseprite` files.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 355
-->
