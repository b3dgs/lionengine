# Tile map

A grid of tiles taken from a sprite sheet: drawn through a rectangle, changed and destroyed at runtime with its neighbours shaped by rules, collided with, and loaded from Tiled.

- State: Available
- Modules: `tilemap`
- Requirements: `REQ-MAP-001` to `REQ-MAP-011`, `REQ-MAP-020`
- Decision records (the reasons, opened by number): ADR-0009, ADR-0028, ADR-0086, ADR-0087, ADR-0088, ADR-0089, ADR-0090, ADR-0132, ADR-0136, ADR-0158, ADR-0182, ADR-0388, ADR-0462, ADR-0463, ADR-0475, ADR-0499, ADR-0534

## What it does

- Holds one layer of cells; a level of several layers has one map per layer.
- Draws the cells that a rectangle shows, at a cost that does not depend on the size of the map, or whole squares of cells baked into textures.
- Clears or destroys a cell and gives its neighbours their new shape, and tells listeners of each change.
- Answers which solid cells and one-way platforms overlap a box.
- Loads the tile layers and the objects of a Tiled map.

Turned, animated and sloped tiles, LDtk, terrains, the auto-tiling of an area and the overview are in [`tile-map-extensions.md`](tile-map-extensions.md); the solid sides and the marks in [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md); the learnt tiling and the blocks of tiles in [`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md).

## Rules

Units: cells from the bottom-left one, Y up; pixels of the logical frame for the drawing; meters for the collision only.

### The grid

- `new TileMap(group, tileset, width, height)`: the tileset is a grid sheet of the group, named by its key. A cell holds `TileMap.EMPTY` (`-1`) or a tile, the index of a cell of the sheet from `0`; a new map is empty. The cells are one flat `int[]`, by rows from the bottom one. The size of a tile in pixels is that of a cell of the sheet.
- Limits: `TileMap.MAX_CELLS` (2^26) cells, `TileMap.MAX_TILES` (2^28) tiles. A tileset file (Tiled, LDtk or of the engine) asks for at most `TileMap.MAX_FILE_TILES` (2^20) tiles: a larger number is a `DefinitionException` at its member (`tilecount`, `__cWid`, `rows`), before the memory of the tiles (ADR-0534).
- Refused with an `IllegalArgumentException`: a size below `1` or beyond the limit, a sheet that is no grid, a tile outside the tileset; with an `IllegalStateException`: a tileset the group does not hold. A cell outside the map is an `IndexOutOfBoundsException`. A refused call changes nothing.
- `set`, `clear` and `destroy` change a cell. The drawing and the collision follow at once.

### Destruction and auto-tiling rules

- A rule is `neighbors`, `care` and `tile`: the bits of the 8 neighbours, bit `0` the north then clockwise (`AutoTileRules.NORTH` to `NORTH_WEST`). The first rule with `(mask & care) == (neighbors & care)` gives the tile. In the mask of a cell, a neighbour that is not empty or is outside the map counts.
- `destroy(tx, ty)` empties a cell, then gives each non-empty neighbour, from the north clockwise, the tile of its rule, upright; no match leaves it. It goes no further than the 8 neighbours. An empty cell is left as it is.
- The rules belong to the tileset (`Tileset.setAutoTileRules`), `AutoTileRules.NONE` by default; a rule whose tile is outside the tileset is refused.
- On a hexagonal grid the neighbours are six, once the tileset has its stagger (`Tileset.setStagger`, [`map-shapes.md`](map-shapes.md), "Joining tiles").

### Listeners

- `addTileChangedListener`: each real change of `set`, `clear`, `destroy`, `place` and `autoTile` is told at once with the cell, the old and the new tile, in the order the listeners were added, after the chunks and the overviews of the map; for `destroy`, the cell first, then the neighbours in their order. A call that changes nothing tells nothing.
- A change of the map or its `close` from a listener is an `IllegalStateException`. A listener added during a call receives the changes of the next one. An exception of a listener goes to the caller, the map left as changed so far. `null`, a listener already added, or one to remove that was not added, is refused. Closing the map removes them all.
- A change of a property of a tile (collision, rules, animation) applies to every cell that holds it and is not told.

### Drawing

- `render(commands, x, y, width, height)`: the rectangle is in pixels of the map from its bottom-left corner, Y up, `x` and `y` its left and bottom edges. The cell `(tx, ty)` is drawn with its top-left corner at `(tx * tileWidth - x, y + height - (ty + 1) * tileHeight)`, Y down, in the viewport of the buffer. A camera gives the rectangle ([`camera.md`](camera.md)).
- One command per non-empty cell that the rectangle meets, plus a margin of `TileMap.DEFAULT_RENDER_MARGIN` (`1`) cell (`setRenderMargin`, zero or more), from the top row, each from the left. A rectangle outside the map draws nothing.
- `render(commands, x, y, width, height, marginX, marginY)` also draws the cells up to these pixels beside the rectangle, zero or more, at the same places: the margins of a camera that is turned ([`camera.md`](camera.md)).
- `setLayer`, `0` by default, is the layer of the commands. `setNormalMap` and `setRaster` give a normal map ([`lights-and-layer-effects.md`](lights-and-layer-effects.md)) and the colors by line ([`raster-effects.md`](raster-effects.md)).
- Drawing never changes the map.

### Cached chunks

- `TileMapChunks.create(map, textures, chunkTiles, maxChunks)`, one per map: the map is cut into squares of `chunkTiles` cells from its bottom-left one. The game chooses both numbers.
- Its `render` takes the same rectangle and gives the same picture with one command per chunk that holds a tile, with or without the margins in pixels. The margin in cells is not used.
- A chunk is baked at the first frame that shows it, and again after one of its cells changed. At most `maxChunks` are baked: the one drawn longest ago gives its place, and when one frame shows more, the others are drawn cell by cell.
- Memory: 8 bytes per pixel of a baked chunk, as much for the normal map, 1 more for the index map.
- `close()` releases the textures; closing the map closes its chunks.

### Collision

- Each tile of the tileset has a collision, `TileCollision.EMPTY` by default: `EMPTY`, `SOLID`, `ONE_WAY` or `SLOPE`. `setCollision` clears the slope heights and the sides of the tile.
- `setPlacement(originX, originY, tileSize)` places the map in the world: the bottom-left corner of the cell `(0, 0)` and the side of a cell in meters, `(0, 0)` and `TileMap.DEFAULT_TILE_SIZE` (`1`) by default; the edges of the map finite, the size positive, else an `IllegalArgumentException`.
- The map is a `TileShapes` of `physics`. `query(area, results)` gives a box per solid cell that overlaps the area strictly, `queryPlatforms` per one-way cell; by rows from the bottom, each from the left. They return the count found, even beyond the array.
- `CollisionSystem.setTiles(map)` makes the movers meet it, by the rules of [`standard-traits.md`](standard-traits.md), "Push-out of the tiles and `grounded`". A one-way tile stops only a mover moving down whose bottom was at or above its top at the previous position, or at most `1e-6` m under it.

### A level of several layers

- `MapLayers` holds the maps of a level and the names of their layers, from the bottom one: `getMap(name)` is the first of a name (an `IllegalArgumentException` for none), `update` advances their animations, `close` closes them.
- The game gives each map its drawing layer, and gives the collision the maps that stop its objects.

## API

Module `tilemap`; signatures: [`lionengine-tilemap.txt`](../agent-pack/api/lionengine-tilemap.txt).

| Type | Role | Example |
|---|---|---|
| `TileMap`, `Tileset` | the grid and its tiles | `TileMapExample`, `TileMapRenderExample` |
| `AutoTileRules`, `AutoTileRulesLoader`, `TileChangedListener` | destruction | `TileMapDestroyExample` |
| `TileCollision` | collision of a tile | `TileCollisionExample`, `OneWayPlatformExample` |
| `TileMapChunks` | cached chunks | `TileMapChunksExample` |
| `TiledMapLoader`, `TiledLayers`, `TiledObject`, `MapLayers` | Tiled | `TileMapLoadExample`, `TiledLayersExample`, `TiledObjectsExample` |
| `TilesetLoader`, `TilesetWriter`, `TilesetDefinition` | tileset file | `TilesetFileExample` |

## Files and formats

### Tiled maps

`new TiledMapLoader(resources)`: `load(group, key)` gives the one tile layer of a map, a second one being refused; `loadLayers(group, key)` gives every tile layer at the top level, in the order of the file, with the objects.

- Read: JSON, a finite map, orthogonal, or of another orientation by `loadLayers` ([`map-shapes.md`](map-shapes.md)); one or more tilesets, embedded or in a file with an image ([`tile-map-extensions.md`](tile-map-extensions.md), "Several tilesets in one Tiled map"); the cells as an array or as base64, plain, `zlib` or `gzip`. The rows are turned, the first of the file being the top one.
- Refused: another orientation by `load`, an infinite map, an image collection, another compression, a layer of another size than the map, a map beyond the limit of cells (before its memory is asked for), an unknown layer type, a map without tile layer or without tileset, a cell of a tile outside every tileset.
- Ignored: the image and group layers, the visibility, opacity, tint, offset, parallax and properties of a layer; other unknown fields.
- The paths are relative to the file that names them; `..` is allowed inside the root of the resources, an absolute path is not.
- The property `collision` of a tile, a string: `empty`, `solid`, `one-way` or `slope`. The property `autotile` of a tileset, a string or a file: the key of its rules; without it, its wang set.
- An object is a `TiledObject`: its name, its type (or the `class` of Tiled 1.9), its rectangle in cells of the map, Y up, and its properties as text, read with `getProperty`, `getInt`, `getDouble` and `getBoolean`. A number that is not finite is a `DefinitionException`. A point has no size, a tile object is anchored at its bottom, an ellipse gives its bounds. A polygon, a polyline, a text, a rotation and a negative size are refused.

A file that is missing or cannot be read is the `ResourceException` of its key, an image that cannot be decoded an `ImageDecodingException`, an image above the limit of the cache an `IllegalStateException`. Anything else is a `DefinitionException` with the file, the line, the column and the path. A sheet enters the group under the key of the tileset file, or of the map for an embedded tileset; one already there is shared when its cells fit, refused otherwise.

All is checked, and every new image decoded and cut into its grid, before a sheet enters the group: a failed load leaves the group unchanged, whichever tileset fails ([`tile-map-extensions.md`](tile-map-extensions.md), "Files and formats"; ADR-0499).

### `lionengine.autotile`

Version `2`; a file of version `1` has rules only. `AutoTileRulesLoader.load(key, tileCount)` refuses an unknown member and a tile outside the tileset.

- `rules`, required: a list of `{neighbors, care, tile}`, the masks in `[0, 255]`, with the name of its `terrain` when the file declares terrains.
- `terrains`: at most 32 of `{name, tiles, joins}`, a unique name, ranges `{first, last}` (`last` is `first` by default), the names of the terrains it joins.
- `variants`: a list of `{tile, variants}`.

### The tileset file

`lionengine.tileset`, read by `TilesetLoader` and written by `TilesetWriter`, gives the image, the grid, and the collision, sides, marks, animation and rules of the tiles; its members are in [`level-format.md`](level-format.md). `TilesetDefinition.apply` gives them to the tileset of a map, `TilesetDefinition.of` reads them back.

## Lifecycle and threads

- Runtime thread only; changes in the update phase, drawing reads.
- A map holds its own handle on the sheet group and releases it in `close()`: the image stays until the last user releases it. The scene that loaded a map closes it. A closed map refuses every call but `close` and `isClosed`.
- Reading, changing, drawing and querying allocate nothing in steady state.
- `tilemap` depends on `core`, `resources`, `graphics`, `render-api` and `physics`; on neither `ecs` nor `traits`.

## Platforms

The same on the desktop and on Android. Base64 is decoded by the engine, `zlib` and `gzip` by `java.util.zip`.

## Editor impact

The tileset file and the rules file have schemas and round trip through the editor. The importers of the level file and the level view use these maps ([`level-format.md`](level-format.md)).

## Tests

- `TileMapTest`, `TileMapRenderTest`, `TileMapDestroyTest`, `TileMapCollisionTest`, `AutoTileRulesTest`: the rules above; the same commands on a small and a large map.
- `TileMapShapeQueryContractTest` and `TileMapPlatformQueryContractTest`: the suite `ShapeQueryContract` of `physics` bound to the map. `TileMapPushOutTest` of `examples`: the collision on a map whose floor is destroyed.
- `TileMapChunksTest`: the chunks give the picture of the tiles, with the limit, the changes and the closing.
- `TiledMapLoaderTest`, `TiledLayersTest`, `TiledObjectsTest`, `TiledLayerTest`, `AutoTileRulesLoaderTest`, `Base64DecoderTest`, `ResourcePathsTest`, `MapLayersTest`, `TilesetLoaderTest`, `TilesetWriterTest`, `LdtkMapLoaderTest`: each member read, each refusal with its place, the number of tiles of a file included. `MapLoaderFailureTest`: a failed load leaves the group and the cache unchanged.
- `TileMapAllocationTest`: under 1 KiB in steady state; `TileMapRenderBenchmarkTest` (tag `benchmark`), without budget.
- On an Android device or emulator: `TileMapTest` of `android/verification`.

## Not done

- Several layers in one grid: a level has one map per layer.
- Storage by chunks for a very large map.
- Chunks and collision of cells that are not square ([`map-shapes.md`](map-shapes.md)).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 160
-->
