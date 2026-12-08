# ADR-0278 — Game AI batch 8: cost fields and group destinations, signatures and details

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: the owner (answers of 2026-12-08 to the question round of the batch: the signatures of the field and its sources, its reads, the group destinations, the edge rules), the batch within [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md) decision 7; reviewed in its pull request
- Related requirements: `REQ-PATH-004`, `REQ-PATH-005`; kept: `REQ-PATH-002`, `REQ-PATH-003`, `REQ-RT-006`, `REQ-DET-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none

## Context

Batch 8 of [`../features/game-ai.md`](../features/game-ai.md) ("Paths for many units") adds to `pathfinding` a cost field computed from several goal areas and the destinations of a group around a target, for the real-time strategy showcase ([`../features/real-time-strategy.md`](../features/real-time-strategy.md), "Movement and group moves" and "Economy"): a worker goes home along the field of its side, whose sources are its town halls, and an order to move a group takes its destinations around the cell of the target. The page fixes the rules (the sources, the costs counted as A* counts them, the search from all the goal cells at once, its order, the next cell, the limit) and leaves the signatures to the batch. The question round of the batch asked the owner the signatures and the points the code showed open; the owner took the recommended option of each.

## Decision

1. **Types (owner).** A class `CostField(int width, int height, GridMoves moves, int maxSources)`, refusing a size that is not positive or too large, `null` moves and a most sources under 1 (`IllegalArgumentException`). The sources reuse `GoalArea` of batch 7: `addSource(GoalArea)` (an area `null` or not inside the grid refused with `IllegalArgumentException`, a source beyond `getMaxSources()` with `IllegalStateException`), `clearSources()`, `getSourceCount()`, `getMaxSources()`. `compute(CostGrid grid)` computes the whole field from the sources in one call. The wrap-around of each axis is a setting, `setWrap(boolean, boolean)`, off by default, used by the next computations, as on `GridPathFinder`.
2. **Reads (owner).** `getCost(x, y)`, `Double.POSITIVE_INFINITY` for a cell not reached; `getNext(x, y)`, the next cell as `y * width + x`, `CostField.NONE` (`-1`) on a goal cell or a cell not reached; `isReached(x, y)`. A cell out of the grid is refused (`IllegalArgumentException`). Before the first computation no cell is reached.
3. **Group destinations (owner).** `int computeNearest(CostGrid grid, GoalArea area, int limit, int[] cells)`: the field computed from that one area, without the sources, until `limit` cells are closed, their indices written from index `0` in the order they were closed (by cost, then index, the goal cells first) and their count returned, fewer when fewer are reached. The sources are kept; afterwards the field reads as reached the cells written only. A `null` argument, a limit under 1 or an array shorter than the limit is refused (`IllegalArgumentException`, nothing changed).
4. **Edge rules (owner).** An impassable cell is never a goal: a source with no passable goal cell adds nothing, and no source, or none with a passable goal cell, leaves every cell not reached, with no refusal (a side with no town hall). A limit above the cells reached writes fewer and returns that count. Only a strictly cheaper way replaces the next cell of a cell, so on equal costs the next cell is the neighbour closed first, by cost then index. A cost read under 1, not finite or `NaN` throws `IllegalArgumentException` naming the cell and leaves every cell not reached; `computeNearest` may then have written part of the array.
5. **The search (batch).** The goal cells of each source are those of the search toward an area of batch 7 (the same membership, by `GoalBounds`: the ring of a rectangle reached beside, its own cells never beside it), opened at a cost of `0`, a cell shared by two sources once. A closed cell reads the cost of entering it once, when it is expanded, and offers each neighbour its own cost plus that cost, times `GridPathFinder.DIAGONAL` for a diagonal move, the move needing both cells beside it passable; a neighbour is read for its passability the first time it is reached. A closed cell is final: the cells close in an order of non-decreasing costs and a cost added is at least 1, so no later way can be strictly cheaper, even rounded. The last cell allowed by a limit is not expanded. The arrays hold about 24 bytes per cell, 1.5 MiB for 256 by 256 cells; no allocation after construction.
6. **One heap (batch).** The binary heap of the open cells of `GridPathFinder` moves to a package-private `CellHeap`, each owner giving its order (the finder: the cost so far plus the heuristic, then the heuristic, then the index; the field: the cost, then the index). The paths of `find` and `search` do not change (`GridPathFinderTest`, `GridAreaSearchTest`, `GridPathExampleTest` and `GoalAreaExampleTest` pass unchanged); the corner-to-corner `find` of batch 1 took 13.5 to 14.8 ms before the move and 13.9 to 14.8 ms after, two runs each on the same container.
7. **The example (batch).** `GroupMoveExample` sends 40 objects from a block of 8 by 5 cells to a cell beyond a wall of ten rows, on a map of 24 by 14 cells of one meter (its game system `GroupMover` and its order `GroupOrders` in classes of their own, Sonar S2972): `computeNearest` gives the 40 destinations, each object, from the nearest to the target to the farthest by the straight line, takes the free destination nearest to itself (ties by the lower index), one `GridPathFinder` with eight moves finds the paths in that order, the searches of a step sharing 500 cells (the last path comes at step 47), and each object follows its path (`Steering.follow`, reach radius 0.25 m, slowing radius 1.0 m, maximum speed 2 m/s, maximum acceleration 12 m/s²) kept apart within 0.8 m (`Steering.separate`, weight 0.4). The objects are all at rest within 0.5 m of their destinations at step 1,052 (17.5 s), never closer than 0.27 m to a wall. With the values of the real-time strategy page (reach radius 0.5 m, separation weight 1.2) the objects rounding the end of the wall were pushed into the wall cell on 132 steps, up to 0.25 m deep; with a weight of 0.6 they came within 0.07 m of it: the game batch tunes its own values with a test (ADR-0272 decision 15). `GoHomeExample` sends a worker home along a field of two town halls reached beside, to the hall nearer by the path (6 cells) than the hall nearer by the straight line, behind a wall.
8. **Measured** on the 4-processor cloud container of the batch (JDK 25), by a probe, not in the build, 200 runs after 200 of warm-up: a field over 256 by 256 cells with costs 1 to 4 and a fifth of walls, from four 3 by 3 buildings reached beside, takes 9.8 to 11.1 ms with four moves and 13.7 to 14.1 ms with eight (the longest run 12 to 20 ms; about 52,000 cells reached), and 9.2 to 15.6 ms over an open grid of cost 1; a field over 64 by 64 cells with two sources takes 0.43 to 0.60 ms; the 40 destinations nearest a cell take 2 to 3.5 µs. Recorded in [`../testing.md`](../testing.md); no budget.

## Options considered

### Signatures

- **`CostField` with the sources kept, `GoalArea` reused (chosen by the owner).** Benefits: the rule of the page as written (a count of sources fixed at construction); the goal cells of batch 7, not a second definition. Costs: the game clears and adds its sources when they change.
- **The sources passed at each call** (`compute(grid, sources, count)`). Rejected: the game keeps its own array and the count fixed at construction only checks it.

### The reads

- **The next cell as an index (chosen by the owner).** One call per step of a walk, the same form as the destinations.
- **The next cell as a column and a row.** Two calls, rejected.

### The destinations

- **A method with its area (chosen by the owner).** The sources of the field kept, a group order not disturbing the field of the side.
- **From the sources kept.** Rejected: the game would replace its sources for each order.

### The edge rules

- **No refusal for empty sources (chosen by the owner).** A side with no town hall has a field with no cell reached.
- **Refuse a computation with no passable goal cell.** Rejected: the game would check before each computation.

## Consequences

- Positive consequences: the way home of every worker of a side from one computation, the destinations of a group in one call, deterministic and without allocation; one heap shared by the two searches of the module.
- Costs / constraints: 24 bytes per cell per field; a field over a large grid costs as much as a search across it (about 10 ms for 256 by 256 cells on the cloud container), so a game computes it again only when its sources or the passability change.
- Impact on modules and APIs: `pathfinding` gains `CostField` and the package-private `CellHeap`; `GridPathFinder` keeps its public API; examples `GroupMoveExample` and `GoHomeExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `CostFieldTest` checks on 200 seeded random grids (costs, walls, four and eight moves, the wrap-around, one to four areas inside and beside) the cost of every cell against a Dijkstra reference to any goal cell within `1.0E-9`, every next cell one legal move away on a cheapest path, the same field for the same call, and the destinations against the order of the whole field and of the reference; then the edge rules, the refusals and no allocation; `GroupMoveExampleTest` and `GoHomeExampleTest` the examples. Arrays and `Arrays.fill` only, shared code built by the Android verification job.

## Validation

Within ADR-0272 decision 7, the signatures and points 2 to 4 answered by the owner on 2026-12-08; reviewed in the pull request of the batch.
