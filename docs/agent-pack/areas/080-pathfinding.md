# Pathfinding

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Find the distance of every cell of a grid to a target, to chase or flee along the shortest way

- Module: `pathfinding`
- Types: `PathGrid`, `GridDistances`
- Example: `PathExample`
- Since: 11.0.0

implement `PathGrid` over your data (`getWidth`, `getHeight`, `isPassable(x, y)`); `new GridDistances(width, height)` once per target kept, `setWrap(wrapX, wrapY)` for tunnels, then `compute(grid, targetX, targetY)` and `getDistance(x, y)`, `y` as your grid counts it; the target is `0`, walls and unreachable cells `GridDistances.UNREACHABLE`; a target out of the grid or impassable is refused; no allocation per call; runtime thread (REQ-PATH-001, ADR-0141, ADR-0462)

## Find the cheapest path between two cells of a grid with costs per cell, with four or eight moves

- Module: `pathfinding`
- Types: `CostGrid`, `GridMoves`, `GridPathFinder`, `GridPath`
- Example: `GridPathExample`
- Since: 11.0.0

implement `CostGrid` over your data (`getWidth`, `getHeight`, `isPassable(x, y)`, and `getCost(x, y)`, at least `1`, `1` by default); `new GridPathFinder(width, height, GridMoves.EIGHT)` and `new GridPath(width * height)` once, `setWrap(wrapX, wrapY)` for tunnels, then `find(grid, startX, startY, goalX, goalY, path)`: `true` with the cells from start to goal (`getLength`, `getX(i)`, `getY(i)`) and `getCost()`, `false` and an empty path when the goal cannot be reached or is impassable, such as a click on a wall (a goal out of the grid is refused; `GridPathExample.moveTo`, ADR-0475); a diagonal costs `GridPathFinder.DIAGONAL` times the cell and never cuts a corner; no allocation per call; runtime thread (REQ-PATH-002, ADR-0230, ADR-0232)

## Send a unit beside a building, a tree or any area of a grid, to the closest reachable cell when the area is walled in, a search spread over several steps by a budget of cells a call

- Module: `pathfinding`
- Types: `GoalArea`, `GoalReach`, `GridPathFinder`, `SearchResult`, `GridPath`
- Example: `GoalAreaExample`
- Since: 11.0.0

`new GoalArea(x, y, width, height, GoalReach.BESIDE)` for the free cells around a footprint (its own cells need not be passable), `GoalReach.INSIDE` for the cells of the rectangle; `setClosest(true)` once for the closest reachable cell (`SearchResult.PARTIAL`); `search(grid, startX, startY, area, budget, path)` at a step, then `resume()` at the next ones while it returns `SearchResult.IN_PROGRESS` (`GridPathFinder.UNLIMITED` for one call); the path is written at the end, the same as in one call; `getClosedCount()` tells the cells a call closed, to share a budget among searches; one search in progress per finder, `find` or a new `search` abandons it; no allocation per call; runtime thread (REQ-PATH-003, ADR-0272, ADR-0274)

## Send every unit home to the nearest of several places (town halls, depots) from wherever it is, in one computation

- Module: `pathfinding`
- Types: `CostField`, `GoalArea`, `CostGrid`
- Example: `GoHomeExample`
- Since: 11.0.0

`new CostField(width, height, GridMoves.EIGHT, maxSources)` once; `addSource(new GoalArea(x, y, width, height, GoalReach.BESIDE))` for each place (`clearSources()` when they change); `compute(grid)` again only when the sources or the passability change; a unit walks by `getNext(x, y)`, the next cell as `y * width + x` (`CostField.NONE` on a goal cell or a cell not reached), `getCost(x, y)` the cost home (`Double.POSITIVE_INFINITY` when not reached), `isReached(x, y)`; no source or none passable leaves every cell not reached; the same field on every platform, no allocation per call; runtime thread (REQ-PATH-004, ADR-0272, ADR-0278)

## Give each unit of a group its own destination around a target

- Module: `pathfinding`
- Types: `CostField`, `GoalArea`
- Example: `GroupMoveExample`
- Since: 11.0.0

`computeNearest(grid, area, limit, cells)` writes the `limit` passable cells nearest the area by the cost of their path from it, nearest first (by cost, then index), into an `int[]` of at least `limit` cells, and returns how many (fewer when fewer are reached); the sources of the field are kept; the game assigns the cells to its units (the example: from the unit nearest the target, each takes the free cell nearest to itself), then finds each path with `GridPathFinder.search` under a shared budget (REQ-PATH-005, ADR-0272, ADR-0278)
