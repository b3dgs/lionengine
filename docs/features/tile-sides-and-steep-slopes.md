# Tile sides, steep slopes, cell marks and the ground under the feet

Tiles that block on some of their sides only, hills steeper than 45 degrees, numbers painted over the cells of a map, and a probe of the ground under each foot of a character.

- State: Available
- Modules: `physics`, `tilemap`, `traits`, `level`
- Requirements: `REQ-MAP-021` to `REQ-MAP-023`, `REQ-STD-023`
- Decision records (the reasons, opened by number): ADR-0229, ADR-0240, ADR-0263, ADR-0424, ADR-0462, ADR-0463, ADR-0476, ADR-0489

## What it does

- A wall on the left of a tile only, a ceiling under it only, whatever its floor.
- Slopes up to 3 cells high for one across, whose surface may end inside a cell.
- Up to 32 marks per cell (it hurts, it kills, it breaks, a rope), which the game names and reads.
- Tells which foot stands on ground, at what height, on what and on which marks.

## Rules

Units: meters, Y up; cells from the bottom-left one.

### Steep slopes

A slope tile has the heights of its surface at its two edges in `[-1, 2]`, the surface clipped to the cell; the rules, its collision included, are in [`tile-map-extensions.md`](tile-map-extensions.md), "Slopes". What it allows:

- a rise of 2 for 1 is two cells of a column, `(0, 2)` under `(-1, 1)`;
- `(0, 2)` alone reaches the top of its cell at the middle, then is flat;
- `(1, -1)` has no floor from the middle of its cell.

A mover walks over them and over every change of slope without leaving the ground.

### Sides of a tile

- `Tileset.setSides(tile, sides)` gives the solid sides of a tile, a mask of `TileSides`: `LEFT` (`1`), `RIGHT` (`2`), `TOP` (`4`, a floor), `BOTTOM` (`8`, a ceiling); `NONE` by default.
- The sides of a `SOLID` tile (the four) and of a `ONE_WAY` tile (its top) are fixed: any other given is refused, and so is `TOP` on a slope tile, whose floor is the slope; a slope tile may have the three other sides, which block whatever its surface. `setCollision` and `setSlope` clear the sides, so call them first.
- The horizontal flip of a cell swaps `LEFT` and `RIGHT`; the other flips change nothing.
- `TileMap.querySides(area, results)` gives the cells with a side that overlap the area strictly, each a `SidedBox` with its sides once turned. `CollisionSystem.setTiles(map)` includes them.
- A side stops only a mover that was beyond it at the previous position, within `1e-6` m, and whose box overlaps the cell at the end:

| Side | Stops a mover | Put | Contact |
|---|---|---|---|
| `LEFT` | moving right | at the left of the cell | `RIGHT` |
| `RIGHT` | moving left | at the right of the cell | `LEFT` |
| `TOP` | moving down | on the cell, grounded | `FLOOR` |
| `BOTTOM` | moving up | under the cell | `CEILING` |

- The velocity into the side is set to `0`. A mover already inside a sided cell is not pushed.
- A cell that enters the rows of the mover by at most `1e-6` m is no wall, one that enters its columns by at most `1e-6` m does not stop it on Y, as for the solid tiles. A mover does not catch on the seams of a row of sided floors.
- Between two shapes at the same bound, solid or sided, the nearest to the center of the mover is reported.
- A mover that steps from a slope onto a solid tile is still stopped by the side of a sided cell.
- A swept mover meets the sides along its path, from outside only. Solid and platform objects are never moved by a side.

### Cell marks

- A mark is a number from `0` to `31`; a set of marks is an `int` mask. The engine gives them no meaning.
- `new TileMarks(map)` holds the own marks of the cells of one map, only where a game needs them: `set`, `add`, `remove`, `getOwn`. `Tileset.setMarks(tile, marks)` gives marks to a tile. The marks of a cell, `get(tx, ty)`, are its own and those of the tile it holds.
- Changing or destroying the tile of a cell keeps its own marks: the game clears them.
- `TileMarks` is a `MarkQuery` of `physics`: `getMarks(x, y)` gives the marks of the cell at a point, `0` outside; `query(area, mask, results)` the cells that overlap the area strictly and have a mark of the mask, by rows from the bottom, each from the left.
- `CollisionSystem.setMarkQuery(marks)` keeps them for the ground probe and for the ropes and edges of [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md). They change no collision.
- A cell outside the map is an `IndexOutOfBoundsException`, a closed map an `IllegalStateException`.

