# Feature: grid distance map (module `pathfinding`)

**Status: VALIDATED** (owner answer of 2026-12-01, [ADR-0141](../decisions/0141-grid-distance-map-in-a-pathfinding-module.md))

- Owner: project owner
- Roadmap phase: Phase 4 (optional module, added at the owner's request of 2026-12-01)
- Affected modules: `pathfinding` (new), `showcase` (Pearl Puff), `examples`
- Requirements: `REQ-PATH-001`
- Applicable ADRs: [`ADR-0141`](../decisions/0141-grid-distance-map-in-a-pathfinding-module.md), [`ADR-0019`](../decisions/0019-loading-resource-policy-and-memory.md) (no allocation in hot paths), [`ADR-0044`](../decisions/0044-java-21-shared-level-and-api-21-constraints.md)
- Open questions involved: `OQ-185` (resolved by ADR-0141)

## Objective

Give any game the distance of every cell of a grid to a target, to chase or flee along the shortest way, without writing the search again.

## Out of scope

Diagonal moves, per-cell costs and A*: decided on 2026-12-07 by [ADR-0230](../decisions/0230-game-ai-a-star-steering-and-state-machines.md) (amending ADR-0141 decision 4), batch 1 of [`game-ai.md`](game-ai.md), in this module; searching from several targets: decided on 2026-12-08 by [ADR-0272](../decisions/0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md), a cost field from several goal areas, batch 8 of [`game-ai.md`](game-ai.md), in this module (`GridDistances` keeps one target); conditional searches (Pearl Puff's `EaterSystem` keeps its own); moving anything along the result; owning a grid or a map.

## Expected behavior

- **Grid:** `PathGrid` gives a width and a height in cells (positive) and `isPassable(x, y)` for a cell in range. The grid defines which way the row `y` counts and the search never flips it. The game adapts its data with a few lines.
- **Search:** a `GridDistances` is built for a grid size and owns its queue and its distances. `compute(grid, targetX, targetY)` fills them, read by `getDistance(x, y)`: the target is `0`, each four-neighbour step adds one, an impassable cell or a cell that cannot be reached is `GridDistances.UNREACHABLE` (`Integer.MAX_VALUE`). On an axis that wraps (`setWrap(wrapX, wrapY)`), a move off an edge reaches the opposite edge (a tunnel), through passable cells only; on the other axis it is not a move.
- **Errors:** a null grid, a grid of another size than the search, a target out of the grid or impassable: `IllegalArgumentException`, nothing written. A size that is not positive, or a grid of more cells than an `int` counts, is refused at construction. A cell out of the grid given to `getDistance` is an `IndexOutOfBoundsException`.
- **Cost and threads:** one pass, linear in the cells; no allocation after construction; runtime thread only, the grid not changing during a call.

## Envisaged APIs / contracts

`com.b3dgs.lionengine.pathfinding.PathGrid` (interface) and `GridDistances` (class), as proposed by the batch and reviewed in its pull request. The module depends on `core` alone; `tilemap` and `pathfinding` do not depend on each other, a `TileMap` is adapted by the game.

## Batches (order)

1. `PathGrid`, `GridDistances`, the example `PathExample`, the migration of the Pearl Puff `Maze` (`REQ-PATH-001`, ADR-0141), done 2026-12-01.

## Lifecycle and concurrency

A search object is created once for a grid size and reused for every search on a grid of that size, on the runtime thread; nothing is released.

## Units and Android/DEX compatibility

Cells and steps, `int` arithmetic. Only `int[]` and `Arrays.fill` (API 1): shared code, listed by the aggregator `pom.xml`, so the Android verification job builds and lints it with the other shared modules.

## Dependencies

`core` (and its test JAR for the allocation measure, test scope). Forbidden: any other engine module, any frontend.

## Tests

- Unit tests: `GridDistancesTest` (open grid, row order, walls and a closed pocket, wrap-around on each axis, a tunnel blocked by a wall, one-cell grid and a corner, reuse of one search, refusals, no allocation per search); `PathExampleTest`.
- Contract tests: none (a single implementation).
- Integration tests: the Pearl Puff maze reads its two distance maps through `GridDistances`; `MazeTest` checks on every maze that each distance is a shortest way (one more than a neighbour, never more than one from any neighbour) and that the exit and the home are `0`; `GameTest` runs on the same distances.
- Platform/performance tests: none.

## State (2026-12-01)

Batch 1 done. Gaps found: Pearl Puff's `EaterSystem` needs a search from several sources and a search bounded by another map (the reach of a puffer before a jelly): they stay in the game, since the contract of ADR-0141 is a single target. They are the first candidates for a later batch if another game needs them. (Since 2026-12-08 the module searches from several goal areas by `CostField`, [`game-ai.md`](game-ai.md) batch 8.)

2026-12-22, review ([ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md)): `GridDistances` keeps its own distances: `setWrap(wrapX, wrapY)`, `compute(grid, targetX, targetY)`, then `getDistance(x, y)`, one object per target kept.

## Acceptance criteria

- [x] Requirements covered.
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility checked by construction (shared module, `int` arrays only); the Android Gradle job runs in CI.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 210
phase: 4
modules: `pathfinding`
requirements: REQ-PATH-001
batches: 1
done: 1 (2026-12-01, ADR-0141)
remaining: none; several goal areas by [`game-ai.md`](game-ai.md) batch 8; conditional searches stay in the game
-->
