# Level

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Read a level file of the engine's format into an immutable model: its size, tile layers, object layers with their objects and shapes, properties and references, every mistake refused with its file, line and path

- Module: `level`
- Types: `LevelReader`, `Level`, `LevelLayer`, `TileLayer`, `ObjectLayer`, `LevelObject`, `LevelShape`, `LevelShape.Kind`, `LevelEmitter`, `LevelReferences`, `ValuesCheck`
- Example: `LevelFileExample`
- Since: 11.0.0

`new LevelLoader(resources).withProperties(properties).withCheck(check).load(key)` (leave out the `with` call a game does not need; `LevelReader.read(root, properties, check)` on a document already read; ADR-0462) reads the format `lionengine.level` version 1 (ADR-0380): `width` and `height` in tiles, `tileSize` in meters (1 by default); `layers` in drawing order from the bottom, each named, a tile layer (`tileset`, the key of its tileset file, and `rows`, `rows[ty]` the row `ty` from the bottom, its cells separated by one space, `.` for empty, else the tile index and the letters `d`, `h`, `v` of its orientation) or an object layer (`objects`, each a `file` or an `id`, an optional `name`, `x`, `y` and `values`; `shapes`, each a `point`, `rectangle`, `polygon` or `polyline`); `properties` read through the `Schema` the game gives (none: a property refused); `particles`, `backgrounds`, `music` by key. The `ValuesCheck` the game gives is called per object with its record, to read `values` with the schema of its definition and refuse a wrong value at its place; without a check the values are kept as they are. `TileLayer.getTile(tx, ty)` gives `TileMap.EMPTY` for an empty cell, `getOrientation(tx, ty)` a `TileOrientation`. `level.getTileLayers()`, `getObjectLayers()`, `getTileLayer(name)`, `getObjectLayer(name)` and `getObjects()` answer without a cast (new lists: not in a step), `LevelShape.getX(i)`, `getY(i)`, `getPointCount()` and `getArea()` read a shape. The limits are those of `JsonReader` and `TileMap` (`MAX_CELLS`, `MAX_TILES`), named in the errors

## Write a level model to a file in the engine's level format, only the members that differ from their default, a model written then read again equal

- Module: `level`
- Types: `LevelWriter`, `Level`, `TileLayer`
- Example: `LevelFileExample`
- Since: 11.0.0

`new LevelWriter().write(level)` (one writer reused for several levels, by one thread at a time, ADR-0475) returns the bytes the `JsonWriter` of `core` writes: one member or element per line, one row of cells per line, in the order of the schema, without `tileSize` of 1, empty lists, properties or values, a missing name or music; `objects` always written. A file written by the writer, read then written again, gives the same bytes. Build a tile layer in code with `new TileLayer(name, tileset, width, height, tiles, orientations)` (row by row from the bottom, `TileMap.EMPTY` for an empty cell, `orientations` `null` for none)

## Create the tile maps of a level over its tileset files, each tile checked against its tileset at its row; make a tile layer from a tile map

- Module: `level`, `tilemap`
- Types: `LevelMaps`, `MapLayers`, `LevelLoader`, `LevelReader`, `TileLayer`, `TileMap`, `TilesetLoader`
- Example: `LevelFileExample`
- Since: 11.0.0

`LevelLoader.load(key)` also reads the tileset file of each tile layer, once and without its image (ADR-0381); on a document already read, `LevelReader.read(root, properties, check, new TilesetLoader(resources))` does the same, the three-argument `read` leaving the tiles unchecked. A tile outside its tileset, or flipped on its diagonal (`d`) on tiles that are not square, is refused at its row; a tileset of another cell size than the first one of the level at the `tileset` of its layer. `LevelMaps.create(level, sceneGroup, resources)`, on the runtime thread, checks the whole level before any sheet enters the group (a failed creation leaves the group unchanged, whichever image fails, ADR-0499), loads each tileset once under the key of its file, and gives one `TileMap` per tile layer, in layer order, named after its layer (`maps.getLayers()`, a `MapLayers`: `getMap(name)`, `getNames()`, `getMaps()`, `update(stepSeconds)`, ADR-0475), the properties of its tileset file applied, placed at the origin with the tile size of the level and filled; the game sets their render layers, gives its collision the maps that stop its objects, and closes them (`maps.getLayers().close()`). `TileLayer.of(name, tilesetKey, map)` makes a tile layer from the cells and orientations of an open map, for an importer or a level made in code

