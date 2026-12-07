# Feature: texture atlas (packing at load, sub-rectangles) and Aseprite sheet import

**Status: VALIDATED** (written on 2026-12-07 from rank 8 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4, and review finding P5; owner answers of 2026-12-07 to `OQ-225`: the recommended option of each of the four points; [ADR-0228](../decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md) ACCEPTED, `REQ-ATLAS-001` to `REQ-ATLAS-004` VALIDATED).

- Owner: project owner
- Roadmap phase: before Phase 6 (a phone draws a layer of mixed sprites in one call; [`../roadmap.md`](../roadmap.md))
- Affected modules: `graphics`; `tilemap`, `ui`, `inventory-ui` (their drawers, batch 1); `examples`; `showcase` in batch 4
- Requirements: `REQ-ATLAS-001` to `REQ-ATLAS-004`; keeps `REQ-SPRITE-002`, `REQ-SPRITE-017`, `REQ-SHEET-001`, `REQ-RES-004`, `REQ-RES-005`, `REQ-DEF-001`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md) and [`ADR-0055`](../decisions/0055-cache-thread-check-opt-in-limit-and-development-reload.md) (the runtime thread and the limit of the cache), [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md) (the cache, sheets and render commands), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (errors of definition files, batch 3), [`ADR-0047`](../decisions/0047-render-api-texture-pixel-data-and-shader-resource-keys.md) (textures share their pixels), [`ADR-0058`](../decisions/0058-animator-transitions-finish-and-frame-advance.md) (ping-pong as Aseprite plays it), [`ADR-0209`](../decisions/0209-lights-normal-maps-and-effects-after-a-layer.md) (normal maps), [`ADR-0215`](../decisions/0215-debug-overlay-module.md) (the draw calls of the backends); [`ADR-0228`](../decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md) (ACCEPTED); [`ADR-0237`](../decisions/0237-texture-atlas-batch-2-frame-sheet-signatures-and-details.md) (batch 2, ACCEPTED)
- Open questions involved: none open; `OQ-225` (points 1 to 4) resolved on 2026-12-07, the recommended option of each point

## Objective

Let a game draw the sprites, tiles, glyphs and particles of many images with a few textures, so that the OpenGL renderer draws a layer of mixed sprites in one call instead of one per texture change, and read the sprite sheets Aseprite exports, packed or trimmed, with their animations.

## Out of scope

Packing on a loading worker; packing derived images (color variants, modified copies) or adding images to an existing page; packing normal maps beside their images automatically; mipmaps; rotating images to pack them; reading the atlas files of other tools (TexturePacker); reading `.aseprite` files (ADR-0228 decision 8).

## Expected behavior

