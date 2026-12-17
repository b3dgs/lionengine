# ADR-0434 — Tiling learnt from maps and blocks of tiles

- Status: ACCEPTED
- Date: 2026-12-17
- Decision makers: owner (decisions 1 and 2 of [`learnt-tiling-and-blocks.md`](../features/learnt-tiling-and-blocks.md), answer "Accept all A" of 2026-12-17) and agent (the names and the details below that the page leaves to its batch 1), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-MAP-024`, `REQ-MAP-025`; kept: `REQ-MAP-002`, `REQ-MAP-007`, `REQ-MAP-012`, `REQ-MAP-021` to `REQ-MAP-023`, `REQ-DEF-002`, `REQ-EDIT-002`, `REQ-DET-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

A level drawn from a large tileset without auto-tiling rules needs the tiles found from the maps already drawn: which tile may stand right of and above which other, a drawn shape filled so that every pair of neighbours was seen, the same tiles for the same seed, and the cells where nothing fits named; and groups of tiles kept as blocks with named sides. [`learnt-tiling-and-blocks.md`](../features/learnt-tiling-and-blocks.md) states the behaviour and the two owner decisions (option A of each: where nothing fits, the value of the class with the fewest unseen pairs, reported; blocks in their own format `lionengine.blocks`). This ADR records batch 1, which implements the page in `tilemap`, registers the format in `editor` and adds the example `LearntTilingExample`.

## Decision

