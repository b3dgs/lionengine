# ADR-0231 — Tile map extensions batch 1: the orientation signatures, the cell encoding, the render table and the Tiled flags

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: agent, under the delegation of tile map extensions batch 1 (new signatures implementing the VALIDATED [`features/tile-map-extensions.md`](../features/tile-map-extensions.md) and [ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) decision 1, `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-MAP-012`; keeps `REQ-MAP-001` to `REQ-MAP-011`, `REQ-SPRITE-017`, `REQ-RT-006`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none; details [ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) decision 1 and the "Orientations" section of the feature page, which left the names, the storage, the render table and the rule of a flag on an empty cell to the batch

## Context

Batch 1 gives each cell of a `TileMap` one of eight orientations, Tiled's three flip bits, draws it turned by the tiles and by the chunks, and reads the flags of the Tiled loader. The feature page fixes the bits, their order, the refusals of `set`, the listener rule, the collision rule, the normals of the chunks and the Tiled flags; it leaves to the batch the constants (a starting point: a final class `TileOrientation`), the storage (the high bits of the cell or one byte per cell), the table of the eight render entries, and says nothing of a flag on a global tile id of `0`.

## Decision

1. **Signatures.** `TileOrientation`, a public final class of `int` constants that cannot be instantiated: `NONE` (`0`), `FLIP_HORIZONTAL` (`1`), `FLIP_VERTICAL` (`2`), `FLIP_DIAGONAL` (`4`), `ROTATE_90` (`6`, diagonal and vertical, counter-clockwise), `ROTATE_180` (`3`), `ROTATE_270` (`5`, diagonal and horizontal, 90 degrees clockwise), `COUNT` (`8`), and `isValid(int)` (in `[0, COUNT)`) and `isDiagonal(int)` (the diagonal bit). `TileMap` gains `set(int tx, int ty, int tile, int orientation)`, `getOrientation(int tx, int ty)` (`NONE` for an empty cell) and the constant `MAX_TILES`. `set(tx, ty, tile)` is `set(tx, ty, tile, NONE)`.
2. **Storage.** The orientation is stored in bits `28` to `30` of the `int` of the cell, above the tile in bits `0` to `27`: 4 bytes per cell as before, and a non-empty cell is never negative, `EMPTY` staying `-1`. A tileset holds at most `MAX_TILES`, `2^28`, tiles; a larger sheet is refused by the constructor of the map with an `IllegalArgumentException` before any handle is acquired. `get`, the collision queries, the auto-tiling and the listener read the tile without the orientation.
3. **Checks.** `set` checks the map (open, not in its listener), then the cell (`IndexOutOfBoundsException`), then the tile, then the orientation (`IllegalArgumentException`): a value outside `[0, 7]`, an orientation other than `NONE` with `EMPTY`, the diagonal bit on a map whose tiles are not square; nothing is changed then.
4. **Render table.** An upright cell keeps exactly the entry of before (default pivot, scale and rotation, the position at its top-left corner). An oriented cell is the same entry with the pivot at the center of the tile (`tileWidth / 2`, `tileHeight / 2`), the position at the center of the cell, and, scaled first then rotated counter-clockwise on screen: `FLIP_HORIZONTAL` `(-1, 1)`, `0`; `FLIP_VERTICAL` `(1, -1)`, `0`; `ROTATE_180` `(-1, -1)`, `0`; `FLIP_DIAGONAL` `(-1, 1)`, `90`; `ROTATE_270` `(1, 1)`, `270`; `ROTATE_90` `(1, 1)`, `90`; all three flips `(-1, 1)`, `270`.
5. **Chunks.** The bake reads, for the target pixel `(px, py)` of an oriented tile, in the tileset image (its place in a packed texture taken out, as for an upright tile, [ADR-0228](0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md)), the source pixel found by undoing the flips in reverse order: the vertical flip (`py` to `h - 1 - py`), the horizontal flip (`px` to `w - 1 - px`), then the diagonal one (x and y swapped). The normals are turned in the order of the bits, as the feature page states (the diagonal flip: red `255 - green`, green `255 - red`; the horizontal flip: red `255 - red`; the vertical flip: green `255 - green`), alpha and blue kept; an upright cell is copied as before.
6. **Tiled flags.** Bit `31` gives `FLIP_HORIZONTAL`, bit `30` `FLIP_VERTICAL`, bit `29` `FLIP_DIAGONAL`; the tile is the id without the four high bits. Refused with a `DefinitionException` giving the file, the line, the JSON path and the cell: bit `28` ("Hexagonal rotation flag is not supported"), bit `29` when the tile width of the map differs from its tile height ("Diagonal flip of tiles that are not square"), and a flip flag on a global tile id of `0` ("Flip flags on an empty cell"), which Tiled never writes and which `TileMap` would refuse (decision 3). The flags of a tile object stay ignored.
7. **Example and tests.** `TileOrientationExample` draws a room frame from one corner tile and one edge tile turned, tile by tile and by chunks. `TileMapLoadExample` keeps showing a refused map, now one whose tile has the hexagonal rotation flag (`maps/hexagonal.tmj`, the constant `HEXAGONAL`) instead of the flipped tile of [ADR-0088](0088-tile-map-loader-contract-and-tiled-json-loader.md) decision 9, which the loader now reads. The tests check the constants, the cells, the refusals, the order of the checks, the listener, the neighbors of a destroy, the collision, the render table, the pictures of the eight orientations against Tiled's definition computed forward and independently, the chunks against the tiles in colors and in normals (within one unit, the normals of the tiles turned as the AWT backend turns them, ADR-0223 decision 8), the Tiled flags in a JSON array, in base64 data and in several layers, and no allocation.

## Options considered

### One byte per cell beside the cells

A `byte[]` of the size of the map. Not chosen: one more byte per cell and a second array to keep in step with the cells and the loaders, while a tile index never needs the four high bits of an `int` (a sheet of `2^28` cells would be an image of at least `16384` by `16384` pixels of one pixel each).

### The rotations as rotations, the flips as scales

`ROTATE_180` drawn as a rotation of `180` degrees instead of the scale `(-1, -1)`. Not chosen: both draw the same pixels; a rotation of `0` keeps the entries of the flips and of the half turn free of trigonometry in the backends.

### A flip flag on an empty cell read as empty

Not chosen: the loader refuses what it does not understand (ADR-0088), and the map refuses an orientation on an empty cell.

## Consequences

- Positive consequences: a tileset drawn once is placed in eight ways, by code or from Tiled; maps that do not use orientations draw exactly as before.
- Costs / constraints: a tileset is limited to `2^28` tiles; the map, its chunks and the Tiled loader share the value of a cell, its checks, the range of cells in view and the render transform through the package-private class `TileCells`, which keeps `TileMap` within the method count of the quality gate (Sonar `java:S1448`, 50).
- Impact on modules and APIs: `tilemap` only (`TileOrientation`, `TileMap`, `TileMapChunks`, `TiledLayer`, `TiledMapLoader`, the package-private `TileCells`); `examples` (`TileOrientationExample`; `TileMapLoadExample.FLIPPED` becomes `HEXAGONAL`).
- Impact on tests and documentation (including Android/DEX compatibility): `TileMapOrientationTest`, `TileMapOrientationRenderTest`, `TileMapAtlasTest`, `TiledMapLoaderTest`, `TileOrientationExampleTest`, `TileMapLoadExampleTest`, the device test `TileMapTest`; plain `int` arithmetic, no new Java API.

## Validation

The tests of decision 7, `mvn -B verify` and the review of the pull request of the batch.
