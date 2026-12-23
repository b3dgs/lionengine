# Feature: tile map

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 3, see `roadmap.md`
- Affected modules: `tilemap`, `graphics` (sprite sheet), `render-api`, `resources`, `physics`, `core` (JSON reader), `test-support`, `examples`
- Requirements: `REQ-MAP-001` to `REQ-MAP-011`, `REQ-DEF-001`, `REQ-DEF-002`
- Applicable ADRs: [`ADR-0009`](../decisions/0009-tile-map-contracts-in-tilemap.md), [`ADR-0013`](../decisions/0013-world-coordinates-and-angles.md), [`ADR-0021`](../decisions/0021-scene-world-viewport-and-object-model.md), [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md), [`ADR-0028`](../decisions/0028-tile-map-collision-json-definitions-and-storage.md), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md), [`ADR-0034`](../decisions/0034-camera-and-ecs-defaults-noise-clamp-slots-capacities-events-shapes.md), [`ADR-0086`](../decisions/0086-tile-map-grid-tileset-handle-and-close.md), [`ADR-0087`](../decisions/0087-tile-map-viewport-rendering.md), [`ADR-0088`](../decisions/0088-tile-map-loader-contract-and-tiled-json-loader.md), [`ADR-0089`](../decisions/0089-tile-map-auto-tiling-destroy-and-tile-changed-listener.md), [`ADR-0090`](../decisions/0090-tile-map-collision-shape-query-and-placement.md)
- Open questions involved: none

## Objective

Single-layer tile maps built on the sprite sheet: manual editing, loading from a resource, viewport rendering, destroyable tiles with neighbor updates, and tile collision for the standard traits.

## Out of scope

Several layers in one grid (one tile map per layer instead, batch 9); flipped, rotated and animated tiles, slopes and LDtk levels ([`tile-map-extensions.md`](tile-map-extensions.md), ADR-0229); chunked storage (only after a benchmark shows a need, ADR-0028; the cached chunks of the rendering are batch 8); the camera (the caller passes a pixel rectangle).

## Expected behavior

- Grid of `width × height` cells stored as a flat row-major `int[]`; each cell is empty or a tileset cell index. Tile coordinates are `int`, origin at the bottom-left, Y up. `set`, `get`, `clear` check bounds and throw `IndexOutOfBoundsException` outside the map.
- The tileset is a sprite sheet referenced by its string id (for Tiled, the resource key of the `.tsj` file, or of the map for an embedded tileset); the map holds a reference count on the sheet group and releases it at `close`; the scene that loaded the map closes it.
- Loading through `resources` by a loader of the format (`TiledMapLoader`; no common loader type, ADR-0462); missing data raises the resource exception, invalid data the definition exception. The Tiled JSON loader accepts orthogonal, finite maps with one tile layer and one or more tilesets, embedded or `.tsj`, each layer using one of them ([`tile-map-extensions.md`](tile-map-extensions.md) batch 10), layer data as a JSON array or base64 (uncompressed, zlib or gzip), and flips Tiled's top-down rows. It rejects flip and rotation flags (read since [`tile-map-extensions.md`](tile-map-extensions.md) batch 1, ADR-0231, bit 28 excepted), infinite maps, other orientations and several tile layers (read by `loadLayers` since batch 9, ADR-0182); it ignores image and group layers, and `load` the object layers too (read by `loadLayers`).
- Tile collision property: `empty`, `solid`, `one-way` (batch 6) or `slope` ([`tile-map-extensions.md`](tile-map-extensions.md)), from the Tiled tile property `collision` (or given in code); the map implements `TileShapes` of `physics` (which solid, one-way, sloped and sided tiles overlap a box, ADR-0463) with a world placement: origin and tile size in meters, default 1 m per tile.
- Rendering takes a viewport rectangle in pixels of the logical frame and emits `render-api` commands only for the intersecting tiles plus a margin (default one tile, configurable); it never mutates the map; cost independent of the map size.
- Auto-tiling rules come from a `lionengine.autotile` file named by the Tiled tileset property `autotile` (or are given in code): an ordered list of `neighbors`, `care` and `tile`, bit 0 north then clockwise, a cell outside the map counting as not empty (ADR-0032). A Tiled tileset without that property gets the terrain rules of its wang set instead, the first or the one named by its property `autotile.wangset` ([`tile-map-extensions.md`](tile-map-extensions.md) batch 12, ADR-0319, REQ-MAP-019).
- Destroying a tile clears it and re-evaluates its non-empty neighbors among the 8: the first rule with `(mask & care) == (neighbors & care)` gives the new tile, otherwise the tile is unchanged; every change (set, clear, destroy, neighbor update) updates collision at once and notifies the synchronous tile-changed listeners with cell, old and new tile.