1. **Values and classes.** A value is `tile * 8 + orientation` (`TileClasses.valueOf`, `tileOf`, `orientationOf`, `valueAt(map, tx, ty)`), `-1` the empty value (`TileClasses.EMPTY_VALUE`, `TileMap.EMPTY`). `TileClasses(tileset)` is a snapshot of the collision of the tileset when created (a later `setCollision` is not seen; a new `TileClasses` is): the class of a value is its `TileCollision`, its slope heights (swapped by `FLIP_HORIZONTAL`, as the slope query does), its sides (flipped horizontally the same way) and the marks of its tile; the vertical and diagonal bits change nothing, as in the queries. Class `0` (`TileClasses.EMPTY`) is the empty value and every tile of collision `EMPTY` without sides or marks (a cloud and the sky are interchangeable for the collision); the other classes are numbered by their first value, by tile then orientation. Getters give the collision, the two heights, the sides and the marks of each class.
2. **Learning.** `TileAdjacency(classes)` counts the pairs of each map given to `learn(map)` (a map of another tileset, by its id and tile count, refused with `IllegalArgumentException`): `HORIZONTAL` (left value, right value) and `VERTICAL` (lower value, upper value), empty values included, a neighbour outside the map counting nothing. Counts add up over maps and saturate at `Integer.MAX_VALUE`. `getCount(direction, first, second)`, `getSeen(value)` (the times a value was one side of a pair) and the list of pairs in the order first seen (`getPairs`, `getPairFirst`, `getPairSecond`, `getPairCount`) are read back for the assistant of an editor.
3. **The fill signature.** `new TileFill(adjacency).fill(map, tx, ty, width, height, cellClasses, seed)` returns a `TileFillResult`. The page's mask and per-cell classes are one array of `width * height` entries, rows from the bottom: a class, `TileFill.ANY` (`-1`, any class) or `TileFill.KEEP` (`-2`, the cell is not filled and constrains its neighbours, the mask of the page). The rectangle must lie inside the map (`IndexOutOfBoundsException`, as `autoTile`); a size not positive, classes `null`, of another length or out of range, a map of another tileset: `IllegalArgumentException`; a closed map: `IllegalStateException`; nothing changed in each case.
4. **The search.** The candidates of a cell are the values of its class seen at least once, minus those without a seen pair with a fixed neighbour; arc consistency (AC-3) over bit sets removes a candidate without a seen partner among the candidates of a neighbour; the next cell decided has the fewest candidates (ties: the lowest index, rows from the bottom then from the left), its value drawn with the weight of its seen count by the `RandomSource` of `core` seeded with `seed` (`Math.floorMod(nextLong(), total)`). A contradiction undoes the last choice (a trail of removed candidates) and removes the value tried; the bound is `TileFill.BOUND` (`10`) times the cells to fill, counted as choices undone (`getUndone()`).
5. **Where nothing fits (owner decision 1).** When the bound is reached, or the first propagation leaves a cell without candidate, the fill starts again from the first candidates in a relaxed pass (`isRelaxed()`), the same random source going on: each step decides the cell with the fewest candidates left (forward checking only, nothing undone) by the same weighted draw; once every undecided cell is left without a candidate, the lowest of them takes the value of its class with the fewest unseen pairs with its decided and fixed neighbours (ties: the larger seen count, then a seeded draw among the equal ones). Every filled cell with an unseen pair is reported with its unseen sides as a `TileSides` mask (`LEFT`, `RIGHT`, `BOTTOM`, `TOP`, neighbours inside the map only). A cell whose class has no seen value is left unchanged and reported as unfilled (`isUnfilled(i)`), its sides `0`.
6. **Effects.** The values are applied through `TileMap.set` in the order of the visit (rows from the bottom, each from the left), one notification per real change; `getChanged()` lists the cells really changed. A call from the tile-changed listener is refused by the first `set` (`IllegalStateException`) before any change, as `autoTile`.
7. **Blocks.** `TileBlock` is immutable: a name (`1` to `TileBlock.MAX_NAME` = `64` characters), width, height, the values rows from the bottom (`-1` empty, other values `tile * 8 + orientation`), its own marks (all `0` stored as none) and a name per side (`withSide(TileSides.LEFT, name)`, `null` to clear, `1` to `64` characters). `meets(side, other)` is true when the side and the facing side of the other block carry the same name (right meets left, top meets bottom). `TileBlock.cut(name, map, marks, tx, ty, width, height)` reads a rectangle of a map (and its own marks when `marks` is not `null`); `put(map, marks, tx, ty)` checks every tile and orientation first (`TileCells.checkTile`, `checkOrientation`), then sets each cell through `set` and, when `marks` is not `null`, writes the own marks of the block, `0` for a block without marks. `TileBlocks(tileset key)` holds blocks in order, a name given twice refused.
8. **The blocks file (owner decision 2).** `"format": "lionengine.blocks"`, `"version": 1`, `tileset` (a resource key, required), `blocks` (a list, default empty), each `name` (required), `rows` (required, at least one), `marks` (optional, as many rows as `rows`) and `sides` (optional: `left`, `right`, `top`, `bottom`, each optional). A row is encoded as a row of the level file ([ADR-0380](0380-level-module-and-the-level-file.md)): cells separated by one space, `.` for empty, the tile then the letters `d`, `h`, `v`; a marks row as the marks of a tile layer ([ADR-0424](0424-tile-sides-steep-slopes-cell-marks-and-the-ground-probe.md)): `.` or lower-case hexadecimal, at most 8 digits, the first not `0`. The codec is written again in `tilemap` (`TileBlockRows`; `level` depends on `tilemap`), `level` unchanged. `TileBlocksLoader(resources).load(key)` reads the tileset file through `TilesetLoader.read` (no image loaded) to check the tiles and the diagonal flip on tiles that are not square; a row of another width, an invalid cell or mark, a tile outside the tileset or a diagonal flip on such tiles (`"At tx N: ..."`) is a `DefinitionException` at its row; a name given twice at the name of the second block; the schema is closed (`getSchema()`, an unknown member refused). `TileBlocksWriter.write(blocks)` writes `blocks` only when not empty, `marks` only for a block with marks and `sides` only when one is named, in the order left, right, top, bottom.
9. **The editor.** `EngineExtension` registers `lionengine.blocks` with its schema; its reader loads the file from the resource root of the file, a missing tileset file an error at the member that names it (`KeyErrors`).

## Measure on the showcase

