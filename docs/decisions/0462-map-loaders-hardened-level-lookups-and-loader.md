# ADR-0462 — Map loaders hardened, level lookups and loader

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release; his answer of the same day on the limit of decision 1) and agent (every other decision below), reviewed in the pull request
- Related requirements: changed: `REQ-MAP-001`, `REQ-MAP-004`, `REQ-MAP-007`, `REQ-PATH-001`; kept: `REQ-MAP-010`, `REQ-MAP-012`, `REQ-MAP-017`, `REQ-MAP-023`, `REQ-MAP-025`, `REQ-EDIT-008`, `REQ-EDIT-014`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0088](0088-tile-map-loader-contract-and-tiled-json-loader.md) decisions 1, 2 and 8 (the loader interface and its contract suite), [ADR-0089](0089-tile-map-auto-tiling-destroy-and-tile-changed-listener.md) decision 5 (one listener per map), [ADR-0141](0141-grid-distance-map-in-a-pathfinding-module.md) decision 3 (the array of the caller), [ADR-0267](0267-tile-map-extensions-batch-6-ldtk-entities-fields-and-slopes.md) decision 1 (the name of `getField`), [ADR-0282](0282-tile-map-extensions-batch-9-map-overview.md) decisions 2, 4 and 7 (the order of the arguments, one overview per map), [ADR-0380](0380-level-module-and-the-level-file.md) decisions 4 and 6 and [ADR-0381](0381-tile-maps-of-a-level.md) decision 1 (the limit of cells, `LevelReader.load`), [ADR-0424](0424-tile-sides-steep-slopes-cell-marks-and-the-ground-probe.md) decision 8 (`null` marks), [ADR-0434](0434-tiling-learnt-from-maps-and-blocks-of-tiles.md) decision 8 (the module of the blocks file), and [ADR-0443](0443-the-next-level-preloaded-and-changed-in-one-step.md) decisions 1 and 2 (`LevelRequest`, the tilesets read once)

## Context

The review of 2026-12-22 found that the readers of Tiled and LDtk files allocated from sizes they had not checked, so a small wrong file ended the game with an `OutOfMemoryError` in place of an error with its line (MAP-4), and that a preload of the next level read its tileset files again in a step of the game (MAP-2). It also found one listener per map (MAP-14), a loader interface that nothing takes (MAP-17), a static level reader called with `null, null` (MAP-12), every consumer of a level walking its layers with `instanceof` (MAP-11), and the row encoding of the level file written twice because the blocks file was in the wrong module (MAP-6).

## Decision

### Limits

1. **`TileMap.MAX_CELLS` is 2^26 cells** (67,108,864, a map of 8,192 by 8,192; 256 MiB of cells). **Confirmed by the owner on 2026-12-22.** `TileMap`, `Level`, `TileLayer` and the readers of the Tiled, LDtk and level files refuse more. The stacked maps of one LDtk layer have at most as many together.
2. **Every size of a file is checked before the memory it asks for.** A Tiled tileset has at most `TileMap.MAX_TILES` tiles. The number of values of a Tiled layer is compared with its size before its cells are allocated: exactly for JSON and plain base64, by the largest ratio of deflate (1,032) then exactly while reading for zlib and gzip. A refusal is a `DefinitionException` located in the file.
3. **One check of the sheet a group already holds**, for the Tiled, LDtk and engine tilesets (`TilesetSheet`): a grid, of the size of the tiles, with enough cells. A frame sheet under the id is refused there (MAP-7).

### Maps

4. **A map has several listeners**: `addTileChangedListener` and `removeTileChangedListener`, called in the order added; `null`, a listener added twice and one not added are refused; closing the map removes them. The chunks and the overviews are told first, so a listener that throws leaves no stale picture. A map may have several overviews.
5. **A change of the orientation alone is reported**, with the same old and new tile. The orientation changes the collision by its horizontal flip only, which mirrors the heights of a slope and the left and right sides. The behavior is unchanged: its Javadoc said otherwise (MAP-8, MAP-15).
6. **`TileMapLoader` is removed**: no engine type took it, and an LDtk file or a level needs more than a key. A game declares `TiledMapLoader`; its contract suite is now its own tests.
7. **The map comes first** in `TileMapOverview.create(maps, textures[, colors])`, as in `TileMapChunks.create`.
8. **Typed properties**: `getProperty`, `getInt`, `getDouble` and `getBoolean`, each with a default value, on `TiledObject` and `LdtkEntity`; a value of another type is a `DefinitionException` that names the object, the property and the value.
9. **`TilesetLoader.load(group, key, definition)`** adds the sheet of a tileset already read. `LdtkLevel.update` advances the animated tiles of its maps.