- **Packing** (`REQ-ATLAS-001`, ADR-0228 decisions 1, 3, 9 and 10). `ImageCache.pack(keys)` decodes the listed images at once and packs them into pages, one texture per page, returning an `ImageAtlas` that holds one handle on each image. Opt-in: nothing is packed unless the game asks. Every later acquisition of a listed key while it is cached (`load`, `loadAsync`, `SheetGroup`, `SheetLoader`, `FontLoader`, `ParticleLoader`, the tile map loaders) shares the packed image. An image already cached when the list is packed is shared as it is, packed or not, and is not decoded again.
- **Pages** (decision 3). At most `ImageAtlas.DEFAULT_PAGE_SIZE` = `2048` pixels on each side, or the size given to `pack(keys, pageSize)`, from `1` to `ImageAtlas.MAX_PAGE_SIZE` = `16384`, cut to their content. Each image is placed with a border of one pixel repeating its edge pixels (corners included), so images are `ImageAtlas.SPACING` = `2` pixels apart. An image whose bordered size exceeds the page size keeps its own texture (`isPacked` is `false`). Layout: images sorted by descending bordered height, then descending bordered width, then list order; each placed in the first page with room at the lowest top edge of the skyline, then the leftmost; a new page when none has room. Deterministic: the same images in the same order give the same pages and offsets.
- **Coordinates** (`REQ-ATLAS-002`, decision 2). `Image.getTexture()` of a packed image is its page texture; `Image.getTextureX()` and `getTextureY()` give its left and top edges in the texture (`0` for an image with its own texture). Size, pixels, copies and bakes read the image itself. `SpriteSheet.getCellX` and `getCellY` give a cell in the texture (the offset added); the engine drawers add the offset; code drawing an image from `(0, 0)` reads its rectangle from the getters; code reading the pixels of a cell subtracts it. A normal map needs the size of the image and the same offset in its texture: a packed image takes a normal map packed at the same place (a second atlas of images of the same sizes in the same order), and refuses one with its own texture (`IllegalArgumentException`).
- **Failures and memory** (decision 10). A pack is atomic: every image decoded, then every byte reserved, before anything is cached; a missing or invalid resource, a key without decoder or the limit throws as `load` does and caches nothing. `getUsedBytes()` counts each page once (4 bytes per pixel, borders and spacing included) and a packed image no bytes of its own. A page and its texture are released with the last of its images. Runtime thread only.
- **Refusals** (decision 9). `IllegalArgumentException` for a `null` list, a `null` or repeated key, or a page size outside `[1, ImageAtlas.MAX_PAGE_SIZE]`, nothing cached; `IllegalStateException` for `get` of a key the atlas does not hold (as `SheetGroup.get`), and for `has`, `get` and `isPacked` on a released atlas; an empty list gives an empty atlas. `release()` is idempotent.
- **Development reload** (decision 11). A packed image reloaded with the same size gets a new page texture (a copy of the page with the new image and its border), every image keeping its offset; another size is refused with `IllegalStateException`, the image unchanged.
- **Frame sheets** (`REQ-ATLAS-003`, decision 4, batch 2). A sprite sheet may be a list of frames: each a rectangle anywhere in the image, possibly trimmed, with its offset inside a frame size common to the sheet, the cell index being the order of the list. Sprites, animated sprites and particles draw them, the trimmed rectangle drawn at its offset under the pivot of the full frame. Tile maps and grid fonts refuse a frame sheet (`IllegalArgumentException`).
- **Aseprite import** (`REQ-ATLAS-004`, decision 5, batch 3). The JSON data Aseprite exports (hash and array forms) and its `meta.image` beside it: frames in file order, trimmed ones with their offset; durations in milliseconds read as seconds; tags as animations (`forward` and `reverse` looped, `pingpong` and `pingpong_reverse` ping-pong, a repeat count played as Aseprite plays it then stopped); the pivot of the first slice key that has one, else the frame center; a rotated frame refused; mistakes reported with the file, line and field (`DefinitionException`).

## Envisaged APIs / contracts

Batch 1 (ADR-0228 decision 9): `ImageCache.pack(List<ResourceKey>)` and `pack(List<ResourceKey>, int)`; `ImageAtlas` with `DEFAULT_PAGE_SIZE`, `MAX_PAGE_SIZE`, `SPACING`, `size()`, `has(ResourceKey)`, `get(ResourceKey)`, `isPacked(ResourceKey)`, `getPageCount()`, `release()`, `isReleased()`; `Image.getTextureX()` and `getTextureY()`. Batch 2 (ADR-0237): the records `SheetFrame(x, y, width, height, offsetX, offsetY)` and `SheetFrames(frameWidth, frameHeight, frames)`; `SheetGroup.add(id, image, frames)` and `add(id, image, frames, pivotX, pivotY)`; `SpriteSheet.isGrid()`, `getCellWidth(index)`, `getCellHeight(index)`, `getCellOffsetX(index)`, `getCellOffsetY(index)`. Batch 3 the Aseprite loader (in the shape of `SheetLoader`: a constructor on `Resources`, `load(SheetGroup, ResourceKey)`).

## Batches (order)

