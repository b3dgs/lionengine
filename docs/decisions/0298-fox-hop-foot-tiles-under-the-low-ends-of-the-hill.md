# ADR-0298 — Fox Hop: foot tiles under the low ends of the hill

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: owner (request of 2026-12-09: the tileset lacks a transition tile where a slope meets the ground); agent for the details below, a showcase change with no engine signature (`AGENTS.md` section 3), reviewed in the pull request of the change and reversible by a superseding ADR
- Related requirements: `REQ-MAP-012`, `REQ-MAP-014` (shown in the showcase), `REQ-DOC-001`; keeps `REQ-DET-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: replaces, for the two cells under the low ends of the hill, the dirt tile of decision 1 of [ADR-0268](0268-tile-map-extensions-batch-7-showcase-shimmer-hills-and-flips.md), and adds two tiles to the four of its decision 2; the rest of ADR-0268 stands

## Context

The hill of Fox Hop (ADR-0268) is drawn by slope tiles whose grass is a band of 9 rows from their surface down, with blades under it, as the grass of the ground is a strip of 9 rows from its top. The cells under the hill held the dirt tile. At each low end of the hill the surface of the slope starts at the bottom corner of its tile: the band under it is cut by the bottom of the tile, and the cell below, plain dirt, cuts the strip of the ground beside it by a vertical line. The grass of the ground and the grass of the slope did not join: a notch of earth showed at both feet of the hill.

Two smaller defects showed at the same place. The earth polygon of a slope tile reached, by its bottom side, the columns its surface has not entered yet: one pixel of lit earth showed above the grass at the foot of the 45-degree rise, two at the foot of the low half. And the grass of a slope tile was lit inside its cell alone, the bottom of the cell hiding where the band and its blades end: a few pixels of its last rows were lit as the middle of the band when they are its lower edge.

## Decision

1. **Two foot tiles** after the four tiles of the hills in the tileset of Fox Hop (8 by 4 tiles): `HILL_FOOT` (28), the cell under the low end of `HILL`, and `HILL_LOW_FOOT` (29), the cell under the low end of `HILL_LOW`. Each is the dirt tile with, in its upper corner, the part of the band of the slope that goes below the tile of the slope, its blades and its shade: the lower side of the grass of the ground then rises along the slope. `HILL_HIGH` and `HILL_TOP` need none: their band stays inside their tile.
2. **Solid.** Both have the collision `"solid"` in `meadow.tsj`, as the dirt tile they replace: nothing changes for the movers, the slope above them being queried as before (ADR-0263).
3. **Drawn with their neighbors.** `generate-meadow-assets.py` draws a foot tile on a canvas of two by two cells: the earth of the dirt tile in the lower right cell (the same seed, so that it is the dirt tile pixel for pixel outside the grass and its shade), the grass of the ground in the lower left cell and the band of the slope from the upper right cell down, as one lit part; the lower right cell is then cut out. The light and the shade of the grass so go on across the sides of the tile, which a drawing limited to the cell cannot give (a shade falls down and right, from the tile above and the tile on the left).
4. **Mirrored under a descent.** A foot tile is drawn for a rise, the ground on its left. Under the low end of a descent it is placed with the flip flag of Tiled, as the slope above it is (ADR-0268, decision 3): no second drawing.
5. **In the level.** The cell under the 45-degree rise (column 27, row 1 from the bottom) holds `HILL_FOOT`; the cell under the low half of the descent (column 31) holds `HILL_LOW_FOOT` mirrored. The three cells between them keep the dirt tile. `Level` already keeps the orientation of every cell for the restore of a life.
6. **No earth above the grass of a slope tile.** After drawing a slope tile, the script clears, in each column, the pixels above the first pixel of its grass: one pixel of tile 24 and two of tile 25 become transparent.
7. **The grass of a slope tile lit as the whole band.** The script draws a slope tile on a canvas that goes on 12 rows under the cell, as far as the blades reach, and keeps the cell: the grass cut by the bottom of the cell is then lit as the band the foot tile continues, pixel for pixel what the canvas of the foot tile gives for the same cell. One pixel of the last row of tile 24 and eight of the last two rows of tile 25 take the shade of the lower edge of the band; the earth and tile 26 are unchanged. No other pixel of the tileset changes besides the two new cells and those of decision 6.

## Options considered

### The grass strip of the ground stopped by a rounded end

Tiles `GROUND + 2` and `GROUND + 1` end the ground at a pit by a rounded side. Not chosen: the ground does not end at a hill, and the band of the slope would still be cut at the bottom of its tile.

### Drawing the foot inside the slope tile

Moving the band up so that it ends inside the tile of the slope would need no new tile. Not chosen: the grass must reach the bottom corner of the tile, where the surface of the collision starts, and the strip of the ground would still be cut by the dirt tile.

### A foot tile drawn in its own cell only

Simpler in the script. Not chosen: the shade of the grass of the tile above and of the tile on the left would be missing in the first rows and columns of the cell, which shows as a notch in the shade.

## Consequences

- Positive consequences: the grass is continuous from the ground to the hill on both sides; the stray pixels at the feet are gone.
- Costs / constraints: two more cells of the tileset are used (23 and 30 to 31 stay free); a level designer places a foot tile under each low end of a rise, mirrored under a descent. A mirrored foot tile is the dirt tile mirrored, its pebbles and the shade of its grass with it, next to a dirt tile that is not: the same price as the mirrored slopes of ADR-0268.
- Impact on modules and APIs: no engine change. Fox Hop: `Tiles.HILL_FOOT`, `Tiles.HILL_LOW_FOOT`; `images/tiles.png`, `levels/meadow.tsj`, `levels/meadow.tmj` and both `provenance.json`; `generate-meadow-assets.py` (`earth`, `ground_grass`, `slope_grass`, `slope_light`, `foot_tile`, `hill_tile`).
- Impact on tests and documentation (including Android/DEX compatibility): `LevelTest.testHill` checks the two cells, their collision and their orientation, kept by a restore; `LevelTest.testDrawn` checks that every tile the level places, the hidden one apart, has pixels in the tileset image. No new API is used.

## Validation

Owner's request of 2026-12-09. The script writes every other committed asset of the game again unchanged; of the tileset, only the two new cells, the three pixels of decision 6 and the nine of decision 7 differ. `LevelTest.testHill`, `testDrawn` and the other tests of the game pass; the hill composed from the level and the tileset shows the grass joined at both feet. An independent review before the pull request compared the foot tiles with the dirt tile outside their grass and its shade (identical), composed the tiles in other places a level would use them, and found the pixels of decision 7. Reviewed in the pull request of the change.
