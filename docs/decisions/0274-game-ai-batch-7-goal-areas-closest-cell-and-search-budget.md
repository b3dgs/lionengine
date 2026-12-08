# ADR-0274 — Game AI batch 7: goal areas, the closest reachable cell and a search budget, signatures and details

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: the owner (answers of 2026-12-08 to the question round of the batch: the signatures, the costs read, the ring on a whole wrapped axis, the edge rules), the batch within [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md) decision 7; reviewed in its pull request
- Related requirements: `REQ-PATH-003`; kept: `REQ-PATH-002`, `REQ-RT-006`, `REQ-DET-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: supersedes in part [ADR-0232](0232-game-ai-batch-1-a-star-signatures-and-details.md) decisions 4 and 5 (about 32 bytes per cell, and a reached cell read again when it can improve: 40 bytes per cell, the cost read kept, decision 2)

## Context

Batch 7 of [`../features/game-ai.md`](../features/game-ai.md) ("Paths for many units") adds to `GridPathFinder` a search toward a goal area, the closest reachable cell and a budget of cells per call, for the real-time strategy showcase ([`../features/real-time-strategy.md`](../features/real-time-strategy.md), "Movement and group moves" and "Economy"): a worker walks to a free cell beside a tree, a mine or a building, an order to a walled-in cell goes to the closest reachable one, and the searches of every unit share 3,000 cells a step. The page fixes the rules (the area, the heuristic, the option, the budget, the results, the refusals) and leaves the signatures to the batch. The question round of the batch asked the owner the signatures and three points the code showed open; the owner took the recommended option of each.

## Decision

1. **Types (owner).** `record GoalArea(int x, int y, int width, int height, GoalReach reach)`: the bottom-left cell, a size of at least 1 by 1 and a reach, checked at construction; the search refuses an area that is not inside its grid. `enum GoalReach { INSIDE, BESIDE }`. `enum SearchResult { FOUND, PARTIAL, NONE, IN_PROGRESS }`. On `GridPathFinder`: `search(grid, startX, startY, area, budget, path)` starts a search and runs its first part; `resume()` continues it with the same grid, path and budget (the page's rule); `isSearching()`; `getClosedCount()`, the cells closed by the last call of `find`, `search` or `resume`, so that a game shares one budget among several searches in a step (Bog and Bone starts the next request with what is left of its 3,000 cells); `UNLIMITED = Integer.MAX_VALUE`, the budget with no limit, never counted down. The closest reachable cell is a setting, `setClosest(boolean)` and `isClosest()`, off by default, as the wrap-around is. `find` keeps its signature and its result.
2. **The costs read are kept (owner).** The search keeps, for each reached cell, the cost it read in a seventh array: a cell already reached is never read again, its passability and its cost stay as read, so a grid changed between two parts gives a cheapest path of the grid as read (the rule of the page); the two cells beside a diagonal move are read at each move. The arrays hold about 40 bytes per cell, 2.5 MiB for 256 by 256 cells, instead of 32 (ADR-0232 decision 4); ADR-0232 decision 5 (a reached cell read again when the move could improve it) is replaced: the cost kept is the value it read again, so `find` gives the same paths, with fewer reads of the grid.
3. **A cell of the rectangle is never beside it (owner).** A cell is beside an area when it is in the rectangle grown by one cell on each side, taken across the edge of an axis that wraps, and not in the rectangle. This only differs from the ring enumerated cell by cell when the rectangle spans a whole axis that wraps, where the columns of the ring fall on the rectangle's own: there only the rows next to the rectangle are goals.
4. **Edge rules (owner).** A start that is a goal cell gives `FOUND`, a path of one cell and a cost of `0`, whether the closest reachable cell is on or not. A cost refused during a call (under 1, not finite, `NaN`) throws `IllegalArgumentException` naming the cell, abandons the search (`resume` then throws `IllegalStateException`) and leaves the path unchanged. `setWrap` and `setClosest` apply to the next searches: a search in progress keeps the values it started with. A refused call of `search` or `find` changes nothing, the search in progress included; an accepted one abandons it.
5. **One search core.** `find` is the search toward a 1 by 1 area reached inside, with no budget and the closest reachable cell off: its heuristic is computed by the same expression from the same distances, so its paths are unchanged (`GridPathFinderTest` and `GridPathExampleTest` pass unchanged; `GridAreaSearchTest` checks a 1 by 1 area against `find`, cell for cell, on 200 seeded grids, in one call and in parts). The goal and its heuristic live in a package-private `GoalBounds`. A cell is closed when it is taken out of the open set; the goal test is made there; every cell taken out counts toward the budget, the goal included, and a cell taken out again after a strictly cheaper way counts again. A call closes at least one cell: it stops at the budget, at a goal cell or when no cell is left, and the call whose last expansion leaves no open cell ends the search itself. The closest cell is kept at each closing, compared by the heuristic, the cost so far, then the index, on the current costs, so a cell closed again with a lower cost is compared again.
6. **Measured** on the 4-processor cloud container of the batch (JDK 25), by a probe, not in the build, 200 runs after 200 of warm-up: a search over 256 by 256 cells with costs 1 to 4 and a fifth of walls, from a corner to the cells beside a 3 by 3 building at the opposite corner, takes about 10 ms in one call (about 52,000 cells closed with four or eight moves); with a budget of 1,000 cells a call it takes 51 to 53 calls of about 0.2 ms each, the longest from 0.4 to 1.0 ms (up to 4.0 ms in the first rounds of the virtual machine), 10 to 14 ms in all, on two grids of two seeds: the parts cost what the search costs. Over an open grid of cost 1 the search ends in its first call, 0.04 ms with eight moves and 0.1 ms with four. `find` from corner to corner on the same grid: 10.0 to 10.6 ms before the change and 10.0 to 12.0 ms after over three runs, the same within the noise of the container (batch 1 measured 15 ms on its own container). Recorded in [`../testing.md`](../testing.md); no budget.

## Options considered

### Signatures

- **`search` and `resume()`, the closest reachable cell a setting (chosen by the owner).** Benefits: the page's rule as written; six arguments; the same shape as `setWrap`. Costs: a game that shares a step's budget starts a search with what is left and continues it with that budget, reading `getClosedCount`.
- **`resume(int budget)`.** A budget per call. Rejected: it changes the rule of the page ("the next call continues it with the same budget").
- **One `search` that continues when called again with the same arguments, the option an argument.** Rejected: seven arguments and a comparison to tell a new search from a continued one.

### The costs read

- **Keep them in an array (chosen by the owner).** The rule of the page, 8 more bytes per cell.
- **Read them again.** 32 bytes per cell, but a cell reached again after the grid changed is entered at its new cost: the rule of the page broken. Rejected.

### Beside a whole wrapped axis

- **Never a cell of the rectangle (chosen by the owner).** One membership rule.
- **Refuse such an area**, or **the literal ring**, whose columns would fall on the rectangle's own edge columns. Rejected.

## Consequences

- Positive consequences: a worker walks beside a tree or a building, a unit sent to a walled-in place goes to the closest one, and many searches share a budget a step, each giving the path of the same search in one call; no allocation per call.
- Costs / constraints: 40 bytes per cell per finder; one search in progress per finder, so a game queues its requests or keeps a finder per searcher.
- Impact on modules and APIs: `pathfinding` gains `GoalArea`, `GoalReach`, `SearchResult` and, on `GridPathFinder`, `search`, `resume`, `isSearching`, `getClosedCount`, `setClosest`, `isClosest` and `UNLIMITED`; example `GoalAreaExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `GridAreaSearchTest` against a Dijkstra reference to the nearest goal cell and a brute-force closest cell on 200 seeded grids, with budgets 1, 7, 100 and none; `GoalBoundsTest` against a brute-force reference of the goals and the heuristic; arrays, a record and `Math.floorMod` on `int` (native on API 26) only, shared code built by the Android verification job.

## Validation

Within ADR-0272 decision 7, the signatures and points 2 to 4 answered by the owner on 2026-12-08; reviewed in the pull request of the batch.