## Mark the entries, checkpoints and exits of a level in its file, the exits checked against the entries of the levels they lead to

- Module: `level`
- Types: `LevelEntry`, `LevelCheckpoint`, `LevelExit`, `LevelArea`, `Transition`, `ObjectLayer`, `LevelLoader`, `LevelReader`, `LevelWriter`
- Example: `CheckpointExample`
- Since: 11.0.0

An object layer of a level file holds, besides `objects` and `shapes`: `entries` (`name`, `1` to `64` characters, unique in the level; `point` `[x, y]`), `checkpoints` (`name`; `area` `[x, y, width, height]`, the bottom-left corner and a positive size in meters; `restart` `[x, y]`; `order`, an integer from `0`, unique in the level, greater farther) and `exits` (`name`; `area`; `level`, the resource key of the target level file, the level itself allowed; `entry`, a name of the target; `transition` `cut`, `fade` (the default) or `seamless`). Read them with `ObjectLayer.entries()`, `checkpoints()` and `exits()` (records, in file order; `LevelArea` for an area, `Transition` for the kind the game performs). `level.getEntries()`, `findEntry(name)` (`null` if absent), `getCheckpoints()` (by order) and `getExits()` give those of the whole level. `LevelLoader.load(key)` checks each exit after the level: the target read from the same resources for its entry names only, once per load, levels linking to each other allowed; a target that cannot be read refused at the `level` of the exit with its cause, a target without the entry at its `entry`; `LevelReader.read(root, ...)` reads a document alone, without the links. `LevelWriter` writes each list when not empty, `fade` left out. A level built in code refuses a duplicate entry name or checkpoint order with `IllegalArgumentException` (REQ-EDIT-014, ADR-0428)

## Load the next level while the current one is played: its file and tileset files read and its images decoded on workers, its textures and tile maps made one per step on the runtime thread

- Module: `level`, `graphics`, `core`
- Types: `LevelPreload`, `LevelLoader`, `LevelMaps`, `ImageCache`, `SheetGroup`
- Example: `LevelStreamingExample`
- Since: 11.0.0

`LevelPreload.start(loader, key, cache, group, workers, inbox)` (the `LevelLoader` of the game and the key of the level, the image cache and its sheet group, the worker pool and the inbox of the loop); call `update()` once per step after the inbox is delivered. Each step takes the plan the worker read (the level with its exit links checked, the tileset files), or makes the sheet of one tileset (one image asked for to the cache, so one texture, then the sheet), or one tile map: no step makes two textures. `getState()` is `PENDING`, then `READY` (`getLevel()`, `getMaps()` as `LevelMaps.create` makes them, owned by the caller) or `FAILED` (`getFailure()`: the exception of the reader, of a decoding or of a map, at the same place and with the same message), or `CANCELLED` by `cancel()`, which closes the maps made; `getProgress()` is the share of the tilesets and maps made. No chunk is made: attach the chunks to the maps you take. See ADR-0443.

## Give a level isometric or hexagonal cells, draw it, and find the cell of a position

- Module: `level`, `tilemap`, `composition`
- Types: `LevelGrid`, `GridShape`, `LevelCells`, `LevelMaps`, `Level`, `TileHeights`
- Example: `LevelFileExample`
- Since: 11.0.0

In the file, `"grid": {"shape": "ISOMETRIC", "cellWidth": 32, "cellHeight": 16}`, or `"HEXAGONAL"` with `sideLength` and `stagger`; in code, `LevelGrid.isometric(32, 16)` or `LevelGrid.hexagonal(28, 32, 16, TileStagger.ODD_ROWS)` as the last argument of `new Level(...)`; square without it. The box of a cell is `tileSize` meters wide and the positions are on the image, so set `tileSize` to the width of a cell over the pixels per meter. `LevelMaps.getViews()` gives the `TileLayoutView` of each tile layer, empty for square cells; `WorldScene` draws them by itself, and gives no ground of such a level to the collision. `new LevelCells(level)`: `getCellAt(x, y)`, `getColumn`, `getRow`, `getCenterX(tx, ty)`, `getOutline`, `getWidth()`, for every shape. Heights of the ground: `"heights": {"step": 8, "rows": [". 1 1", ". . 2"]}`, rows from the bottom, or `Level.heights()`; the views and `LevelCells` follow them, `LevelMaps.setHeights` changes them in play, and the objects stay where they are placed (REQ-MAP-028, REQ-MAP-030, ADR-0612, ADR-0617)