1. **Packing at load in the cache** (`REQ-ATLAS-001`, `REQ-ATLAS-002`). `ImageCache.pack`, `ImageAtlas`, the packer and the pages; `Image.getTextureX` and `getTextureY`; `SpriteSheet` cell positions in the texture; the offsets in `Sprite`, `ParallaxLayer`, `BitmapFont`, `TileMap`, `TileMapChunks`, the theme images of `ui` and the panels of `inventory-ui` (`AnimatedSprite` and `ParticleEmitter` draw sheet cells, already in the texture); the normal map rule; the headless example `AtlasExample` counting the texture changes of a frame. Depends on: nothing. Done on 2026-12-07.
2. **Frame sheets** (`REQ-ATLAS-003`). A sheet built from a list of frames (rectangles, trim offsets, a frame size), the per-cell size and offset getters, drawn by `Sprite`, `AnimatedSprite` and `ParticleEmitter`; `TileMap` and the grid constructor of `BitmapFont` refuse a frame sheet. Depends on: batch 1 (cells in texture coordinates). Read: this page; ADR-0228 decisions 2 and 4; ADR-0026; `SpriteSheet`, `SheetGroup`, `SheetGroupEntry`, `Sprite`, `AnimatedSprite`, `ParticleEmitter` (its `render`) and their tests; the constructor of `TileMap` and the grid constructor of `BitmapFont`. Acceptance: a frame sheet with trimmed frames draws each frame at its offset under the pivot of the full frame, with the same pixels as the untrimmed grid sheet on the recording backend; the frames of a packed frame sheet are drawn from the page; the grid users refuse it with a message; no allocation per frame. Model Opus, effort `high` (a public type change read by every drawer).
3. **Aseprite import** (`REQ-ATLAS-004`). An Aseprite loader in `graphics` reading the hash and array JSON forms into a frame sheet with its animations; the example `AsepriteExample` with a small sheet exported by Aseprite (its license recorded in a `provenance.json`). Depends on: batch 2. Read: this page; ADR-0228 decision 5; ADR-0032; ADR-0058; `SheetLoader`, `SheetDefinition`, `ParticleLoader` and their tests; `Animation`, `AnimationLoop`. Acceptance: the hash and the array exports of the same sprite give the same sheet and animations; each tag direction and a repeat count give the frames Aseprite plays; a trimmed export draws like the untrimmed one; each mistake (missing field, rotated frame, unknown direction, image missing) is reported with its line and field. Model Sonnet, effort `high`.
4. **A showcase game packs its images** (optional, `showcase`). Grim Hollow or Star Moth packs the images of its play scene at its entry; the draw calls of the OpenGL renderer read with the debug overlay before and after, written in this page; the game code that draws images from `(0, 0)` reads their offsets; the game tests pass. Depends on: batch 1. Read: this page; ADR-0228 decisions 1 to 3 and 12; the `Assets` class and the views of the game; `DebugOverlay`. Acceptance: the same frames on the recording backend before and after (the test of the game unchanged), fewer draw calls measured on the desktop. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

The game owns each atlas: it packs the images of a scene at its entry (before the loaders acquire them) and releases the atlas at its exit, with the sheets, fonts and images acquired meanwhile; each acquirer releases its own handles, and a page leaves memory with the last of its images. Runtime thread only (ADR-0018, ADR-0055). Packing is synchronous: a game shows its loading screen before calling it.

## Units and Android/DEX compatibility

Pixels of the images and of the textures. Arrays, `System.arraycopy`, `HashMap` and `ArrayList` at load time only: nothing new to verify on Android. A page of 2048 by 2048 is drawable by every OpenGL ES device the engine targets; a larger page given by a game is skipped by a renderer whose maximum is smaller (`GlTextures`).

## Dependencies

None: `graphics` already depends on `core`, `resources` and `render-api`; `tilemap`, `ui` and `inventory-ui` already depend on `graphics`.

## Tests

- Unit tests: `AtlasPackerTest` (layout, determinism, pages, sizes), `ImageCachePackTest` (offsets, borders and memory of a page, sharing with later loads and a `SheetGroup`, an image already cached, an image too large, determinism across caches, atomic failures on a missing image and on the limit, release of the pages, refusals, reload of the same and of another size, a baked variant, prepare, the normal map rule, the thread), `AtlasDrawingTest` (`Sprite` of an image and of a cell, `AnimatedSprite`, color variants packed or baked, `BitmapFont` grid and proportional, `ParallaxLayer` and `ParticleEmitter`: the same entries reading the same pixels from the page), `TileMapAtlasTest` (tiles and chunks of a packed tileset, its normal map packed at the same place, one elsewhere refused), `NineSliceRenderTest.testPacked` (`ui`), `InventoryPanelTest.testPacked` (`inventory-ui`); batch 2: `SheetFramesTest` (the records and their refusals), `FrameSheetTest` (getters, grid values at `0`, refusals of the group, the image released on a failure, the grid font), `FrameSheetDrawingTest` (the pictures of a trimmed frame sheet and of its untrimmed grid sheet compared pixel by pixel through `Sprite`, `AnimatedSprite` and `ParticleEmitter` under scales, rotations, flips and pivots, packed or not; empty frames; no allocation), `TileMapTest.testFrameSheetTileset`.
- Contract tests: none (one implementation).
- Integration tests: `AtlasExampleTest` (the example drawn through a recording backend, the texture changes counted), `FrameSheetExampleTest` (the entries and pixels of a trimmed sheet).
- Platform/performance tests: the draw calls of the OpenGL renderer on the desktop in batch 4.

