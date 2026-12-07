# ADR-0232 — Game AI batch 1: A* signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md) decision 2; reviewed in its pull request
- Related requirements: `REQ-PATH-002`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Batch 1 of [`../features/game-ai.md`](../features/game-ai.md) implements A* in `pathfinding` (ADR-0230 decision 2). The feature page fixes the rules (costs, moves, corner rule, wrap-around, heuristic, ties, errors) and leaves the signatures, the memory layout and how a search is reset to the batch.

## Decision

1. **Types.** `CostGrid extends PathGrid` with `default double getCost(int x, int y)` returning `GridPathFinder.MIN_COST`; `enum GridMoves { FOUR, EIGHT }`; `final class GridPath` (constructor with a positive capacity, `getCapacity`, `getLength`, `getX(index)`, `getY(index)`, `getCost`, `clear`); `final class GridPathFinder` (constructor `(width, height, moves)`, `setWrap(wrapX, wrapY)`, `find(grid, startX, startY, goalX, goalY, path)` returning `true` when a path exists, `getWidth`, `getHeight`, `getMoves`, `isWrapX`, `isWrapY`). The moves are fixed at construction and the wrap-around is a setting, so that `find` takes six arguments; two searches with other moves are two objects.
2. **Constants.** `GridPathFinder.MIN_COST = 1.0` and `GridPathFinder.DIAGONAL = 1.4142135623730951` (the square root of two, the factor of a diagonal move) are public, for a game that writes its own costs.
3. **Errors of a path.** `GridPath.getX` and `getY` refuse an index out of `[0, getLength())` with `IllegalArgumentException`, as `CollisionSystem` does for a pair.
4. **Memory and reset.** The search owns six arrays of one value per cell: the cost so far and the heuristic (`double`), the parent, the heap slot, the heap and a generation mark (`int`), about 32 bytes per cell, 2 MiB for 256 by 256 cells (the feature page said 24; corrected). A search does not clear them: a cell is reached in the current search when its mark equals the generation counter, which a search increments; when the counter would overflow, the marks are cleared once and it restarts at `1`.
5. **A cell already reached** is passable and its cost was checked when it was first reached: it is read again only when the move could lower its cost even at `MIN_COST`, so a search reads the grid at most once per neighbour that can matter. The result is the same as reading it every time.
6. **Measured** on the 4-processor cloud container (Intel Xeon at 2.1 GHz, JDK 25), 200 runs after 200 of warm-up: a corner-to-corner search over 256 by 256 cells with costs 1 to 4 and a fifth of walls takes about 15 ms with four or eight moves (about 52,000 cells expanded: the heuristic counts the minimum cost, so costs well above it make A* expand nearly the whole grid); over an open grid of cost 1 about 0.1 ms. Recorded in [`../testing.md`](../testing.md); no budget. Two changes were measured and dropped: the keys of the heap stored beside its entries, and the pruning of decision 5 alone, neither faster by more than the noise; decision 5 is kept for the grid reads it saves.

## Options considered

### Moves and wrap-around as arguments of `find`

Rejected: nine arguments (Sonar S107 allows seven) for settings a game rarely changes between calls.

### Clearing the arrays at each search

Rejected: a short search on a large grid would pay for the whole grid; the generation mark costs one `int` per cell.

## Consequences

- Positive consequences: an allocation-free search with a small, testable API; the same path for the same call.
- Costs / constraints: 32 bytes per cell per search object; a search over a large grid with high costs takes milliseconds, so a game runs it on a change of goal, not every step.
- Impact on modules and APIs: `pathfinding` gains `CostGrid`, `GridMoves`, `GridPath` and `GridPathFinder`; example `GridPathExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `GridPathFinderTest` against a Dijkstra reference; arrays and `Math` only, shared code on API 26.

## Validation

Within ADR-0230, accepted by the owner on 2026-12-07; the signatures are reviewed in the pull request of the batch.
