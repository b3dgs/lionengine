# ADR-0140 — Grid distance map (breadth-first search) in a new headless module `pathfinding`

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: the owner
- Related requirements: new `REQ-PATH-NNN` to add when accepted (ids assigned then)
- Open questions resolved: `OQ-185` (breadth-first part; the A* part is deferred, see below)
- Supersedes / superseded by: none

## Context

The engine has no path search on a grid. Pearl Puff (ADR-0112) computes the distances of its maze to the house of the jellies and the searches of its computer puffer with its own breadth-first searches (`Maze.distances`, `EaterSystem`): four-neighbour moves over a 35 by 21 grid, an `int[]` of distances filled with `Integer.MAX_VALUE` for unreachable tiles, a preallocated queue, passability from the game's own tile kinds. Any maze, tower defense or turn-based game needs the same.

Constraints: no allocation in hot paths (ADR-0019, REQ-RT-007), `double` and `int` only, no frontend type, Android API 21 (arrays only), `tilemap` depends on `graphics` and `render-api` (a pure grid search should not pull them), `physics` is the collision module (ADR-0021).

## Decision

1. A new optional headless module `pathfinding` (artifact `lionengine-pathfinding`, root package `com.b3dgs.lionengine.pathfinding`) depends on `core` only; nothing in the core graph depends on it. Responsibility: searches over a rectangular grid of cells, given by a passability predicate. It does not own a grid, a map, tiles or an object model, and it does not move anything.
2. The grid is an interface `PathGrid` with the width and the height in cells (positive) and `isPassable(x, y)` (never called out of range). A `TileMap` or any array is adapted by the game with a few lines (the example shows both); `tilemap` does not depend on `pathfinding`, and `pathfinding` does not depend on `tilemap`.
3. First batch, the breadth-first distance map: a reusable object built for a grid size that owns its queue, filled by a call giving the grid, a target cell, an optional horizontal and vertical wrap-around, and a caller array `int[]` of at least `width * height` entries, written in `y * width + x` order with the row index `y` as the grid defines it (no vertical flip). Distances count four-neighbour steps; the target is `0`; an impassable or unreachable cell gets the constant `UNREACHABLE` (`Integer.MAX_VALUE`, as Pearl Puff's `FAR`). A target that is out of range or impassable is refused with `IllegalArgumentException`; a too small array likewise. No allocation after construction (checked by an allocation test as in `ecs`).
4. Diagonal moves, per-cell costs and A* are not part of the first batch: no game needs them yet and the engine adds no API without a game need (`AGENTS.md` section 2). When a game needs a path, an engine change request opens a new question and a later batch of the same module adds it; this ADR does not define it.
5. Android: arrays only, shared code, covered by the DEX job and the API lint like the other shared modules.
6. The Pearl Puff showcase is migrated to the module in the same batch (its two searches removed), with `PathExample` and an `api-index.md` entry. Signatures and Javadoc are proposed in the batch and reviewed in its pull request.
7. Tests: unit tests of the distances on hand-written grids (open, walled, unreachable region, wrap-around on each axis, target on an edge), a parity test against the former `Maze` result on the Pearl Puff layout, the no-allocation test.

## Options considered

### Option A — a new module `pathfinding` (recommended)

Clear boundary: depends on `core` alone, a real isolation benefit (a game without `tilemap` or `graphics` can still use it), room for A* later. Cost: one module (skeleton, declaration in `modules.md`, `interfaces.md` page, `package-info`, DEX job entry).

### Option B — a package in `physics`

Rejected: `physics` is the collision module with a single-package decision (ADR-0031, resolving `OQ-155`; ADR-0021); a path search is not a collision contract.

### Option C — a package in `tilemap`

Rejected: it ties a grid search to the tile map and drags `graphics` and `render-api` into games whose grids are not tile maps; the question's "or a `TileMap`" case is served by the adapter.

### Option D — leave it in the games

Rejected: the game-side duplicate is already written twice (`Maze` and `EaterSystem`) and is the engine change request.

## Consequences

- Positive consequences: a tested, allocation-free search any game can use; the showcase loses its private copies.
- Costs / constraints: a new module in `architecture/modules.md`, `overview.md`, `interfaces.md`, `roadmap.md` (Phase 4 or a later phase), `testing.md`, `traceability.md`; the first batch is small.
- Impact on modules and APIs: new `pathfinding` (and its page `features/pathfinding.md`), `showcase` depends on it.
- Impact on tests and documentation (including Android/DEX compatibility): Java 21 level shared code; `engine-features.md` gets a line when the batch lands.

## Validation

Accepted by the owner on 2026-12-01 (answer "ADR-0138 to ADR-0141 ACCEPTED"). Implementation: one batch per ADR, signatures proposed in the batch and reviewed in its pull request.