## State

Specified and decided on 2026-12-07 (`OQ-225`, ADR-0228); each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1 (2026-12-07), packing at load in the cache** (ADR-0228 decisions 9 to 12 are its details). `ImageCache.pack(keys)` and `pack(keys, pageSize)` return an `ImageAtlas` (`size`, `has`, `get`, `isPacked`, `getPageCount`, `release`, `isReleased`; `DEFAULT_PAGE_SIZE` 2048, `MAX_PAGE_SIZE` 16384, `SPACING` 2). The package-private `AtlasPacker` (bottom-left skyline per page, `AtlasSkyline`) places the bordered images; `AtlasPage` draws them with their extruded border, owns the page texture, counts its bytes once and leaves with its last image; `ImagePacking` makes the pack atomic (decode, reserve, then cache). A packed `ImageEntry` reads its pixels, copies and bakes from its page. `Image.getTextureX` and `getTextureY` give the place of an image in its texture; `SpriteSheet.getCellX` and `getCellY` add it; `Sprite` (including a variant at another place), `BitmapFont` (proportional metrics), `ParallaxLayer`, `TileMap`, `TileMapChunks` (pixel reads), the theme images of `ui` and `InventoryPanel` use it; `Sprite.setNormalMap` and `TileMap.setNormalMap` refuse a normal map at another place in its texture. `reload` of a packed image of the same size replaces its page texture; another size is refused. `AtlasExample` draws eight sprites of four sheets interleaved in one layer: eight texture changes before packing, one after. Gaps: none; the draw calls on a real renderer are measured by batch 4.
- **Batch 2 (2026-12-07), frame sheets** (ADR-0237; the owner chose the recommended option of each of its four questions). `SheetFrame` and `SheetFrames` describe the frames; `SheetGroup.add` with frames makes a frame sheet (pivot at the center of the frame size by default; a frame outside the image refused, the image released). `SpriteSheet.isGrid()`; `getCellWidth()` and `getCellHeight()` give the frame size; the per-cell getters give the rectangle and offset of each frame (the cell size and `0` on a grid); columns, rows, margin and spacing are `0` on a frame sheet. `Sprite` (so `AnimatedSprite`) and `ParticleEmitter` draw the trimmed rectangle with the pivot less the offset, the same picture as the untrimmed grid sheet; an empty frame adds no entry. `TileMap` and the grid constructor of `BitmapFont` refuse a frame sheet. The sheet definition file stays grid-only: frames come from code or, in batch 3, from Aseprite. `FrameSheetExample` draws a trimmed explosion of four frames: three entries reading 1044 pixels instead of 4096. Gaps: none.

## Acceptance criteria

Per batch; batches 1 (`REQ-ATLAS-001`, `REQ-ATLAS-002`) and 2 (`REQ-ATLAS-003`) are checked here.

- [x] Requirements covered (batch 1).
- [x] API reviewed in the pull request (batch 1).
- [x] Automated tests added and passing (batch 1).
- [x] Complete Javadoc (batch 1).
- [x] Headless example `AtlasExample`, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` updated (batch 1).
- [x] No forbidden coupling (batch 1).
- [x] Android/DEX compatibility verified: nothing new (batch 1).
- [x] Batch 2: frame sheets (`REQ-ATLAS-003`): requirements covered, API reviewed in the pull request, tests added and passing, Javadoc complete, headless example `FrameSheetExample` with its `api-index.md` entry, traceability and `engine-features.md` updated, no forbidden coupling, nothing new for Android.
- [ ] Batch 3: Aseprite import with its example.
- [ ] Batch 4 (optional): a showcase game packs its images, draw calls measured.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 355
phase: 5–6
modules: `graphics`, `tilemap`, `ui`, `inventory-ui`, `examples`; optional: `showcase`
requirements: REQ-ATLAS-001 to REQ-ATLAS-004
batches: 4
done: 1 (2026-12-07, ADR-0228), 2 (2026-12-07, ADR-0237)
remaining: 3 to 4 (4, the showcase, optional); next: batch 3 (Aseprite import)
-->
