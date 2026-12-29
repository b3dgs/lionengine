# ADR-0616 — Auto-tiling over the six neighbors of a hexagon

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: better isometric features where they justify a change of the engine); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-MAP-029`
- Open questions resolved: none
- Supersedes / superseded by: supersedes none; superseded by none

## Context

The roads and the edges of a town join by themselves when the player places or removes a cell. The auto-tiling of a square map does it with eight neighbors by column and row. The cells of an isometric map have the same neighbors, drawn as diamonds. Those of a hexagon are six, and their columns depend on the parity of the row or of the column.

## Decision

1. **An isometric map uses the rules of a square one**, unchanged. The north of a cell is up to its right on the image and the east down to its right.
2. **The tileset holds the stagger** (`Tileset.setStagger(TileStagger)`), beside its rules, `null` by default. With it, `autoTile`, `place` and `destroy` read and visit the six neighbors of a cell.
3. **The bits keep their directions.** Shifted rows use the four diagonals, the east and the west; shifted columns use the four diagonals, the north and the south. The two other bits are never set.
4. **The Tiled loader and `LevelMaps` set the stagger**, so the auto-tiling of the editor follows the hexagons of a level.

## Options considered

### Rules of another type for hexagons

Rejected: the terrains, the variants, the file and the search of a rule are the same, only the place of the neighbors differs.

### The stagger given to each call

Rejected: `place` and `destroy` are called from many places of a game, and one forgotten argument would join the wrong cells.

### The learnt tiling and the brush over six neighbors

Not done: they count pairs of cells side by side and above, which has another meaning on hexagons. The rules cover the need.

## Consequences

- Positive consequences: one set of rules, one editor toggle and no new file format for every shape.
- Costs / constraints: a hexagonal map built in code sets the stagger of its layout itself.
- Impact on modules and APIs: `Tileset.setStagger` and `getStagger`, `TileStagger.of`.
- Impact on tests and documentation (including Android/DEX compatibility): the masks and the visits of each stagger against the neighbors of the layout; no new platform API.

## Validation

The request is the owner's; the details are reviewed in the pull request.