### The ground under the feet

- `new GroundProbe(system).probe(x, bottom, width, up, down, result)`: the feet are the points `x - width / 2` and `x + width / 2`. For each, it finds the highest floor whose top is from `up` above the bottom to `down` under it, edges included: a solid tile, a platform, a sided top, or the floor of a slope at that point. On a tie, the first of that list.
- The `GroundContact` of the caller gives the feet that have ground (`NONE`, `LEFT`, `RIGHT` or `BOTH`) and, for each, its `GroundKind`, the height, and the marks of the cell. Without mark query, no mark.
- It moves nothing and changes no flag. The solid and platform objects are not probed: `Jumpable.isGrounded()` tells that a mover stands on one.
- `width`, `up` and `down` are zero or positive and finite, the position finite; else an `IllegalArgumentException`.

## API

Modules `physics`, `tilemap`, `traits` and `level`; signatures: [`lionengine-physics.txt`](../agent-pack/api/lionengine-physics.txt), [`lionengine-tilemap.txt`](../agent-pack/api/lionengine-tilemap.txt), [`lionengine-traits.txt`](../agent-pack/api/lionengine-traits.txt).

| Type | Role |
|---|---|
| `TileSides`, `SidedBox`, `SideQuery` | solid sides |
| `Slope`, `SlopeQuery` | surface of a slope, `hasFloor`, `getGradient` |
| `TileMarks`, `MarkQuery` | marks |
| `GroundProbe`, `GroundContact`, `GroundKind` | ground under the feet |

The example of all is `TileSidesExample`.

## Files and formats

- The tileset file gives a tile `slopeLeft` and `slopeRight`, both required on a slope tile only; `sides`, a list of `left`, `right`, `top`, `bottom`, each at most once; `marks`, a list of numbers from `0` to `31`. The refusals of the setters are told at their place.
- The level file gives a tile layer `marks`, one text per row from the bottom one, the cells separated by one space: `.` for none, else the mask in lower-case hexadecimal (`1` the mark `0`, `80000000` the mark `31`). Another number of rows or of cells and a text that is no mask are refused at their row. It is written only when a cell has a mark. `LevelMaps.getMarks(name)` gives the `TileMarks` of a layer, without own marks when the file has none.
- Tiled and LDtk files give slopes, neither sides nor marks.

## Lifecycle and threads

- Runtime thread only. `TileMarks` and the probe hold nothing to close.
- The queries are read during the step of the collision; a mark set in a step is seen by the next query.
- The collision, the queries and the probe allocate nothing in steady state.
- `traits` reads the tiles through `physics` only, never through `tilemap`.

## Platforms

Whole and `double` arithmetic, the same on the desktop and on Android.

## Editor impact

The sides, the marks and the slope heights are members of the schemas of `lionengine.tileset` and `lionengine.level`: checked, written and kept when a level is resized. The marks are painted in the level tab ([`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md)) and drawn over a game by [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md); a game gives their names.

## Tests

- `SlopeTest`, `TileSidesTest`, `TileSidesMarksTest`: heights, floors, flips, refusals, the marks of a cell after its tile changed.
- `SlopeQueryContract`, `SideQueryContract`, `MarkQueryContract`, in the test JAR of `physics`, bound to the map by `TileMapSlopeQueryContractTest`, `TileMapSideQueryContractTest` and `TileMarksContractTest`.
- `SteepSlopeCollisionTest`: slopes of 2, 1 and 1/2 for 1 in both directions and every change between them, at 1 to 4 pixels per step, always grounded. `SideCollisionTest`: walls, ceilings, seams, ties. `GroundProbeTest`: edges, slopes, marks, gaps.
- `TileSidesExampleTest`; on an Android device or emulator, `PhysicsTest` and `TileMapTest` of `android/verification`.

## Not done

- Rays do not meet slopes, sides nor marks; the rigid bodies of `dynamics` do not meet the marks.
- A slope that is a ceiling or a wall, a curved floor, a height per column of pixels.
- Sides and marks read from Tiled or LDtk.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 500
-->
