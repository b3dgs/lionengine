# ADR-0517 — Lines that follow the slopes of their cells, and the shapes drawn by the debug

- Status: ACCEPTED
- Date: 2026-12-25
- Decision makers: owner (the two change requests handled as asked on 2026-12-25) and agent (the details below), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-STD-024`, `REQ-DEBUG-005`; kept: `REQ-MAP-014`, `REQ-MAP-022`, `REQ-DET-001`, `REQ-RT-006`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; extends [ADR-0426](0426-ropes-and-climbing-edges-the-hanger-and-the-hang-system.md) and [ADR-0444](0444-climbing-down-from-a-line-the-hanger-stands-on.md) (the hanger and the hang system) and [ADR-0431](0431-debug-drawing-of-the-tile-collision-and-the-level-markers.md) (the drawing of the tile collision)

## Context

Lionheart Remake keeps code of its own where the engine falls short, and asks for two changes.

Issue [#1431](https://github.com/b3dgs/lionengine/issues/1431): its hero hangs from ropes that go down a cell at each cell, falls once he moved past the end of a line by a margin, and leaves a climb when he is hit, killed or moved elsewhere. In ADR-0426 a line is a run of cells of one row at one height, the hands are stopped at its ends for ever, and `release` and `jump` are refused during a climb.

Issue [#1429](https://github.com/b3dgs/lionengine/issues/1429): its collision reads a `TileShapes` of the game, put between the map and `CollisionSystem.setTiles`, and `TileCollisionDrawing` takes a `TileMap` only, so the debug drawing shows other tiles than the ones the collision sees.

## Decision

1. **The kind.** `HangKind` gets a component `surface`, `false` in the constructors that exist, and the factory `HangKind.surface(marks, move, climb)`. The line of such a kind is the slope of each of its cells, or the top of a cell without slope. The slopes come from the shapes given to `HangSystem.setTiles` when they are a `TileShapes`, the ones the collision reads: the game declares nothing twice. Other shapes, or none, leave every cell flat.
2. **The line.** Two cells of neighbor columns belong to one line when their surfaces meet at the common edge within `1e-6` m. The next cell is looked for in the row, then in the one above, then in the one under; the first that meets is taken. A slope with a height outside `[0, 1]` has no line: its surface leaves the cell and goes on in another cell of the same column, which a walk from column to column does not follow.
3. **The catch.** The height of the line is read at the X of the hands at the end of the step, as before. A line that follows a surface is also caught when it is at or over the lowest height of the hands at the end and at or under their previous height at the X they come from: hands moving towards a rising line are over it before the step and under it after, while the line at the end is over their previous height. The cells are searched higher by the horizontal move, which covers a rise of 1 for 1, the steepest of a square cell with a line. Flat kinds keep their rule.
4. **The gradient.** `Hanger.getLineGradient()` is the rise over the run under the hands, positive rising to the right, `0` on a flat line. Where two cells meet it is the steeper one, the one rising to the right when they are as steep. The velocity of a hanging object stays horizontal: the speed along the rope is a rule of the game.
5. **The grip.** `Hanger.setGrip` is the distance between two hands, `0` by default. On a line that follows a surface the object is held at the middle of the heights under both hands, with the steeper of both gradients; a hand past an end is left out, and the ends count when both are. The catch reads the place of the hands, whatever the grip. The climb down reads the height under both hands, as the hold does, so that it starts and ends at one height.
6. **The end margin.** `Hanger.setEndMargin`, `Hanger.NO_END_MARGIN` by default, applies to every kind that moves. With a margin the hands go past the end at the height of the end, and the object lets go, `RELEASE` reported, its delay started and its velocity kept, once they are further than the margin by more than `1e-6` m. A climb down from past an end ends past it by the margin at most; without margin at the end, as in ADR-0444. The tolerance keeps a climb down that ends at the margin from letting go by a rounding.
7. **The cancel.** `HangSystem.cancel(id)` frees an object that hangs or climbs, up or down, where it is, with its velocity, its delay started and `RELEASE` reported in the call. `release` and `jump` keep their refusals.
8. **The slot.** The system may be added after the collision with `World.addSystem(system, slot)`: a line is then caught only where the push-out left the hands. The default slot does not change.
9. **The files.** The factory `lionengine:hanger` reads `grip` and `endMargin`, both optional.
10. **The drawing.** `TileCollisionDrawing(TileShapes tiles, double tileSize, MarkQuery marks, Shapes shapes, BitmapFont font)` draws any shapes; the size of a cell gives the margin read around the view. The constructor of a `TileMap` stays and gives the map and its tile size.

## Options considered

- **Every kind on the surface of its cells.** Rejected: a flat line drawn in a cell that has a slope would move, and the height of a kind would have no meaning.
- **The line given by the game as a `Track` or as a list of points.** Rejected: the ropes are cells of the map, painted once with their marks.
- **`release` and `jump` accepted during a climb.** Rejected: a game that reads a key during the climb would let go by accident; the refusal is a rule of ADR-0426 with its tests.
- **An end margin of `0` by default.** Rejected: it would change every game that is stopped at the ends.
- **The catch at the X of the end only, for the sloping lines too.** Rejected: an object going up along a rope with a small fall never catches it.
- **`TileCollisionDrawing` reading the tiles of the `CollisionSystem`.** Rejected: the drawing would need a world, and the editor draws a map without one.

## Consequences

- **Positive consequences:** ropes that slope, joined to flat parts, on the slopes the map already has; the fall past an end and the hit during a climb without code of the game; a debug drawing that shows what the collision sees.
- **Costs / constraints:** at each step a hanger on such a line walks its cells to both ends, as on a flat one, with one slope query for each cell read. The bottom of a box standing where two slopes meet is at the middle of the box for the collision of the engine, at another height than the one read under two hands apart: the climb down is refused there. A steep slope has no line.
- **Impact on modules and APIs:** `traits`: `HangKind.surface(...)` and the component `surface`, `Hanger` (`getLineGradient`, `getGrip`, `setGrip`, `getEndMargin`, `setEndMargin`, `NO_END_MARGIN`), `HangSystem.cancel(long)`, two parameters of `lionengine:hanger`; `debug`: a constructor of `TileCollisionDrawing`; `examples`: `RopeExample` with a sloping rope and its record `Slide`. No dependency added. Editor impact: the two parameters appear through the schema.
- **Impact on tests and documentation (including Android/DEX compatibility):** `HangSurfaceTest`, `HangEndTest`, `HangCancelTest`, `HangSlotTest`, `HangLargeCellsTest` (new), `HangerTest`, `HangerFactoryContractTest`, `HangSystemApiTest`, `HangAllocationTest`, `TileCollisionDrawingTest`, `RopeExampleTest`, and the device test `TraitsTest.testSlopingRope`. The code uses `double` arithmetic and `Math.clamp`, verified on API 26.

## Validation

The tests above; the rules are in [`ropes-and-climbing-edges.md`](../features/ropes-and-climbing-edges.md) and [`debug-tiles-and-markers.md`](../features/debug-tiles-and-markers.md).