## Envisaged APIs / contracts

Responsibilities in [`../architecture/contracts.md`](../architecture/contracts.md) (Tile map); canonical type names in [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md); signatures written by the batch: tile map, tileset reference, Tiled loader, auto-tiling rule set, tile-changed listener, collision shape query implementation.

## Batches (order)

1. Grid, `set`/`get`/`clear`, tileset reference and release (`REQ-MAP-001`, `REQ-MAP-003`).
2. Viewport rendering (`REQ-MAP-005`).
3. Loader contract with an in-memory format, then the Tiled JSON loader (`REQ-MAP-004`).
4. Auto-tiling rules and destruction, tile-changed listener (`REQ-MAP-006`, `REQ-MAP-007`, `REQ-MAP-002`).
5. Tile collision through the `physics` shape query (`REQ-MAP-008`).
6. One-way platform tiles, found by a platform query and landed on by the push-out of the standard traits (`REQ-MAP-009`, ADR-0132), added at the owner's request for the platform game of the showcase.
7. Object layers of Tiled maps read with the tile layer (`REQ-MAP-010`, ADR-0136), added at the owner's request of 2026-12-01 for the platform game of the showcase.
8. Cached chunks, an opt-in rendering with one command per chunk (`REQ-MAP-005`, [ADR-0158](../decisions/0158-cached-tile-map-chunks-baked-into-textures.md)), from the owner's answers to `OQ-197` of 2026-12-02.
9. Several tile layers of a Tiled map, read as one tile map per layer (`REQ-MAP-011`, [ADR-0182](../decisions/0182-several-tile-layers-of-a-tiled-map.md)), added at the owner's request of 2026-12-05 for the hack and slash of the showcase.

## State (2026-12-05)

Batches 1 to 9 are done.

Batch 1 (2026-11-28), the grid, `set`, `get` and `clear`, the tileset reference and its release, with the example `TileMapExample` and its API-index row. The signatures and details this page leaves to the batch follow [ADR-0086](../decisions/0086-tile-map-grid-tileset-handle-and-close.md) (owner answers and delegation of the batch):

- `TileMap`, a final class: `new TileMap(SheetGroup group, ResourceKey tileset, int width, int height)`; `null` arguments, sizes below `1` and more than `Integer.MAX_VALUE` cells are refused with `IllegalArgumentException`, a tileset not in the group with `IllegalStateException`, and a refused construction holds no handle. The tile size is the cell size of the sheet (`getTileWidth()`, `getTileHeight()`); there is no tile size parameter.
- Cells: `TileMap.EMPTY` is `-1`, tiles are the sheet cell indices from `0`, a new map is empty. `get`, `isEmpty`, `set` and `clear` take `(tx, ty)` from the bottom-left cell, Y up, throw `IndexOutOfBoundsException` outside the map and allocate nothing; `set` accepts `EMPTY` or a tile below `Tileset.getTileCount()` and refuses any other value with `IllegalArgumentException`, the coordinates checked first; a refused call changes nothing. One `int[]`, the cell `(tx, ty)` at `ty * width + tx`, read by the module through the package-private `getCells()`.
- `Tileset`, a final class created and owned by its map: `getId()`, `getSheet()`, `getTileCount()`; the auto-tiling rules (batch 4) and the per-tile collision property (batch 5) were added to it.
- Ownership: the map acquires its own handle on the sheet group after every check and releases it in `close()`, so the tileset image stays cached until the last of the scene and the map releases. `close()` is idempotent; once closed, every call of the map and its tileset but `close()` and `isClosed()` throws `IllegalStateException`; not `AutoCloseable`. Runtime thread only, documented; the constructor and `close()` are checked through the group (ADR-0055).
- Tests: `TileMapTest` (bounds at each edge, empty cells, the row-major layout from the bottom-left, invalid tiles and sizes, the handle released at close, close twice, use after close, other thread), `TileMapAllocationTest` (no allocation in `set`, `get`, `isEmpty` and `clear`, 1 KiB tolerance), `TileMapExampleTest`; device test `TileMapTest` on API 21.

