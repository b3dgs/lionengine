# Tiling learnt from maps, and blocks of tiles

The engine learns from finished maps which tiles stand side by side, fills a drawn shape with tiles whose every pair of neighbours was seen, and keeps groups of tiles cut from the maps as blocks with named sides. It needs no rule written by hand, which the auto-tiling of [`tile-map.md`](tile-map.md) does.

- State: Available
- Modules: `tilemap`, `level` (the blocks file)
- Requirements: `REQ-MAP-024`, `REQ-MAP-025`
- Decision records (the reasons, opened by number): ADR-0078, ADR-0089, ADR-0229, ADR-0275, ADR-0380, ADR-0424, ADR-0434, ADR-0462

## What it does

- A level designer draws the ground, a slope, a hole or a ceiling as a collision; the engine finds the tiles, the same for the same map, shape and seed, and names the cells where nothing fits.
- A tree, a bridge or the corner of a castle is put with one call, and its named sides tell which blocks meet.
- The editor uses both: the brush and the blocks palette of [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md).

## Rules

### Values and classes

- A value is a tile with its orientation, `tile * 8 + orientation`, or empty, `-1` (`TileClasses.EMPTY_VALUE`).
- The class of a value is its collision with the orientation applied: the `TileCollision`, the two heights of a slope, the solid sides, and the marks of its tile. A horizontal flip swaps the heights and the sides; the other flips change nothing.
- The class `0` (`TileClasses.EMPTY`) is the empty value and every tile of collision `EMPTY` without sides nor marks. The other classes are numbered in the order of their first value.
- `TileClasses` is a snapshot of the tileset: a collision changed later needs a new one.

### Learning

- `TileAdjacency.learn(map)` counts the pairs of neighbours of a map: `HORIZONTAL` (left, right) and `VERTICAL` (lower, upper), empty values included. A neighbour outside the map counts nothing. The counts of several maps add up and stop at the largest `int`.
- A map of another tileset, by its id and its tile count, is refused.
- The pairs are read back in the order first seen, with their counts; `getSeen(value)` is the number of cells of the learnt maps with this value.

### Filling a shape

- `TileFill.fill(map, tx, ty, width, height, cellClasses, seed)`: one entry per cell of the rectangle, rows from the bottom: a class, `TileFill.ANY` (`-1`, any class) or `TileFill.KEEP` (`-2`, the cell stays and constrains its neighbours). The cells outside are never changed and constrain the fill.
- The candidates of a cell are the values of its class seen at least once. One without a seen pair among the candidates of a neighbour, or with a fixed neighbour, is removed. The cell with the fewest candidates, from two on, is decided next, on a tie the lowest row then the lowest column. Its value is drawn with the weight of its seen count by the `RandomSource` of `core`.
- A contradiction undoes the last choices, at most `10` times the cells to fill (`TileFill.BOUND`; `getUndone()`).
- Where nothing fits within the bound, the fill starts again in a relaxed pass that undoes nothing (`isRelaxed()`): it decides the cells that have candidates in the same way, then gives the first cell without a candidate the value of its class with the fewest unseen pairs; on a tie the value seen most, then a draw of the same source. A shape is always filled.
- The result names the cells changed, and the cells reported with the sides (`TileSides`) where the pair was never seen. A cell whose class has no seen value is left as it is and reported as unfilled.
- The same map, cells, classes, adjacency and seed give the same tiles and the same report on every platform.
- The cells are written through `TileMap.set`, rows from the bottom, each from the left: the collision, the chunks and the tile-changed listener follow as for any change, one call per real change. A fill asked by the listener is refused with an `IllegalStateException`.
- Refusals, with nothing changed: a rectangle outside the map, `IndexOutOfBoundsException`; a size not positive, classes missing, of another length or out of range, a map of another tileset, `IllegalArgumentException`; a closed map, `IllegalStateException`.

### Blocks

- A `TileBlock` is immutable: a name of 1 to 64 characters, a size, its values rows from the bottom, its own marks when one is set, and an optional name per side.
- `TileBlock.cut` reads a rectangle of a map, with the marks of a `TileMarks` when one is given. `withSide(side, name)` gives a copy with a side named, or cleared by `null`.
- `meets(side, other)` is true when the side and the facing one of the other block have the same name: right meets left, top meets bottom.
- `put(map, marks, tx, ty)` checks every tile and orientation first, then writes every cell of the rectangle, the empty ones included, through `TileMap.set`. With a `TileMarks` it writes the own marks too, none for a block without marks.
- A cut and a put refuse a rectangle that is not inside the map (`IndexOutOfBoundsException`), marks of another map (`IllegalArgumentException`) and a closed map (`IllegalStateException`), with nothing changed.
- `TileBlocks` holds the blocks of one tileset in order; a name given twice is refused, `find` gives `null` for an unknown name.

## API

Signatures: [`lionengine-tilemap.txt`](../agent-pack/api/lionengine-tilemap.txt), [`lionengine-level.txt`](../agent-pack/api/lionengine-level.txt). Example: `LearntTilingExample`, a map learnt, a hole filled, a block put.

| Type | Module | Role |
|---|---|---|
| `TileClasses`, `TileAdjacency` | `tilemap` | the classes of a tileset, the pairs seen |
| `TileFill`, `TileFillResult` | `tilemap` | the fill and its report |
| `TileBlock` | `tilemap` | a block, cut and put |
| `TileBlocks`, `TileBlocksLoader`, `TileBlocksWriter` | `level` | the blocks of a tileset and their file |

## Files and formats

`lionengine.blocks`, version 1:

- `tileset`, the resource key of the tileset file, required; `blocks`, a list, empty by default.
- A block has `name`, `rows` from the bottom, and optionally `marks`, as many rows as `rows`, and `sides` (`left`, `right`, `top`, `bottom`, each optional).
- A row is written as in a level file ([`level-format.md`](level-format.md)): cells separated by one space, `.` for an empty one, else the tile followed by the letters `d`, `h`, `v` of its flips. A row of marks has `.` or the mask in lower-case hexadecimal.
- `TileBlocksLoader` reads the tileset file to check the tiles, without loading its image. A tile outside the tileset, rows of unequal lengths, a diagonal flip on tiles that are not square and a name given twice are a `DefinitionException` at their place, as is an unknown member.

## Lifecycle and threads

- Runtime thread for what changes a map. An adjacency, a fill and a block own nothing to close.
- The fill is an operation of an editor or of a load, not of a frame: it allocates its working arrays at each call. A fill of 32 by 32 cells takes 0.2 to 10 ms on the maps of the showcase (ADR-0434).

## Editor impact

`lionengine.blocks` is registered by `EngineExtension` with its schema: exported by `schema`, checked by `validate`, round tripped. The level tab has a brush and a palette of blocks.

## Tests

- `TileClassesTest`, `TileAdjacencyTest`, `TileFillTest`, `TileFillSearchTest`, `TileBlockTest`: every pair of a filled shape was seen, the same seed gives the same map, what does not fit is reported, the refusals.
- `TileBlocksTest`, `TileBlocksLoaderTest`, `TileBlocksSchemaContractTest`: the file, its refusals and its round trip.
- `TileMapTest` of the Android verification job: the classes, the learning, the fill and the blocks on a device.

## Not done

- Only pairs of neighbours are learnt: no diagonal, no pattern larger than two cells, nothing from a picture.
- A block is neither turned nor mirrored. No random level made of blocks.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 525
-->