A probe of the batch (not kept: `tilemap` does not read the showcase) learnt every map of each game per tile layer, erased ten rectangles of 8 by 8 cells at fixed places (two rows of five spread over the map, or one row of ten for a map 90 cells wide or more), filled each with the classes of its erased cells and the seed `1`, on JDK 21, one thread:

| Game / layer | Cells reported | Cells equal to the original | Choices undone | Mean time of a fill of 8 by 8 | Fill of 32 by 32 (best of 5) |
|---|---|---|---|---|---|
| Fox Hop meadow / tiles | 0 % | 99.84 % | 0 | 0.45 ms | (map too small) |
| Grim Hollow / ground | 0 % | 14.22 % | 1 | 1.44 ms | 10.21 ms |
| Grim Hollow / things | 0 % | 77.81 % | 11 | 0.18 ms | 3.11 ms |
| Grim Hollow / tops | 0 % | 93.28 % | 0 | 0.09 ms | 2.49 ms |
| Bog and Bone / ground (crossing and barrows) | 0 % | 19.53 % | 0 | 0.23 ms | 6.47 ms |
| Bog and Bone / water | 0 % | 99.38 % | 0 | 0.06 ms | 0.42 ms |
| Bog and Bone / mountains | 0 % | 99.53 % | 0 | 0.02 ms | 0.23 ms |
| Bog and Bone / forest | 0 % | 99.38 % | 0 | 0.03 ms | 0.31 ms |

No fill needed the relaxed pass. A low share equal to the original (ground layers) means many interchangeable tiles of one class, all of their pairs seen. Learnt from the crossing only and filling the barrows: ground 0 % reported, water 0 %, mountains 3.13 % (20 of 640 cells, 2 relaxed fills), forest 6.25 % (40 of 640, 2 relaxed fills).

## Options considered

- **The signature of the page (`fill(map, area, mask, classes, adjacency, seed, result)`).** Rejected for one array of classes with `ANY` and `KEEP`: the mask and the classes always go together, the adjacency is given once to `TileFill`, and a result created per call is the editor cost the page allows.
- **A rectangle clipped to the map.** Rejected: `autoTile(tx, ty, width, height)` clips, but a fill outside the map is a caller error the page lists as a refusal.
- **Distinct classes for the tiles without collision.** Rejected: the page defines the class as the collision seen; a sky and a cloud are interchangeable for it, and the pairs tell which goes where.
- **Unbounded backtracking.** Rejected: the time of an editor operation must stay bounded; the relaxed pass keeps the shape filled (owner decision 1).
- **One encoder of rows shared with `level`.** Left to a later change, as the page states.

## Consequences

- **Positive consequences:** a shape drawn as collision is filled with tiles whose pairs were all seen, the same for the same seed, in milliseconds on the showcase maps; blocks cut from maps are kept in one file per palette, with named sides.
- **Costs / constraints:** `TileClasses` is a snapshot: a tileset changed after it needs a new one, and an adjacency learnt over it. Pairs along diagonals are not learnt (out of scope). The fill allocates its working arrays per call.
- **Impact on modules and APIs:** `tilemap`: `TileClasses`, `TileAdjacency`, `TileFill`, `TileFillResult`, `TileBlock`, `TileBlocks`, `TileBlocksLoader`, `TileBlocksWriter` (public); `TileMap` unchanged. `editor`: `EngineExtension` registers `lionengine.blocks`. No dependency added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `TileClassesTest`, `TileAdjacencyTest`, `TileFillTest`, `TileFillSearchTest`, `TileBlockTest`, `TileBlocksLoaderTest`, `TileBlocksSchemaContractTest`, the editor registry and schema command tests, the example `LearntTilingExample` with `LearntTilingExampleTest`; `int`, `long` and bit arithmetic, `java.util` collections only (no API beyond those `tilemap` uses on Android).

## Validation

Batch 1 of [`learnt-tiling-and-blocks.md`](../features/learnt-tiling-and-blocks.md).