### Levels

10. **`LevelLoader`**, immutable, replaces `LevelReader.load` and `LevelRequest`: `new LevelLoader(resources[, reader])`, `withProperties(schema)`, `withCheck(check)`, `load(key)`. `LevelReader.read` stays for the editors, which hold a document.
11. **`LevelPreload.start(loader, key, cache, group, workers, inbox)`**: the level and its tileset files are each read once, on the worker; the runtime thread reads nothing.
12. **`Level` answers**: `getTileLayers`, `getObjectLayers`, `getTileLayer(name)`, `getObjectLayer(name)`, `getObjects`, `getEntries`, `findEntry(name)` (`null` if absent), `getCheckpoints` (by order), `getExits`. They make new lists: not for a call at each step. `LevelShape` gives its points and its area by `getPointCount`, `getX`, `getY` and `getArea`.
13. **`LevelMaps.getMarks(name)` is never `null`**, so the marks of the tiles are not lost for a layer without marks of its own (MAP-13). `LevelMaps` gains `hasMap` and `update`.
14. **The blocks file is in `level`**: `TileBlocks`, `TileBlocksLoader` and `TileBlocksWriter` move there, beside the one row encoding; `TileBlock` stays in `tilemap`. `level` declares its dependency on `physics`, whose side names it reads. `TileBlocks.find(name)` is the read that may give `null`.
15. **`WorldScene.update` advances the animated tiles of its map**; a game that did it itself stops.

### Pathfinding

16. **`GridDistances` has the shape of its siblings**: `setWrap`, `compute(grid, x, y)`, `getDistance(x, y)` over distances of its own. `CostField.getNext(cell)` avoids the decoding of a packed cell. An index out of range is an `IndexOutOfBoundsException`, as in `tilemap`. A finder keeps neither the grid nor the path of an ended search.

### Internals

17. `ChunkPainter` paints the colors, the normals and the raster slots of a chunk in one walk; the marks are searched by `TileQueries`.

## Options considered

- **`Integer.MAX_VALUE` cells, as before.** Rejected: larger than the arrays a JVM allocates, so the limit protected nothing.
- **Keep `TileMapLoader` and make the three loaders implement it.** Rejected: LDtk needs the name of a level, and `level` a model.
- **One result type for the four sources of a loaded level.** Left open (`OQ-290`); this ADR gives the three types with a name lookup the same `hasMap`, `getMap`, `update` and `close`.
- **A public base class of the three searches of `pathfinding`.** Rejected: public methods inherited from a package-private class are missed by the tools that read signatures.

## Consequences

- **Positive consequences:** a wrong file is always an error with its place; the change of level reads nothing in a step; the row encoding is written once.
- **Costs / constraints:** the lambda given to `addTileChangedListener` must be kept to be removed. A tileset file that is not valid fails a preload at its reading. The oriented bakes of a chunk measured up to a quarter slower on a busy machine, once per changed chunk. A preload still fills a whole map in one step (MAP-24).
- **Impact on modules and APIs:** `tilemap`, `level` (which gains `physics`), `pathfinding`, `composition`, `debug`, `edit-live`, `editor`, `editor-swing`, the examples and the showcase follow. The file formats are unchanged.
- **Impact on tests and documentation (including Android/DEX compatibility):** `TiledMapLoaderTest.testTooManyCells`, `testTooManyTiles`, `testWrongSizeAllocatesNoCells` and `testFrameSheetInGroup`, `LevelMapsTest.testMarksOfTiles`, `LevelPreloadTest.testReadsOnWorkers`, `TileMapChunksTest.testCloseOnOtherThreadKeepsChunks` and `GridPathFinderTest.testEndedSearchKeepsNothing` failed before the corrections; new: `TileCellsTest`, `ObjectValuesTest`, `TileBlocksTest`, `TiledMapLoaderContractTest` without its abstract suite. No JDK API is added.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request; the owner confirmed `TileMap.MAX_CELLS` the same day in the session. Open questions: `OQ-286` (an impassable goal of `GridPathFinder.find`, MAP-9) and `OQ-290` (one loaded level, MAP-3). Not checked in this batch: the preload of a map near the limit, and a physical Android device.
