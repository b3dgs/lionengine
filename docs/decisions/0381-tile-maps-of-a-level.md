# ADR-0381 — The tile maps of a level: the tileset files read with the level, `LevelMaps` and a tile layer from a map

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (2026-12-12: every recommended option of [`level-format.md`](../features/level-format.md), decisions 1 to 27); agent for the names and the details below that the page leaves to its batch 4 (owner decision of 2026-12-12), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-008`, `REQ-DEF-002`, `REQ-MAP-020`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0380](0380-level-module-and-the-level-file.md) (its decision 11, the checks left to batch 4) and applies decision 11 (option A) of [`level-format.md`](../features/level-format.md) over the tileset file of [ADR-0378](0378-tileset-file-of-the-engine.md)

## Context

[ADR-0380](0380-level-module-and-the-level-file.md) gives a level model read without its tilesets and leaves three checks to batch 4: a tile outside its tileset, a diagonal flip on tiles that are not square, and tilesets of different cell sizes. Decision 11 of [`level-format.md`](../features/level-format.md) reads a level in two steps: a model read and checked whole with the definitions of its tileset files but no image, then the tile maps created from it in a `SheetGroup`, placed, named and owned by the caller; a tile layer can also be made from a `TileMap` and the key of its tileset file, for the importers and for a game that makes a level in code. The tileset file and its loader are those of [ADR-0378](0378-tileset-file-of-the-engine.md) (`TilesetLoader.read` without the image, `load` into a group under the key of the file, `TilesetDefinition.apply`).

## Decision

1. **The tilesets read with the level.** `LevelReader.load(Resources, ResourceKey, Schema, ValuesCheck)` reads the tileset file of each tile layer through a `TilesetLoader` over the same resources and the same `JsonReader`; a new overload `LevelReader.read(JsonValue root, Schema properties, ValuesCheck check, TilesetLoader tilesets)` does the same from a parsed document, for a caller that holds the root (the editor). `read(JsonValue, Schema, ValuesCheck)` is unchanged: it reads no tileset and leaves the tiles unchecked. Each tileset file is read once per reading, by `TilesetLoader.read`, without its image.
2. **The checks and their place.** A tile index at or above the number of tiles of its tileset, and a tile flipped on its diagonal (`d`) when the cells of its tileset are not square, are refused at their row (`$.layers[i].rows[ty]`, parameter `layers.rows`) with the column, the tile and the tileset named (`Tile 7 at tx 2 outside the tileset levels/tiles.json of 6 tiles`). The first tileset read gives the cell size of the level; a tileset of another cell size is refused at the `tileset` of its layer, both sizes and both keys named. A tileset file that is missing or not valid raises the error of its loader (`ResourceException` of its key, or a `DefinitionException` located in that file), not relocated in the level.
3. **`LevelMaps`.** A final class of the root package: `LevelMaps.create(Level level, SheetGroup group, Resources resources)`, `getNames()`, `getMaps()`, `getMap(String name)` and `close()`. `create` reads each tileset file once and checks the whole model before any sheet enters the group: the cell sizes are one, every tile is inside its tileset, a diagonal flip has square tiles, the image of each tileset the group does not hold exists, and the extent of the level in meters (`width * tileSize`, `height * tileSize`) is finite; a refusal of the model is an `IllegalArgumentException` naming the layer, the row and the column, since a model has no place in a file. It then loads each tileset once into the group (`TilesetLoader.load`, those the group already holds first, so that a held sheet that differs from its file is refused before a sheet enters), creates one `TileMap` per tile layer over the sheet of its tileset with the size of the level, applies the tileset file to its `Tileset`, places it at the origin with the tile size of the level and sets its cells and orientations. The maps are in the order of the layers, each with the name of its layer; each holds its own handle on the group; the caller owns them and closes them, one by one or with `close()`. No render layer is set: the game chooses them.
4. **A failed creation.** Nothing is added to the group and no map is created when a check fails or a tileset file, its rules file or its image is missing. An image that cannot be decoded, or whose grid does not fit, fails while its sheet enters the group: the sheets of the tilesets loaded before it stay there, where a new creation reuses them, released with the group. `SheetGroup` has no removal of a sheet, and decoding every image before the first sheet enters would duplicate the loading of the group; a removal is left to an engine change request if a game needs it.
5. **A tile layer from a map.** `TileLayer.of(String name, ResourceKey tileset, TileMap map)` reads the size, the tiles and the orientations of an open map (`IllegalStateException` for a closed one); the tileset of the map is not read, the layer names the tileset file it is given. A map created by `LevelMaps`, written to a layer and created again gives an equal layer.
6. **The example.** The example level of batch 3 names the tileset file of batch 1, `tilemap/tileset/meadow.json`, served under the same resource root; `LevelFileExample.run(Resources, ImageCache)` reads the level with its tileset, creates its map, draws it into a `CommandBuffer` (one command per tile) and gives what it drew in a nested record `Drawn`.

## Options considered

### Where the tiles are checked (decision 11)

- **At reading, with the tileset files (A, chosen by the owner).** Each refusal at its row, before any image; the editor and `validate` read a level headless.
- **Only when the maps are created.** The error would have no place in the file; rejected by the page.

### The details of batch 4 (owner decision of 2026-12-12: the agent chooses the most reasonable reversible option)

- **A fourth parameter of `read`** (chosen) rather than a change of the three-parameter `read`: the edit documents of `edit-live` (batch 8, run beside this batch) and a check of the file alone keep it as it is.
- **`create(Level, SheetGroup, Resources)`** (chosen, the name the page proposes) rather than taking a `TilesetLoader`: a game holds its resources; the default JSON limits apply to the tileset files, as to the level.
- **A final class with getters** (chosen) rather than a public record such as `TiledLayers`: no caller builds one; the maps come only from `create`.
- **The cell size of the first tileset read** (chosen) as the size of the level, the second refused at its layer: the level names no cell size of its own.
- **The checks of `create` repeated on the model** (chosen), even when the level was read with its tilesets: a model made in code or by an importer was never read; each file is read twice by `create` (once checked, once loaded), a small cost against a failed creation that adds nothing.

## Consequences

- **Positive consequences:**
  - a tile outside its tileset is refused at its row with the file, the line and the path, in the game and in the tools;
  - a game gets its maps from a level in one call, a tileset shared by layers and levels loaded once;
  - an importer or a game makes a tile layer from a map it built.
- **Costs / constraints:**
  - `LevelReader.load` now needs the tileset files of the level among its resources;
  - a tileset image that fails to decode after another tileset was loaded leaves that tileset's sheet in the group (decision 4).
- **Impact on modules and APIs:** `level` gains `LevelMaps` and `TileLayer.of`, the overload `LevelReader.read(JsonValue, Schema, ValuesCheck, TilesetLoader)`, and test dependencies on the `graphics` test JAR (`PngWriter`) and `test-support` (`RecordingBackend`); no new main dependency (`SheetGroup` and `SheetGrid` come through `tilemap`).
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `LevelTilesetsTest` (the tilesets read once, every refusal at its place, the errors of a tileset file, `load`), `LevelMapsTest` (every encoding case of a cell in a map, the placement, the tileset applied, a shared tileset loaded once, two tilesets, each failed creation adding nothing, the extent, a map written to a layer and back equal, the refusals), `LevelReaderTest.testLoad` given its tileset, `LevelFileExampleTest.testDrawn`;
  - plain Java over `core`, `resources` and `tilemap`, no new Java API: built by the Android verification job as before.

## Validation

Accepted on 2026-12-12: decision 11 is the option the owner took on [`level-format.md`](../features/level-format.md) that day; the names and the details of decisions 1 to 6 are taken by batch 4 under the owner decision of 2026-12-12 and reviewed in its pull request.
