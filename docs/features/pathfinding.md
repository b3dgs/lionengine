# Grid distance map

The distance of every cell of a grid to a target, to chase or flee along the shortest way.

- State: Available
- Modules: `pathfinding`
- Requirements: `REQ-PATH-001`
- Decision records (the reasons, opened by number): ADR-0019, ADR-0141, ADR-0462

## What it does

`GridDistances` measures, in one pass, the number of steps between a target and each cell of a grid the game describes. The search of a path with diagonals and costs, and the cost field from several goal areas, are in the same module, in [`game-ai.md`](game-ai.md).

## Rules

- `PathGrid` gives a width and a height in cells and tells whether a cell in range is passable. The grid defines which way its rows count; the search never flips it. A game adapts its map with a few lines, a `TileMap` included.
- `new GridDistances(width, height)` is made for a size. A size that is not positive, or more cells than an `int` counts, is refused.
- `compute(grid, targetX, targetY)` fills the distances, read by `getDistance(x, y)`: `0` at the target, one more for each step to one of the four neighbors, `GridDistances.UNREACHABLE` (`Integer.MAX_VALUE`) for a cell that is impassable or cannot be reached. Before the first search every cell is unreachable.
- `setWrap(wrapX, wrapY)`, both `false` by default: on an axis that wraps, a move off an edge reaches the opposite edge, through passable cells only.
- A `null` grid, a grid of another size, a target out of the grid or impassable is an `IllegalArgumentException`, and the distances are unchanged. A cell out of the grid given to `getDistance` is an `IndexOutOfBoundsException`.

## API

Module `pathfinding`, which depends on `core` only; signatures: [`lionengine-pathfinding.txt`](../agent-pack/api/lionengine-pathfinding.txt). Example: `PathExample`.

## Lifecycle and threads

- One object is kept per target and reused for every search on a grid of its size. Nothing is released.
- Runtime thread only; the grid does not change during a call.
- A search is linear in the cells and allocates nothing.

## Editor impact

None: the module has no data file and no parameter.

## Tests

- `GridDistancesTest`: the rules above, and no allocation per search.
- `PathExampleTest`; `MazeTest` of the showcase checks on every maze of Pearl Puff that each distance is a shortest way.

## Not done

A search bounded by another map stays in the game that needs it (Pearl Puff).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 210
-->
