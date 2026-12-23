# ADR-0475 — One type for the maps of a loaded level, and an impassable goal is no error

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of OQ-280 to OQ-322: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-MAP-010`, `REQ-MAP-011`, `REQ-MAP-015`, `REQ-PATH-002`; kept: `REQ-MAP-004`, `REQ-MAP-013`, `REQ-PATH-001`, `REQ-PATH-003`, `REQ-DEF-002`
- Open questions resolved: `OQ-286`, `OQ-290`
- Supersedes / superseded by: supersedes in part [ADR-0136](0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) decision 4 (`TiledMapLoader.loadLevel` and `TiledLevel`), [ADR-0182](0182-several-tile-layers-of-a-tiled-map.md) decisions 1 and 6 (the members of `TiledLayers`; `loadLevel` kept), [ADR-0236](0236-tile-map-extensions-batch-2-animated-tile-signatures-clock-and-chunks.md) decision 1 (`TiledLayers.update`), [ADR-0264](0264-tile-map-extensions-batch-5-ldtk-tile-layers-and-tilesets.md) decision 1 (the members of `LdtkLevel`), [ADR-0380](0380-level-module-and-the-level-file.md) decision 9 (`LevelWriter.write` static), [ADR-0381](0381-tile-maps-of-a-level.md) decision 3 (the getters of `LevelMaps`) and [ADR-0462](0462-map-loaders-hardened-level-lookups-and-loader.md) decisions 9 and 13 (`update` and `hasMap` on `LdtkLevel` and `LevelMaps`); changes a rule of [`game-ai.md`](../features/game-ai.md), "Errors", that ADR-0462 had kept

## Context

A level read from a file was a `TiledLevel`, a `TiledLayers`, an `LdtkLevel` or a `LevelMaps`, each with its names, its maps and the same four methods written again (MAP-3). `GridPathFinder.find` threw for a goal cell that is impassable, where `search` toward an area answered `SearchResult.NONE` (MAP-9): a click on a wall, or a building finished meanwhile, is a normal event of a game. Two findings were left as to-dos: a writer of levels unlike the two other writers of the engine (MAP-12), and the step of a preload that makes a whole map, never measured (MAP-24).

## Decision

### The maps of a level (`OQ-290`)

1. **`MapLayers`** (`tilemap`), a final class, holds the tile maps of a loaded level and the names of their layers, from the bottom one: `getNames()`, `getMaps()`, `hasMap(name)`, `getMap(name)`, `update(stepSeconds)`, `close()`. The three loaders give it: `TiledLayers.layers()`, `LdtkLevel.layers()`, `LevelMaps.getLayers()`. A game updates, looks up and closes its maps by one code, whatever the format of the file.
2. **The results keep what is theirs only**: `TiledLayers(layers, objects)` its objects, `LdtkLevel(layers, objects)` its entities and their lookups, `LevelMaps` the marks of each layer. The six members above are no longer on them.
3. **`TiledLevel` and `TiledMapLoader.loadLevel` are removed.** `loadLayers` gives the same and more, for a map of one tile layer too. `loadLevel` refused a second tile layer, `loadLayers` accepts it; `load`, which gives one map without objects, still refuses it.

### Path finding (`OQ-286`)

4. **An impassable goal is a goal that cannot be reached.** `GridPathFinder.find` answers `false` with the path emptied, without searching, and abandons a search in progress as any `find` does. A goal out of the grid is still an `IllegalArgumentException`, `Goal is out of the grid: x, y`. An impassable start is still refused, by `find` and by `search`.

### To-dos of the review

5. **`LevelWriter` is an object** with one reused `JsonWriter`, as `TilesetWriter` and `TileBlocksWriter`: `new LevelWriter().write(level)`, by one thread at a time. The bytes written are the same.
6. **The preload of a level keeps one tile map per step** (MAP-24): measured below, it needs no cut.

## Measurements

Longest `LevelPreload.update()` of a preload, in CPU time of its thread, two runs, JDK 21, 4 processors loaded by other builds; one tile layer, every cell filled:

| Level | First preload (ms) | Median (ms) |
|---|---|---|
| 212 × 15, the largest engine level of the showcase | 12.9 / 12.7 (class loading and cold code included) | 0.5 / 0.3 |
| 256 × 256 | 4.9 / 6.2 | 3.9 / 1.0 |
| 512 × 512 | 17.8 / 3.1 | 3.1 / 2.4 |
| 1,000 × 1,000 | 7.8 / 11.3 | 9.7 / 10.1 |
| 1,000 × 1,000 with marks | 9.8 / 13.4 | 9.2 / 11.3 |
| 2,048 × 2,048 | 40.7 / 48.2 | 40.4 / 41.8 |
| 2,048 × 3,900 (a file of 15.6 MiB) | 77.6 / 81.5 | 77.2 / 79.5 |

A map of one million cells, some 300 times the largest level shipped, stays under the 16.7 ms of a step; a stall starts between one and four million cells. A level file cannot reach `TileMap.MAX_CELLS` with the default reader: a cell takes at least 2 bytes, and a document at most 16 MiB, so about 8 million cells.

## Details chosen by the batch

- No delegate is kept on the three results: one way to reach a map. The cost is a longer call, `maps.getLayers().getMap(name)`.
- `layers()` on the two records, `getLayers()` on the class `LevelMaps`.
- `MapLayers` has a public constructor, for `level` and for a game that makes its maps itself. It copies both lists and refuses a `null`, a `null` element and another number of names than of maps.
- A repeated name gives the first map; an unknown one is `No tile layer: <name>` for the three formats (`No tile map: ` for LDtk before). An invalid step is refused even without a map.
- `GridPathFinder.getClosedCount()` is `0` after an impassable goal.

## Options considered

- **Keep the four types** (option B of `OQ-290`). Not taken by the owner.
- **An interface implemented by the four results.** Rejected: it would keep four copies of the same methods.
- **Remove `find`, or keep its refusal** (options B and C of `OQ-286`). Not taken: each caller would build a goal area of one cell, or check the cell first.
- **Explore the reachable area before answering an impassable goal.** Rejected: the answer is known.
- **A tile map made over several steps by the preload.** Not done: no level of a game needs it.

## Consequences

- **Positive consequences:** one lookup, one update and one close for the maps of a level of any format; a click on a wall is answered by `false`.
- **Costs / constraints:** every caller of the six members and of `loadLevel` changes, and a game that relied on `loadLevel` to refuse a second tile layer checks the number of maps itself.
- **Impact on modules and APIs:** `tilemap`, `level`, `pathfinding`; `composition`, `edit-live`, `editor`, `editor-swing`, `examples` and `showcase` follow. No file format changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** new: `MapLayersTest`, `LevelWriterTest.testReused`, `GridPathFinderTest.testImpassableGoal`, `GridAreaSearchTest.testImpassableGoalAbandons`; `TiledLevelTest` is now `TiledObjectsTest`, through `loadLayers`. Example `GridPathExample.moveTo`, a click on the water. No JDK API is added.

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. The finding MAP-24 is closed by its measurement, taken by a test that is not in the build; one cold run of 512 × 512 passed a step (17.8 ms), and Android was not measured.

Left: `GridDistances.compute` still refuses an impassable target ([ADR-0141](0141-grid-distance-map-in-a-pathfinding-module.md) decision 3, `REQ-PATH-001`), since `OQ-286` names `GridPathFinder.find` only.
