# Level

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Read a level file of the engine's format into an immutable model: its size, tile layers, object layers with their objects and shapes, properties and references, every mistake refused with its file, line and path

- Module: `level`
- Types: `LevelReader`, `Level`, `LevelLayer`, `TileLayer`, `ObjectLayer`, `LevelObject`, `LevelShape`, `LevelShape.Kind`, `LevelEmitter`, `LevelReferences`, `ValuesCheck`
- Example: `LevelFileExample`
- Since: 11.0.0

`new LevelLoader(resources).withProperties(properties).withCheck(check).load(key)` (leave out the `with` call a game does not need) reads a `lionengine.level` file, version 1: `width` and `height` in tiles, `tileSize` in meters (1); `layers` from the bottom, each named, a tile layer (`tileset`, the key of its tileset file, and `rows`, from the bottom one, cells separated by one space, `.` for empty, else the tile index and the letters `d`, `h`, `v` of its flips) or an object layer (`objects`, each a `file` or an `id`, optional `name`, `x`, `y`, `values`; `shapes`, each a `point`, `rectangle`, `polygon` or `polyline`); `properties`, read through the `Schema` given; `particles`, `backgrounds`, `music` by key. The `ValuesCheck` refuses a wrong value of an object at its place in the file (`LevelObjects.check`). `level.getTileLayer(name)`, `getObjectLayer(name)`, `getObjects()`; `TileLayer.getTile(tx, ty)` is `TileMap.EMPTY` for an empty cell

## Write a level model to a file in the engine's level format, only the members that differ from their default, a model written then read again equal

- Module: `level`
- Types: `LevelWriter`, `Level`, `TileLayer`
- Example: `LevelFileExample`
- Since: 11.0.0

`new LevelWriter().write(level)` returns the bytes of the file: one member or row of cells per line, in the order of the schema, only what differs from the defaults; a file it wrote, read then written again, gives the same bytes. Build a tile layer in code with `new TileLayer(name, tileset, width, height, tiles, orientations)` (row by row from the bottom, `TileMap.EMPTY` for an empty cell, `orientations` `null` for none)

## Create the tile maps of a level over its tileset files, each tile checked against its tileset at its row; make a tile layer from a tile map

- Module: `level`, `tilemap`
- Types: `LevelMaps`, `MapLayers`, `LevelLoader`, `LevelReader`, `TileLayer`, `TileMap`, `TilesetLoader`
- Example: `LevelFileExample`
- Since: 11.0.0

`LevelLoader.load(key)` also reads the tileset file of each tile layer, without its image, and refuses a tile outside its tileset at its row; `LevelReader.read(root, properties, check, new TilesetLoader(resources))` does the same on a document already read. `LevelMaps.create(level, sceneGroup, resources)`, on the runtime thread, loads each tileset once under the key of its file (a failure leaves the group unchanged) and gives one filled `TileMap` per tile layer, placed at the origin with the tile size of the level: `maps.getLayers()`, a `MapLayers`. The game sets their render layers, gives its collision the maps that stop its objects, and closes them (`maps.getLayers().close()`). `TileLayer.of(name, tilesetKey, map)` makes a tile layer from an open map

## Mark the entries, checkpoints and exits of a level in its file, the exits checked against the entries of the levels they lead to

- Module: `level`
- Types: `LevelEntry`, `LevelCheckpoint`, `LevelExit`, `LevelArea`, `Transition`, `ObjectLayer`, `LevelLoader`, `LevelReader`, `LevelWriter`
- Example: `CheckpointExample`
- Since: 11.0.0

An object layer of a level file also holds `entries` (`name`, unique in the level; `point` `[x, y]`), `checkpoints` (`name`; `area` `[x, y, width, height]` from the bottom-left corner, in meters; `restart` `[x, y]`; `order`, unique in the level, greater farther) and `exits` (`name`; `area`; `level`, the key of the target; `entry`, a name of the target; `transition` `cut`, `fade` (the default) or `seamless`). `level.getEntries()`, `findEntry(name)` (`null` if absent), `getCheckpoints()` (by order), `getExits()`, or by `ObjectLayer`. `LevelLoader.load(key)` checks that the target of each exit exists and has its entry; `LevelReader.read(root, ...)` does not. The game performs the transition

## Load the next level while the current one is played: its file and tileset files read and its images decoded on workers, its textures and tile maps made one per step on the runtime thread

- Module: `level`, `graphics`, `core`
- Types: `LevelPreload`, `LevelLoader`, `LevelMaps`, `ImageCache`, `SheetGroup`
- Example: `LevelStreamingExample`
- Since: 11.0.0

`LevelPreload.start(loader, key, cache, group, workers, inbox)` with the `LevelLoader`, the image cache and its sheet group, the worker pool and the inbox of the loop; `update()` once per step makes one sheet or one tile map at a time, so no step makes two textures. `getState()` is `PENDING`, then `READY` (`getLevel()`, `getMaps()`, owned by the caller), `FAILED` (`getFailure()`), or `CANCELLED` after `cancel()`, which closes the maps made; `getProgress()`. It makes no cached chunks: attach them to the maps you take

## Give a level isometric or hexagonal cells, draw it, and find the cell of a position

- Module: `level`, `tilemap`, `composition`
- Types: `LevelGrid`, `GridShape`, `LevelCells`, `LevelMaps`, `Level`, `TileHeights`
- Example: `LevelFileExample`
- Since: 11.0.0

In the file, `"grid": {"shape": "ISOMETRIC", "cellWidth": 32, "cellHeight": 16}`, or `"HEXAGONAL"` with `sideLength` and `stagger`; in code, `LevelGrid.isometric(32, 16)` or `LevelGrid.hexagonal(28, 32, 16, TileStagger.ODD_ROWS)` as the last argument of `new Level(...)`. The box of a cell is `tileSize` meters wide and the positions are on the image, so set `tileSize` to the width of a cell over the pixels per meter. `LevelMaps.getViews()` gives the `TileLayoutView` of each tile layer, empty for square cells; `WorldScene` draws them by itself, and gives no ground of such a level to the collision. `new LevelCells(level)`: `getCellAt(x, y)`, `getColumn`, `getRow`, `getCenterX(tx, ty)`, `getOutline`, for every shape. Heights: `"heights": {"step": 8, "rows": [". 1 1", ". . 2"]}`, rows from the bottom; the views and `LevelCells` follow them, the objects stay where they are placed
