# Feature: tiling learnt from maps, and blocks of tiles

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game whose levels are drawn from a large tileset without rules: learn from the existing maps which tiles go side by side, fill a drawn shape with them so that every pair of neighbours was seen somewhere, the same result for the same seed, and say where nothing fits; and keep groups of tiles cut from the maps as blocks with named sides). The auto-tiling of today shapes a terrain from rules written by hand ([ADR-0089](../decisions/0089-tile-map-auto-tiling-destroy-and-tile-changed-listener.md), [ADR-0275](../decisions/0275-tile-map-extensions-batch-8-auto-tiling-of-an-area-and-placement.md), [ADR-0318](../decisions/0318-terrain-transitions-in-the-auto-tiling-rules-and-the-bog-and-bone-ground.md)); this page learns the pairs instead. The choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision).

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `tilemap`, `level` (the blocks file, since [ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md)), `examples`
- Requirements: `REQ-MAP-024` (the tiling learnt), `REQ-MAP-025` (blocks); kept: `REQ-MAP-002`, `REQ-MAP-007`, `REQ-MAP-012`, `REQ-MAP-021` to `REQ-MAP-023`, `REQ-DET-001`
- Applicable ADRs: [ADR-0089](../decisions/0089-tile-map-auto-tiling-destroy-and-tile-changed-listener.md) and [ADR-0275](../decisions/0275-tile-map-extensions-batch-8-auto-tiling-of-an-area-and-placement.md) (the change path of a cell, the listener, the order of the visits), [ADR-0229](../decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) (orientations), [ADR-0078](../decisions/0078-ecs-world-random-source-seed-and-reseeding.md) (a seeded random source), [ADR-0380](../decisions/0380-level-module-and-the-level-file.md) (the encoding of rows of cells), [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) (determinism)
- Open questions involved: none
- Editor impact: a new engine format `lionengine.blocks` with its schema (exported by `schema`, checked by `validate`, round tripped); the brush and the blocks palette of the level tab use this page in [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md)

## Objective

A level designer draws a shape, the ground, a slope, a hole, a ceiling, and the tiles are found: from the maps already drawn with the tileset, the engine knows which tile may stand right of and above which other, and fills the shape with tiles whose collision is the one drawn and whose every pair of neighbours, inside the shape and on its border, was seen in those maps. The same shape, maps and seed always give the same tiles; the cells where nothing fits are named. And groups of tiles cut from the maps (a tree, a bridge, the corner of a castle) are kept as blocks, put with one click, whose sides carry names that tell which blocks meet.

## Out of scope

Pairs seen along a diagonal, or patterns larger than two cells (a pattern of 3 by 3, the "overlapping" form of wave function collapse); learning from pictures rather than maps; a tile chosen for its look beyond the pairs seen; the random levels made of blocks and checked by jumps (a later page); turned or mirrored blocks; the editor's brush and palette ([`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md)).

## Expected behavior

### Values, classes and pairs

- **A value** is what a cell holds: a tile with its orientation, or empty. Two cells with the same tile and another orientation hold two values.
- **The class of a value** is its collision as the collision sees it, its orientation applied: empty; full; one-way; sided with its solid sides; slope with its two heights (each, a sided slope with its sides); the marks of its tile ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md)). Two values of one class are interchangeable for the collision. The classes of a tileset are numbered by the engine in a fixed order (empty first, then in the order of the first value of each class by tile then orientation).
- **Learning** (a starting point: `TileAdjacency`): from one or more maps of one tileset (another tileset refused), every pair of neighbours of a row (the left value, the right value) and of a column (the lower value, the upper value) is counted; a neighbour outside a map counts nothing. Learning is additive (a second map adds its counts); the pairs and their counts are read back, for the assistant of an editor.

### Filling a shape (`REQ-MAP-024`)