Batch 2 (2026-11-28), viewport rendering, with the example `TileMapRenderExample` and its API-index row. The details this page leaves to the batch follow [ADR-0087](../decisions/0087-tile-map-viewport-rendering.md) (owner answers and delegation of the batch):

- `TileMap.render(CommandBuffer commands, int x, int y, int width, int height)`: the visible rectangle of the map in map pixels (logical-frame pixels from the bottom-left corner of the map, Y up; `x`, `y` its left and bottom edges), its bottom-left corner drawn at the bottom-left of the current viewport of the buffer, so the cell `(tx, ty)` is drawn with its top-left corner at `(tx × tileWidth − x, y + height − (ty + 1) × tileHeight)`, Y down (the Y flip of ADR-0029). Whole pixels, scale `1`.
- Range per axis: from `max(0, floor(start / tileSize) − margin)` to `min(count − 1, floor((start + length − 1) / tileSize) + margin)`, in `long`; a rectangle outside the map draws nothing. One command per non-empty cell of the range (the tileset texture, the source rectangle of the sheet cell, the position, the layer), from the top row down, each row from the left.
- `setRenderMargin(int)` and `getRenderMargin()`, default `TileMap.DEFAULT_RENDER_MARGIN` (`1`), from `0`, a negative margin refused with `IllegalArgumentException`; `setLayer(int)` and `getLayer()`, default `0`; a full buffer grows (its own contract). A closed map refuses the five calls first; a `null` buffer and sizes below `1` are refused with `IllegalArgumentException`, nothing added.
- No allocation, cost independent of the map size; the map is never changed. The floor division is project code (`Math.floorDiv` needs API 24).
- Tests: `TileMapRenderTest` (range math at the edges, partial tiles, outside the map and with the margin, including the ends of the `int` range; source rectangles, positions, layer and order; empty cells; read-only; the buffer's viewport; the same commands on 10 × 10 and 1000 × 1000 maps; refusals; closed map), `TileMapAllocationTest` (1,000 frames of a scrolling rectangle, 1 KiB tolerance), `TileMapRenderBenchmarkTest` (tag `benchmark`, reported without a budget), `TileMapRenderExampleTest`; device test `TileMapTest.testRender` on API 21.

Batch 3 (2026-11-28), the loader contract with an in-memory test format and the Tiled JSON loader, with the example `TileMapLoadExample` and its API-index row. The details this page leaves to the batch follow [ADR-0088](../decisions/0088-tile-map-loader-contract-and-tiled-json-loader.md) (owner answers and delegation of the batch):

- `TileMapLoader`, a functional interface: `TileMap load(SheetGroup group, ResourceKey key)`, the `Resources` given to the implementation's constructor. The tileset sheet goes into the caller's group under the tileset id of the format, or the sheet already there is shared when its cell size and count fit (otherwise `Tileset differs from the sheet of the group: <id>`); the map holds its own handle (ADR-0086). Null arguments (`IllegalArgumentException`), then a released group or another thread (`IllegalStateException` of the group) are refused before any read; the whole map is checked and its cells decoded before the sheet enters the group, so a failed load adds nothing; every stream is closed.
- Contract suite `TileMapLoaderContract` in the `tilemap` test JAR (ADR-0045), bound to `MemoryTileMapLoader`, a line-based in-memory test format read through `Resources` (`lionengine.test.map`, `tileset <image> <tileWidth> <tileHeight> <columns> <count>`, `size <width> <height>`, the rows from the top, `.` empty), and to `TiledMapLoader`.
- `TiledMapLoader(Resources)` and `(Resources, JsonReader)`: the subset of ADR-0032; the `.tsj` `source` resolved relative to the folder of the map and the `image` relative to the file holding the tileset (`..` allowed inside the root, folders, absolute paths and empty segments refused); the sheet id the `.tsj` key or the map key; the grid `tilewidth` × `tileheight`, `columns`, `ceil(tilecount / columns)` rows, `margin`, `spacing`, the tile size equal to the map's; `gid 0` is `EMPTY`, any other `gid - firstgid` below `tilecount`; the rows flipped. Data: a JSON array (`csv`, the default) or strict base64 of unsigned 32-bit little-endian ids (`Base64Decoder`, project code), uncompressed, `zlib` or `gzip` through `java.util.zip`, read in 4 KiB chunks. Unknown fields and the properties are ignored; `autotile` and `collision` came with batches 4 and 5.
- Errors: a missing or unreadable map, `.tsj` or image is the `ResourceException` of its key; everything else a `DefinitionException` with the file, line, column and JSON path, one message per refused feature (ADR-0088, decision 4).
- Tests: `TileMapLoaderContract` (13 tests per binding), `TiledMapLoaderTest` (each accepted and refused feature, the row flip, base64, zlib and gzip, corrupt, truncated and bad-checksum data, paths, limits), `Base64DecoderTest` (RFC 4648 vectors, random bytes against `java.util.Base64`, refusals), `ResourcePathsTest`, `TileMapLoadExampleTest`; device tests `TileMapTest.testLoadTiled` and `testRefusedTiled` on API 21 (`java.util.zip`).

Batch 4 (2026-11-29), auto-tiling rules and destruction, the tile-changed listener, with the example `TileMapDestroyExample` and its API-index row. The details this page leaves to the batch follow [ADR-0089](../decisions/0089-tile-map-auto-tiling-destroy-and-tile-changed-listener.md) (owner answers and delegation of the batch):

- `AutoTileRules`, final and immutable: `size()`, `getNeighbors(i)`, `getCare(i)`, `getTile(i)`, `match(cellNeighbors)` (the tile of the first rule with `(neighbors & care) == (cellNeighbors & care)`, or `NO_MATCH`, `-1`; no allocation), the bits `NORTH` (`1`) to `NORTH_WEST` (`128`) and `ALL`, the empty list `NONE`; built by `AutoTileRules.Builder.add(neighbors, care, tile)` (masks in `[0, 255]`, tile from `0`, `IllegalArgumentException` otherwise) and `build()`. Held by the tileset: `Tileset.getAutoTileRules()` (`NONE` by default) and `setAutoTileRules(rules)`, a tile at or above `getTileCount()` refused.
- `AutoTileRulesLoader(Resources)` and `(Resources, JsonReader)`, `load(key, tileCount)`: `lionengine.autotile` version `1` (version `2` adds terrains, joins and variants, [ADR-0318](../decisions/0318-terrain-transitions-in-the-auto-tiling-rules-and-the-bog-and-bone-ground.md), REQ-MAP-018), `rules` an array of `{neighbors, care, tile}`, every field required, unknown fields refused but `comment`; a missing file is its `ResourceException`, anything else a `DefinitionException` with the file, line, column and JSON path. `TiledMapLoader` reads the tileset property `autotile` (type `string`, the default, or `file`), relative to the file holding the tileset, checks its tiles against `tilecount` before the sheet enters the group, and sets the rules on the tileset. Without that property, the rules of the tileset's wang set ([ADR-0319](../decisions/0319-terrain-rules-read-from-the-wang-sets-of-a-tiled-tileset.md), REQ-MAP-019).
- `TileMap.destroy(tx, ty)`: an empty cell is left as it is; otherwise the cell is emptied, then its neighbors inside the map are visited from north clockwise, each non-empty one taking the tile of the first matching rule (no match: unchanged); no cascade beyond the 8 neighbors; no allocation.
- `TileChangedListener.onTileChanged(tx, ty, oldTile, newTile)`, one per map (`TileMap.setTileChangedListener`, `null` removes it): called synchronously for each real change by `set`, `clear` and `destroy` (the destroyed cell first, then the changed neighbors in the order of the visit); a call that leaves a tile reports nothing; a change of the map from the listener (`set`, `clear`, `destroy`, `close`) is refused with `IllegalStateException`; a listener set during a call receives the next changes; a listener exception propagates. Static content (as built or loaded) and dynamic changes share the cells, documented only (`REQ-MAP-002`).
- Tests: `AutoTileRulesTest`, `AutoTileRulesLoaderTest` (format, version, masks, tiles, unknown and missing fields, document limit), `TileMapDestroyTest` (masks at the edges and corners, each bit, care masks, first match, no match, no cascade, the destroyed empty cell, notifications on set, clear, destroy and neighbor updates with their order, refused changes from the listener, a listener exception, destroy then render), `TileMapAllocationTest.testDestroyAllocatesNothing`, `TiledMapLoaderTest` (property `autotile`), `TileMapDestroyExampleTest`; device tests `TileMapTest.testDestroy` and `testLoadAutoTile` on API 21.

Batch 5 (2026-11-29), tile collision through the `physics` shape query, with the example `TileCollisionExample` and its API-index row. The details this page leaves to the batch follow [ADR-0090](../decisions/0090-tile-map-collision-shape-query-and-placement.md) (owner answers and delegation of the batch):

- `TileCollision`, a public enum `EMPTY`, `SOLID`, held per tile by the `Tileset`: `getCollision(tile)`, `setCollision(tile, collision)`, `EMPTY` by default; a tile outside the tileset (`EMPTY` included) and `null` refused with `IllegalArgumentException`. A cell is solid when it is not empty and its tile is `SOLID`, so `set`, `clear`, `destroy` and the neighbor updates change the collision at once (`REQ-MAP-002`); a change of a tile's property applies to every cell holding it, not notified.
- `TileMap implements ShapeQuery`; `setPlacement(originX, originY, tileSize)`, `getOriginX()`, `getOriginY()`, `getTileSize()`, `DEFAULT_TILE_SIZE` (`1.0` m), origin `(0, 0)` by default: the bottom-left corner of the cell `(0, 0)` in world meters, square cells; values not finite, a tile size not positive and a map edge not finite refused with `IllegalArgumentException`, nothing changed.
- `query(area, results)`: one box per solid cell overlapping the area by `Box.overlaps` (touching not found), the box centered on `(originX + (tx + 0.5) × tileSize, originY + (ty + 0.5) × tileSize)` with the side `tileSize`; rows from the bottom up, each from the left, no merging; the area clipped to the map (nothing solid outside); the visited range widened by one cell against rounding, then clipped; a closed map refused first (`IllegalStateException`), then `null` arguments; no allocation; allowed from the tile-changed listener.
- `TiledMapLoader` reads the tileset array `tiles`: `id` required, in `[0, tilecount)`, once; the property `collision`, type `string` (the default), `"empty"` or `"solid"`; a tile without it is empty; every other type or value, a bad `id`, a duplicate and wrong JSON types refused with a `DefinitionException` before the sheet enters the group; other tile fields and properties ignored, the first of a property given twice read.
- Tests: `TileMapShapeQueryContractTest` (the `physics` suite bound to the map), `TileMapCollisionTest`, `TileMapAllocationTest.testQueryAllocatesNothing` (10,000 queries, 1 KiB tolerance), `TiledMapLoaderTest` (property `collision`), `TileCollisionExampleTest`, `TileMapPushOutTest` (`CollisionSystem` on a real map, in the `examples` tests: landing, wall, a destroyed floor tile, an empty-collision tile, the placement); device tests `TileMapTest.testCollision` and `testLoadCollision` on API 21.

Batch 6 (2026-12-01), one-way platform tiles, with the example `OneWayPlatformExample` and its API-index row, in the pull request of the platform game of the showcase. The details follow [ADR-0132](../decisions/0132-one-way-platform-tiles.md) (owner answer "engine first", details under the owner's delegation):

- `TileCollision.ONE_WAY`; the Tiled tile property `collision` accepts `"one-way"` (any other value refused with `Collision neither empty, solid nor one-way: <value>`).
- `TileMap.queryPlatforms(area, results)`: the `ONE_WAY` cells with the rules of `query`, which keeps the `SOLID` cells only; `map::queryPlatforms` is the `ShapeQuery` of the platforms.
- `CollisionSystem.setPlatformQuery(ShapeQuery)` and `getPlatformQuery()` (`traits`): in the Y pass of an object moving down, a platform overlapping its box whose top is at or under the bottom of the box at the previous position, or at most `1e-6` m above it (ADR-0489), counts as a solid shape; never on X, moving up or from under the top. The push-out runs with platforms alone; with neither query nothing is pushed.
- Tests: `TileMapCollisionTest.testPlatforms`, `TileMapPlatformQueryContractTest`, `TiledMapLoaderTest` (the value `"one-way"`), `PlatformCollisionTest` (in `traits`), `OneWayPlatformExampleTest`; device tests `TileMapTest.testLoadCollision` and `PhysicsTest.testPlatforms`, checked on the JVM with a temporary JUnit 5 copy.

Batch 7 (2026-12-01), Tiled object layers, with the example `TiledObjectsExample` and its API-index row. The details follow [ADR-0136](../decisions/0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) (owner answers of 2026-12-01):

- `TiledMapLoader.loadLevel(group, key)` returned `TiledLevel(map, objects)` with `getObjects(type)`; both are removed since ADR-0475, `loadLayers` (batch 9) giving the objects too. `load` is unchanged and ignores object layers.
- `TiledObject(name, type, x, y, width, height, properties)` in tiles of the map from its bottom-left corner, Y up: rectangles, points (size `0`), tile objects (`gid`, anchored at their bottom in Tiled), ellipses (their bounds); `type` or the `class` of Tiled 1.9; properties as text; `getCenterX`, `getCenterY`, `getProperty`. Every object layer at the top level, in order; polygons, polylines, texts, rotations, negative sizes and properties of another kind refused, before the tileset enters the group.
- Tests: `TiledObjectsTest` (`TiledLevelTest` until ADR-0475), `TiledObjectsExampleTest`; device test `TileMapTest.testLoadLevel`.

Batch 8 (2026-12-02), cached chunks, with the example `TileMapChunksExample` and its API-index row. The details follow [ADR-0158](../decisions/0158-cached-tile-map-chunks-baked-into-textures.md).

- `TileMapChunks`, a final class: `TileMapChunks.create(TileMap map, TextureStore textures, int chunkTiles, int maxChunks)`, one per map, both numbers positive and given by the game (no default). The map is cut in squares of `chunkTiles` tiles from its bottom-left cell, the right and top chunks smaller.
- `render(CommandBuffer commands, int x, int y, int width, int height)` takes the rectangle of `TileMap.render` and draws the same pixels: one command per chunk that intersects the rectangle and holds a tile, the whole chunk as one texture, at the layer of the map; the render margin is not used.
- A chunk is baked at the first frame that shows it (the tile pixels copied from the tileset image, empty cells transparent, `TextureStore.create`), and again after a change of one of its cells; a chunk without tile takes no texture.
- At most `maxChunks` chunks are baked: the one drawn longest ago is dropped for a new one, and a frame that shows more chunks than the limit draws the others tile by tile. `getBakedCount()` tells how many hold a texture.
- Memory: 8 bytes per pixel of each baked chunk (the texture and the array shared with the backend). The arrays are reused; drawing baked chunks allocates nothing.
- `close()` releases the textures and detaches; `TileMap.close()` closes the chunks of the map. `TileMap.render` and its contract are unchanged.
- Tests: `TileMapChunksTest` (the same picture as the tiles for 14 views inside, across and outside the map; one command per chunk and the chunk sizes; changes, emptied and filled chunks; the limit and the fallback; refusals; closing; no allocation once baked), `TileMapChunksExampleTest`. Not measured on a phone.

Batch 9 (2026-12-05), several tile layers, with the example `TiledLayersExample` and its API-index row, in the pull request of the hack and slash of the showcase. The details follow [ADR-0182](../decisions/0182-several-tile-layers-of-a-tiled-map.md) (owner request of 2026-12-05, the choices under its delegation):

- `TiledMapLoader.loadLayers(group, key)` returns `TiledLayers(layers, objects)`, `layers()` a `MapLayers` of the names and the maps (ADR-0475): one `TileMap` per `tilelayer` at the top level, in the order of the file (the first one is drawn at the bottom), the field `name` of each layer (empty when absent, names may repeat) and the objects of the object layers. On `layers()`: `hasMap(name)`, `getMap(name)` (the first layer of the name, an `IllegalArgumentException` for none), `update(stepSeconds)`, `close()` (every map); `getObjects(type)` on the result.
- Every layer has the size of the map. The sheet of the one tileset enters the group once; each map has its own handle on it, its own cells and its own `Tileset` (collision and auto-tiling rules of the Tiled tileset), so a change of one layer changes no other, and the last map closed releases the sheet.
- The game gives each map its render layer (`setLayer`) and gives its collision the maps that stop the objects (`map::query`). The fields `visible`, `opacity`, `tintcolor`, the offsets, the parallax factors and the properties of a layer are ignored.
- Everything is read and checked before the tileset enters the group. `load` is unchanged and still refuses a second tile layer; `TileMap` is unchanged (a single-layer grid, ADR-0009 decision 6A).
- Tests: `TiledLayersTest`, `TiledLayersExampleTest`, the `LevelTest` of Grim Hollow; device test `TileMapTest.testLoadLayers`.

Later change, 2026-12-12 ([`level-format.md`](level-format.md) batch 1, [ADR-0388](../decisions/0388-tileset-file-of-the-engine.md), `REQ-MAP-020`): a tileset file of the engine, `lionengine.tileset`, read by `TilesetLoader` (its sheet put in the group under the key of the file, the id a map is created over, or the sheet already there used) and written by `TilesetWriter`; `TilesetDefinition.apply` gives its collision, slopes, animations and rules to the tileset of each map created over the sheet, `TilesetDefinition.of` gives the definition of the tileset of a map. `Tileset.getAutoTileRulesKey()` keeps the key of the rules file set by the Tiled loader or a tileset file. The Tiled and LDtk loaders are otherwise unchanged.

2026-12-22, review ([ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md) and [ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): a map has at most `TileMap.MAX_CELLS` cells (2^26, confirmed by the owner) and a file is refused at its place before the memory its sizes ask for; `addTileChangedListener` and `removeTileChangedListener` replace `setTileChangedListener`, several per map; `TileMapLoader` and its contract suite are removed, a game declares `TiledMapLoader`; `TiledObject` gains `getInt`, `getDouble` and `getBoolean`; `TileMap` is a `TileShapes`, given whole to a collision with `CollisionSystem.setTiles(map)`, in place of one setter per kind of tile.

2026-12-23, follow-up of the review ([ADR-0475](../decisions/0475-one-type-for-the-maps-of-a-loaded-level.md), owner answer to `OQ-290`): `MapLayers` holds the maps of a level and the names of their layers, given by `TiledLayers.layers()`, `LdtkLevel.layers()` and `LevelMaps.getLayers()`: `getNames`, `getMaps`, `hasMap`, `getMap`, `update`, `close`; `TiledLevel` and `TiledMapLoader.loadLevel` are removed. Tests: `MapLayersTest`, `TiledObjectsTest`. Editor impact: the importers and the views read the maps through `MapLayers`; nothing changes for a person.

2026-12-23, answer to the open questions of the review ([ADR-0489](../decisions/0489-the-last-two-tests-of-the-push-out-given-their-tolerance.md)): an object placed on a one-way tile by a sum that rounds, at most 1e-6 m under its top, lands on it instead of falling through. Editor impact: none.

## Lifecycle and concurrency

Changes run in the update phase only (`REQ-LOOP-003`) on the runtime thread; rendering is read-only (`REQ-LOOP-006`).

## Units and Android/DEX compatibility

Tile indices `int`; tile size, viewport and positions in pixels of the logical frame for rendering; meters for collision only. Base64 is decoded by project code (`Base64Decoder`); zlib and gzip use `java.util.zip`, checked on the device by `TileMapTest.testLoadTiled` ([`../android-compatibility.md`](../android-compatibility.md)).

## Dependencies

`core`, `resources`, `graphics`, `render-api`, `physics`. Forbidden: `ecs` or `traits`, frontend types, any dependency of `core` or an `*-api` module on `tilemap`.

## Tests

- Unit tests: bounds, set/get/clear, row flip, viewport-to-tile-range math, neighbor rules, shape query, collision after set and destroy, Tiled subset (each accepted and rejected feature).
- Contract tests: the shape-query suites of the `physics` test JAR bound to the map; the loaders have their own tests, no shared suite (ADR-0462).
- Integration tests: headless load, render commands only for visible tiles, destroy then render.
- Performance tests: a 1000 × 1000 map renders a viewport in constant time.

## Acceptance criteria

- [x] Requirements covered (`REQ-MAP-001` and `REQ-MAP-003` by batch 1, `REQ-MAP-005` by batch 2, `REQ-MAP-004` by batch 3, `REQ-MAP-006` and `REQ-MAP-007` by batch 4, `REQ-MAP-002` by batches 4 and 5, `REQ-MAP-008` by batch 5, `REQ-MAP-009` by batch 6, `REQ-MAP-010` by batch 7, `REQ-MAP-011` by batch 9).
- [x] API reviewed in the pull request (batch 1: `TileMap`, `Tileset`; batch 2: `TileMap.render`, the render margin and layer; batch 3: `TiledMapLoader` (with `TileMapLoader`, removed by ADR-0462); batch 4: `AutoTileRules`, `AutoTileRulesLoader`, `TileChangedListener`, `TileMap.destroy`; batch 5: `TileCollision`, `Tileset.getCollision` and `setCollision`, `TileMap.query`, the placement; batch 6: `TileCollision.ONE_WAY`, `TileMap.queryPlatforms` (with `CollisionSystem.setPlatformQuery`, now `setTiles`, ADR-0463); batch 7: `TiledObject` (with `loadLevel` and `TiledLevel`, removed by ADR-0475); batch 9: `TiledMapLoader.loadLayers`, `TiledLayers`).
- [x] Automated tests added and passing (batches 1 to 9).
- [x] Complete Javadoc (batches 1 to 9).
- [x] Headless example, API-index entry, traceability updated (REQ-DOC-001, REQ-DOC-002) (batch 1: `TileMapExample`; batch 2: `TileMapRenderExample`; batch 3: `TileMapLoadExample`; batch 4: `TileMapDestroyExample`; batch 5: `TileCollisionExample`; batch 6: `OneWayPlatformExample`; batch 7: `TiledObjectsExample`; batch 8: `TileMapChunksExample`; batch 9: `TiledLayersExample`).
- [x] No forbidden coupling (REQ-CORE-005) (batches 1 to 9).
- [x] Android/DEX compatibility verified (batch 1: device test `TileMapTest`; batch 2: `TileMapTest.testRender`; batch 3: `TileMapTest.testLoadTiled`, `testRefusedTiled`; batch 4: `TileMapTest.testDestroy`, `testLoadAutoTile`; batch 5: `TileMapTest.testCollision`, `testLoadCollision`; batch 6: `testLoadCollision` extended, `PhysicsTest.testPlatforms`; batch 7: `testLoadLevel`; batch 9: `testLoadLayers`, written with the JVM expected values and run by the Android job of the pull request).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 160
phase: 3
modules: `tilemap`
requirements: REQ-MAP-*
batches: 9
done: 1 (2026-11-28, ADR-0086), 2 (2026-11-28, ADR-0087), 3 (2026-11-28, ADR-0088), 4 (2026-11-29, ADR-0089), 5 (2026-11-29, ADR-0090), 6 (2026-12-01, ADR-0132), 7 (2026-12-01, ADR-0136), 8 (2026-12-02, ADR-0158), 9 (2026-12-05, ADR-0182)
remaining: none; orientations, animated tiles, slopes and LDtk in [`tile-map-extensions.md`](tile-map-extensions.md) (ADR-0229)
-->