- **Inputs.** A map of the tileset learnt; the cells to fill (a rectangle of the map and a mask of its cells, or every cell of the rectangle); for each cell to fill, the class it must have or any class; the adjacency; a seed. Cells outside the cells to fill are never changed; they constrain their neighbours inside.
- **The fill.** Each cell to fill takes a value of its class such that every pair with its four neighbours, inside or outside, was seen. The batch implements a constraint propagation: the candidates of each cell are the values of its class seen at least once; a candidate without a seen partner among the candidates of a neighbour (or with the fixed neighbour outside) is removed; the cell with the fewest candidates is decided next (ties: the lowest row, then the lowest column, from the bottom-left), its value drawn among its candidates with a weight of its count, by the seeded random source of `core` ([ADR-0078](../decisions/0078-ecs-world-random-source-seed-and-reseeding.md)); a contradiction (a cell left with no candidate) undoes the last choices, up to a bound the batch sets and records (a starting point: ten times the cells to fill).
- **Where nothing fits.** A cell left without a seen value, once the bound is reached, takes the value of its class with the fewest unseen pairs with its decided neighbours (ties: the larger count, then the seeded order), and is reported with its unseen pairs (decision 1). A class no value has (a class drawn that the tileset lacks) leaves its cells unchanged and reports them.
- **The result** (a starting point: `TileFillResult`): the cells changed, the cells reported, for each its unseen pairs. The same map, cells, classes, adjacency and seed give the same values and the same report on every platform.
- **Effects.** Every change goes through the path of `set`: the collision at once, the chunks baked again, the tile-changed listener told of each real change in the order of the visit (rows from the bottom, each from the left), as `autoTile` does ([ADR-0275](../decisions/0275-tile-map-extensions-batch-8-auto-tiling-of-an-area-and-placement.md)); a change from the listener refused.
- **Refusals.** A rectangle outside the map, a mask of another size, a class out of range, a map of another tileset, a closed map: `IllegalArgumentException`, `IndexOutOfBoundsException` or `IllegalStateException` as `autoTile`, nothing changed.
- **Cost.** An editor operation, not a per-frame one: it may allocate its working arrays per call. The time of a fill of 32 by 32 cells is measured and recorded in the ADR (no budget).
- **Measured on the showcase** (the acceptance of the page): the batch learns each tile layer of the levels of the showcase that have one tileset per layer (Fox Hop's meadow, Grim Hollow's hollow, Bog and Bone's crossing and barrows), erases ten rectangles of 8 by 8 cells at fixed places, fills them with the classes of the erased cells and the seed `1`, and records in its ADR the share of cells reported and the share of cells equal to the original (a probe of the batch, not a kept test: `tilemap` does not read the showcase).

### Blocks (`REQ-MAP-025`)

- **A block** (a starting point: `TileBlock`) is a rectangle of values cut from a map (a name, its width and height, its values row by row from the bottom, empty values included) with its own marks per cell when cut with marks, and a name per side (`left`, `right`, `top`, `bottom`, each optional): two blocks meet on two sides of the same name.
- **Cut and put.** A block is cut from a map (and its marks) at a rectangle, and put into a map at a cell: every cell of the rectangle takes the value of the block, empty included, and the own marks of the block when the map has marks; through the path of `set` (one notification per real change, in the order of the visit); a rectangle outside the map refused.
- **A blocks file** `"format": "lionengine.blocks"`, version `1`, read and written by `level` (by `tilemap` until [ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md)) with the errors of `REQ-DEF-002`: the key of its tileset file (`tileset`), and `blocks`, a list of blocks, each `name` (unique, `1` to `64` characters), `rows` in the encoding of the level file (`.` empty, the tile then the letters `d`, `h`, `v` of its orientation, [ADR-0380](../decisions/0380-level-module-and-the-level-file.md)), `marks` rows (optional, as the marks of a tile layer) and `sides` (optional, a member per named side). A tile outside the tileset, rows of unequal lengths, a duplicate name: refused at their place. The encoding of a row is the one of the level file, by the one encoder of `level` (`TileRows`).

## Envisaged APIs / contracts

Starting points, in `tilemap`: `TileAdjacency` (`learn(map)`, `getCount(...)`), `TileClasses` (the classes of a tileset), `TileFill` (`fill(map, area, mask, classes, adjacency, seed, result)`), `TileFillResult`, `TileBlock`; in `level` (ADR-0462), `TileBlocks` with `TileBlocksLoader` and `TileBlocksWriter` (`FORMAT`, `VERSION`, `getSchema()`). `TileMap` gains no method (the work in helpers, as `TileAutoTiling`).

## Batches (order)

1. **Tiling learnt and blocks** (`REQ-MAP-024`, `REQ-MAP-025`). Depends on [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) batch 1 (sides and marks in the classes) and, in the order of the dispatch, on [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md). Files to read: this page; `tilemap` `TileAutoTiling`, `TileMap` (`set`, `autoTile`, the listener), `TileOrientation`, `TilesetLoader` and `TilesetWriter` (the shape of a format of `tilemap`), `TileMarks`; `core` `RandomSource`; `level` `TileRows` (the encoding of rows); the example `AutoTileAreaExample`. Acceptance: the tests below; the measure of the showcase recorded; the example `LearntTilingExample` (a map learnt, a hole filled, a block put). Model: Opus, effort high.

## Lifecycle and concurrency

Runtime thread for the map operations (they change the map); learning reads maps on the same thread. An adjacency and a block own nothing to close.

## Units and Android/DEX compatibility

Cells. No new Java API or dependency; `tilemap` is built and tested by the Android verification job.

## Dependencies

`tilemap` on `core` (the random source); `level` on `tilemap`, and on `physics` for the names of the sides of a blocks file (ADR-0462); no new module.

## Tests

- Unit tests: the classes of a tileset (orientation applied to slopes and sides); learning (counts, additivity, another tileset refused); each refusal of a fill and of a blocks file; a block cut, put and read back; the blocks file written then read again.
- Integration tests: a map learnt, a part erased then filled: every pair of neighbours of the filled cells, inside and on the border, was seen in the source; the same seed twice gives the same map and report, another seed may differ; a class the tileset lacks reported; a shape where nothing fits reported with its unseen pairs; the cells outside never changed; the listener told of each change in order.

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **Where nothing fits (decision 1).** A: the cell takes the value of its class with the fewest unseen pairs and is reported, so the shape is always filled and the editor marks it in red. B: the cell is left empty and reported. **Recommended: A** (the designer sees the nearest tile and fixes one cell).
2. **Blocks (decision 2).** A: a format of their own, `lionengine.blocks`, a list of named blocks over one tileset, their sides named. B: one level file per block. **Recommended: A** (a palette of a hundred blocks is one file, and a block is no level: no objects, no properties).

## State (2026-12-17)

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 is done ([ADR-0434](../decisions/0434-tiling-learnt-from-maps-and-blocks-of-tiles.md), which records the final names, the details the batch fixed and the measure on the showcase): `TileClasses`, `TileAdjacency`, `TileFill` and `TileFillResult`, `TileBlock`, `TileBlocks`, `TileBlocksLoader` and `TileBlocksWriter` in `tilemap`, the format `lionengine.blocks` registered by `EngineExtension`, and the example `LearntTilingExample`. The fill takes one array of classes per cell of a rectangle, `TileFill.ANY` and `TileFill.KEEP` standing for the mask of the "Envisaged APIs" (ADR-0434 decision 3). Not verified by this batch: the Android device run (no new Java API; `tilemap` is built by the Android verification job).

2026-12-22, review ([ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md)): `TileBlocks`, `TileBlocksLoader` and `TileBlocksWriter` are in the module `level`, beside the one row encoding they share with the level file; `TileBlock` stays in `tilemap`; `TileBlocks.find(name)` gives `null` for an unknown name. The file format is unchanged; a refused cell has the message of the level file.

## Acceptance criteria

- [x] Requirements covered (`REQ-MAP-024`, `REQ-MAP-025`).
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `LearntTilingExample`, its rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Tile maps" area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (the device tests `TileMapTest.testLearntClasses`, `testLearntAdjacency`, `testLearntFill` and `testBlocks` on the API 26 emulator, 2026-12-18).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 525
phase: 6
modules: `tilemap`, `level`, `examples`
requirements: REQ-MAP-024, REQ-MAP-025
batches: 1
done: 1 (2026-12-17, ADR-0434)
remaining: none
-->
