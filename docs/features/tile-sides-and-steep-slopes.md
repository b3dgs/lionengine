# Feature: tile sides, steep slopes, cell marks and the ground under the feet

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game: hills steeper than 45 degrees, walls and ceilings on one side of a tile, cells that hurt, kill or break painted over their tile, and the ground under each foot of a character). The behaviour below restates what [ADR-0229](../decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md), [ADR-0240](../decisions/0240-tile-map-extensions-batch-3-slope-value-query-and-tiled-heights.md), [ADR-0263](../decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md) and [ADR-0132](../decisions/0132-one-way-platform-tiles.md) decided and what this page changes; the choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision). The batch records its final names and the details it fixes in its ADR ([`../../AGENTS.md`](../../AGENTS.md) section 3, point 6).

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `physics` (the steep slope value, the sided box, the mark query), `tilemap` (the tileset, the map queries, `TileMarks`, the tileset file), `traits` (the collision, the ground probe), `level` (the marks of a tile layer), `examples`
- Requirements: `REQ-MAP-021` (sides), `REQ-MAP-022` (steep slopes, amending the range of the heights of `REQ-MAP-014` and `REQ-MAP-020`), `REQ-MAP-023` (cell marks), `REQ-STD-023` (the collision on sides and steep slopes, the ground probe); kept: `REQ-MAP-008`, `REQ-MAP-009`, `REQ-MAP-012`, `REQ-STD-018`, `REQ-EDIT-008`, `REQ-DET-001`, `REQ-RT-006`
- Applicable ADRs: [ADR-0028](../decisions/0028-tile-map-collision-json-definitions-and-storage.md) (collision per tile, rows from the bottom), [ADR-0083](../decisions/0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) (the push-out and the grounded flag), [ADR-0132](../decisions/0132-one-way-platform-tiles.md) (the one-way rule), [ADR-0136](../decisions/0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) (the tile contacts), [ADR-0210](../decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) (swept movers, solid and pushable objects), [ADR-0229](../decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) (orientations, slopes "45 degrees first"), [ADR-0240](../decisions/0240-tile-map-extensions-batch-3-slope-value-query-and-tiled-heights.md) (the `Slope` value and query), [ADR-0263](../decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md) (the collision on slopes), [ADR-0388](../decisions/0388-tileset-file-of-the-engine.md) (the tileset file), [ADR-0380](../decisions/0380-level-module-and-the-level-file.md) and [ADR-0381](../decisions/0381-tile-maps-of-a-level.md) (the level file and its maps), [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) (determinism)
- Open questions involved: none
- Editor impact: the tileset file `lionengine.tileset` gains the sides and the marks of a tile and the wider range of the slope heights; the level file `lionengine.level` gains the marks of a tile layer; both schemas change and are exported by `schema`, checked by `validate`, and covered by the completeness suite and the round trip of `examples` and `showcase` (`REQ-EDIT-003`). No editor tool here: the marks are drawn by [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md) and painted in the level tab by [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md); the level view and the in-game editor read a level with marks unchanged ([ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 9)

## Objective

A platform game draws its hills with tiles of 16 pixels: some rise 1 pixel for 2, some 1 for 1, some 2 for 1, and a surface may end inside a tile, at its top or at its bottom. A tile may block on one side only: a wall on its left, a ceiling under it, whatever its floor. Some cells hurt, kill or break although their tile is harmless elsewhere: the mark is painted over the cell, not given by the tile. And the game asks, for its character, which of its two feet stands on ground, and on what. Today a slope is 45 degrees at most (its heights are in `[0, 1]`, [ADR-0229](../decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md)), a tile is solid on its four sides or a one-way top, a cell holds a tile and an orientation only, and the collision meets a slope by one point.

## Out of scope

Rays (`RayCaster` keeps the solid boxes) and rigid bodies of `dynamics` meeting slopes, sides or marks; a slope that is a ceiling or a wall (a slope is a floor); curved surfaces and a height per column of pixels; sides and marks read from Tiled or LDtk files (the engine's tileset and level files only; raised as an engine change request when a game needs it); the effect of a mark (hurt, kill, break: the game reads the marks and acts); the solid and platform objects in the ground probe (the grounded flag of `Jumpable` tells a game it stands on an object); a mark that changes the collision itself.

## Expected behavior

### Units and conventions

Meters, Y up, cells from the bottom-left, as the tile map ([ADR-0013](../decisions/0013-world-coordinates-and-angles.md), [ADR-0028](../decisions/0028-tile-map-collision-json-definitions-and-storage.md)). A height is a fraction of the side of a cell from its bottom edge; `u` is the place across a cell, `0` at its left edge and `1` at its right edge. A gradient is the rise of a surface over its run, both in cells. A pixel per step is a pixel of the tile picture per update step: with tiles of 16 pixels drawn as cells of 1 m, 4 pixels per step is 0.25 m per step.

### Steep slopes (`REQ-MAP-022`)

- **Heights.** The two heights of a slope tile, at the left and the right edges of its cell, are finite values in `[-1, 2]` (today `[0, 1]`): the surface is the straight line `h(u) = left + (right - left) * u`, of gradient `right - left`, at most 3 (about 71.6 degrees).
- **The floor of a cell at `u`** is `h(u)` where `0 <= h(u) <= 1`; the top of the cell (`1`) where `h(u) > 1` (the cell is full up to its top there: the surface ends on the top edge of the cell); none where `h(u) < 0` (the surface is in the cell below: it ends on the bottom edge). So a rise of 2 for 1 is two cells of one column, `(0, 2)` under `(-1, 1)`; a rise that tops out inside a cell is `(0, 2)` alone, flat at its top from `u = 0.5`; a fall that stops inside a cell is `(1, -1)`, no floor from `u = 0.5`. A slope with both heights in `[0, 1]` is exactly the slope of today.
- **Orientation.** The horizontal flip of a cell swaps its two heights, as today; the vertical and the diagonal bits change nothing (ADR-0229 point 1).
- **The value and the query.** `Slope` keeps its box and its two heights; it gives the floor at an `x` (the batch proposes the form: a test that a floor exists beside the height, never `NaN`) and its gradient. `TileMap.querySlopes` and `SlopeQuery` are unchanged (a slope cell overlapping the area strictly). The surface keeps its end heights beyond the edges of the box, clipped as above (ADR-0240 decision 1, extended).
- **Files.** The tileset file (`slope` with `left` and `right`), the Tiled properties `slope-left` and `slope-right` and the LDtk custom data `{"slope-left": ..., "slope-right": ...}` take values in `[-1, 2]`; another value is refused at its place as today. The writer of the tileset file writes them as they are.

### The collision on steep slopes (`REQ-STD-023`)

Every allowance of the collision on slopes ([ADR-0263](../decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md)) assumes the rise of 45 degrees, the steepest slope of today. Each now uses the steepness `k = max(1, |gradient|)` of the slope it concerns, so that a slope of 45 degrees or gentler behaves exactly as today:

- **from above**: an object meets a slope when its point (the middle of the bottom of its box) at the vertical reference is at or above the surface at its end X less `k` times its horizontal move of the step and `1e-6` m;
- **descending**: a grounded object not moving up is put on a surface at most `k` times (half the width of its box plus its horizontal move) plus `1e-6` m under its point;
- **stepping**: an object whose point stood on a slope is not stopped on X by a solid shape whose top is at most `k` times (half the width of its box plus its horizontal move) plus `1e-6` m above its bottom there, `k` of the slope it stood on;
- every other rule of ADR-0263 holds: landing and climbing from above only, never stopped on X or from below by a slope, the highest floor winning, pushables following, swept movers cast along the surfaces, a grounded object without vertical move having a Y pass.

The test of the page: a box walks up and down slopes of 2 for 1, 1 for 1 and 1 for 2 in both directions, from a flat floor onto each, over every change of slope (2 for 1 to 1 for 1, 1 for 1 to 1 for 2, a slope to a flat top, a top that ends inside a cell), at 1, 2, 3 and 4 pixels per step of tiles of 16 pixels, never leaving the ground (grounded at each step, its point on the surface within `1e-9` m), and comes back; every existing test of the collision passes unchanged.

### Sides of a tile (`REQ-MAP-021`)

- **Four sides.** A tile of a tileset has a set of solid sides among `LEFT`, `RIGHT`, `TOP` (a floor) and `BOTTOM` (a ceiling), as an `int` mask (the batch proposes the constants, a starting point: a final class `TileSides` of `int` constants in `physics`). A tile `SOLID` has its four sides, a tile `ONE_WAY` its top alone: both keep their rules of today exactly (a full box pushing out what overlaps it, ADR-0083; the one-way top, ADR-0132). Any other set, and any set on a slope tile, makes a **sided** tile, new.
- **A sided cell blocks a mover crossing one of its solid sides from outside**, and nothing else. For the box of the mover at its previous position and at its end position:
  - `LEFT`: moving right, the right edge of the box was at or left of the left edge of the cell (within `1e-6` m) and the box overlaps the cell at the end: the mover is put at the left of the cell, its velocity to the right set to `0`, a contact `RIGHT` of the mover reported (its `MoverSide`, named `TileSide` by [ADR-0136](../decisions/0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md));
  - `RIGHT`: the same to the left;
  - `TOP`: the one-way rule (the bottom of the box at or above the top of the cell at the previous position, or at most `1e-6` m under it, ADR-0489, moving down): landed, grounded, a contact `FLOOR`;
  - `BOTTOM`: moving up, the top of the box was at or under the bottom of the cell: put under it, its upward velocity set to `0`, a contact `CEILING`.
  A mover already inside a sided cell is not pushed by a side it was not beyond. The X pass and the Y pass of [ADR-0083](../decisions/0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) apply, the X pass at the previous Y, so a mover walking along a row of sided floors does not catch on their seams.
- **A slope tile with sides** keeps the slope as its floor: `TOP` is refused on a slope tile (`IllegalArgumentException`), `LEFT`, `RIGHT` and `BOTTOM` block as above, whatever its surface.
- **Orientation.** The horizontal flip of a cell swaps `LEFT` and `RIGHT`; the vertical and the diagonal bits change nothing, as for slopes and full tiles.
- **Movers.** The movers of the push-out (role `NONE` and `PUSHABLE`) meet the sides; a swept mover casts its box against them as against the platforms, meeting a side only from outside; solid and platform objects are never moved by them.
- **The query.** `TileMap` gives the sided cells overlapping an area strictly, each its box and its solid sides after the orientation, rows from the bottom up, each from the left, allocating nothing (a starting point: a value `SidedBox` of `physics`, a query interface `SideQuery` with a contract suite in the `physics` test JAR, `TileMap.querySides`; `TileMap` has room for one more method under the quality gate, `java:S1448`, ADR-0240); `query` and `queryPlatforms` return what they return today (the full and the one-way cells). `CollisionSystem` takes it with the other kinds of tiles (`setTiles`, ADR-0463).
- **Files.** The tileset file gives a tile `sides`, a list of `"left"`, `"right"`, `"top"`, `"bottom"`, each at most once, with its `collision` `empty` or `slope`; with `solid` or `one-way` it is refused (their sides are fixed). The writer writes them. Tiled and LDtk give no sides (out of scope).

### Cell marks (`REQ-MAP-023`)

- **Marks.** A mark is a number in `[0, 32)`; a cell holds a set of marks as an `int` mask. The engine gives marks no meaning: a game names them (hurts, kills, breaks, a rope, a climbing edge) and reads them.
- **Where.** `TileMarks` of `tilemap`, a grid of the size of one map with its placement, created by the game for the map that needs marks (a map without marks pays nothing): the own marks of each cell, set, added, removed and read by cell (`IndexOutOfBoundsException` outside the map, nothing changed). A tileset gives marks per tile too (a starting point: `Tileset.setMarks(tile, mask)` and `getMarks(tile)`): **the marks of a cell are its own marks and the marks of the tile it holds** (none for an empty cell). Setting a tile or destroying it does not change the own marks of its cell: the game clears them when it wants (a broken cell, one call).
- **The query.** A query interface of `physics` (a starting point: `MarkQuery`) gives the marks of the cell holding a point (`0` outside the map), and the cells overlapping an area strictly whose marks meet a mask, as boxes, rows from the bottom up, each from the left, allocating nothing. `TileMarks` implements it; `CollisionSystem` takes it beside its other queries for the ground probe and for [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md).
- **Files.** The tileset file gives a tile `marks`, a list of mark numbers. The level file gives a tile layer an optional `marks`, rows of text as its `rows` ([ADR-0380](../decisions/0380-level-module-and-the-level-file.md)): `rows[0]` the bottom row, each row the `width` cells of the layer separated by one space, a cell `.` without own mark or the mask in lower-case hexadecimal without prefix (`1` the mark `0`, `a` the marks `1` and `3`, `80000000` the mark `31`); another count of rows or cells, or a token that is not a mask, refused at its row with the file, the line and the path. The level model keeps the marks of the layer and the maps of the level give the `TileMarks` of each layer that has marks (the batch proposes how). The writer writes them only when a cell of the layer has a mark. The format keeps version `1`: nothing is released, and no reader of an older file exists to keep ([`../../AGENTS.md`](../../AGENTS.md) section 2).
- **Names.** The engine stores numbers; a game gives the names of its marks to its editor launcher (game data of the editor, [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md)) and to the debug drawing of [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md).

### The ground under the feet (`REQ-STD-023`)

- **A probe.** `traits` gives a ground probe over the queries of a `CollisionSystem` (solid shapes, platforms, sides, slopes, marks): for a position `x`, the bottom of a box and a width of the feet, the two feet are the points `x - width / 2` and `x + width / 2` (one point at `x` for a width of `0`). For each foot it finds the highest floor at its `x` whose top is within a window from `up` meters above the bottom to `down` meters under it: a solid top, a platform top, a sided `TOP`, or the floor of a slope at that `x`. It reports for each foot whether a floor was found, its height, its kind (solid, platform, side, slope) and the marks of its cell; and the feet that have ground: none, left, right or both. Allocation-free, with a result object of the caller (a starting point: `GroundProbe` and `GroundContact`).
- **Read only.** The probe moves nothing and changes no flag: the push-out keeps its one point; a game balances a character on an edge, or hurts it on a marked floor, from what the probe tells after the step.
- **Errors.** A width, `up` or `down` negative or not finite: `IllegalArgumentException`.

## Envisaged APIs / contracts

Starting points, the names reviewed in the pull request: in `physics`, the gradient and the floor test of `Slope`, `TileSides`, `SidedBox` and `SideQuery` with `SideQueryContract` in the test JAR, `MarkQuery` with `MarkQueryContract`; in `tilemap`, `Tileset.setSides`, `getSides`, `setMarks`, `getMarks`, `TileMap.querySides`, `TileMarks` (implements `MarkQuery`), the tileset file members `sides` and `marks`; in `traits`, `CollisionSystem.setTiles` (ADR-0463), `setMarkQuery` and their getters, `GroundProbe`, `GroundContact`; in `level`, the marks of `TileLayer` and of `LevelMaps`. No frontend type; `traits` stays free of `tilemap` (the queries are the seam, as today).

## Batches (order)

1. **Sides, steep slopes, marks and the ground probe** (`REQ-MAP-021` to `REQ-MAP-023`, `REQ-STD-023`). Depends on nothing. Files to read: this page; `physics` `Slope`, `SlopeQuery`, `ShapeQuery` and their contract suites; `tilemap` `TileMap`, `TileQueries`, `Tileset`, `TilesetLoader`, `TilesetWriter`, `TilesetSchema`, `TileCollision`; `traits` `CollisionSystem`, `SlopePass`, `SolidPass`, `TilePushOut`, `TileSweep`, `TileSide`, `TileContactListener` and their tests; `level` `TileLayer`, `TileRows`, `LevelReader`, `LevelWriter`, `LevelMaps`; ADR-0263 decisions 2 to 9; the example `SlopeExample`. Acceptance: the tests below; the example `TileSidesExample` (a level of the three slopes, a wall on the left only, a ceiling only, a hurting mark, a box walking and its probe printed). Model: Opus, effort high.

## Lifecycle and concurrency

Runtime thread, as the map and the collision. `TileMarks` lives as long as its map; the game closes nothing (no native resource). The queries are read during the step of the collision; a mark set during a step is read by the next query.

## Units and Android/DEX compatibility

Meters, fractions of a cell, seconds per step. No new Java API or dependency: `int` masks and `double` arithmetic, Java 21 at the Android level of the modules ([`../android-compatibility.md`](../android-compatibility.md)); the batch extends the device test of the slopes (`android/verification`) with a sided cell, a steep slope and a mark.

## Dependencies

`physics` (no new dependency), `tilemap` (on `physics`, as today), `traits` (on `physics`, never on `tilemap`), `level` (on `tilemap`, as today).

## Tests

- Unit tests: the floor of a slope at each `u` for heights in `[-1, 2]` (on the top edge, on the bottom edge, none); the gradient; each refusal of a height, a side set, a mark and a marks row; the marks of a cell (own and of its tile) after `set`, `destroy` and an orientation; the tileset file and the level file written then read again with sides, marks and steep heights.
- Contract tests: `SideQueryContract` and `MarkQueryContract` bound by their references and by `TileMap` and `TileMarks`; `SlopeQueryContract` with steep heights.
- Integration tests: the walk of the page (three slopes, both directions, each change of slope, 1 to 4 pixels per step, never leaving the ground, and back); a wall on the left only stopping a mover from the left and letting it through from the right; a ceiling only stopping a jump from below and letting a mover fall through it from above; a slope tile with a wall; landing on a sided top; the probe on a flat floor, on an edge (one foot), on a slope, on a marked floor, over a gap; the same results with the IDs reversed; every existing test of `CollisionSystem` unchanged.
- Allocation tests: a step of the collision with sides, steep slopes and marks, and the probe, allocate nothing in steady state ([`../testing.md`](../testing.md)).

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **Steep slopes (decision 1).** A: the two edge heights widened to `[-1, 2]`, the line clipped to the cell (full above its top, no floor under its bottom), so the files and the `Slope` value keep their shape and a 45-degree slope stays as today. B: a slope given by the two end points of its segment inside the cell. C: a height per column of pixels of the tile. **Recommended: A.**
2. **Sides of a tile (decision 2).** A: a set of four solid sides per tile, each blocking only a mover crossing it from outside, `SOLID` and `ONE_WAY` being two sets with their rules of today. B: sides per cell, painted over the tile as the marks. **Recommended: A** (the collision comes from the tile; an exception per cell is a mark the game reads).
3. **Cell marks (decision 3).** A: 32 marks per cell in a `TileMarks` grid beside the map, created only where needed, with marks per tile in the tileset, a cell having both; numbers in the files, names given by the game. B: 8 marks in a byte per cell inside `TileMap`. C: marks per tile only. **Recommended: A** (no cost for a map without marks; `TileMap` is at its method limit).
4. **Feet (decision 4).** A: a ground probe the game calls, the push-out keeping its one point. B: a width of the feet on `Collidable`, the push-out standing the box on the higher foot. **Recommended: A** (every existing collision test unchanged; balance and damage are the game's).

## State (2026-12-17)

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 is done ([ADR-0424](../decisions/0424-tile-sides-steep-slopes-cell-marks-and-the-ground-probe.md), which records the final names and the details the batch fixed): the steep slope value, the sides, the marks and the ground probe over `physics`, `tilemap`, `traits` and `level`, with the example `TileSidesExample`. The follow-up is done (2026-12-17): the device tests of `android/verification` (`PhysicsTest`, `TileMapTest`, run on the API 26 emulator) and the marks kept by the editor tool that resizes a level (`edit-live` `TileEdits`).

2026-12-22, review ([ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md) and [ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): `CollisionSystem.setTiles(map)` gives the sides and the slopes with the other tiles, in place of `setSideQuery` and `setSlopeQuery`; the marks stay apart (`setMarkQuery`); `GroundProbe` reads any collision system; `LevelMaps.getMarks(name)` is never `null`.

2026-12-23, follow-up of the review ([ADR-0476](../decisions/0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decisions 6 and 7): a sided cell that enters the rows of a mover by at most 1e-6 m at its top or its bottom is no wall; between two sided cells, or a sided cell and a solid tile, that share the bound, the nearest to the center of the mover is reported.

2026-12-23, answer to the open questions of the review ([ADR-0489](../decisions/0489-the-last-two-tests-of-the-push-out-given-their-tolerance.md)): a sided top is met from at most 1e-6 m under it, and a sided cell stops a mover on Y only in its columns, its box less 1e-6 m at each side. Editor impact: none.

## Acceptance criteria

- [x] Requirements covered (`REQ-MAP-021` to `REQ-MAP-023`, `REQ-STD-023`).
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `TileSidesExample`, its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the "Tile maps" and "Kinematic collision" areas of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (the device test of the slopes extended).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 500
phase: 6
modules: `physics`, `tilemap`, `traits`, `level`, `examples`
requirements: REQ-MAP-021 to REQ-MAP-023, REQ-STD-023
batches: 1
done: 1 (2026-12-17, ADR-0424), follow-up (2026-12-17: device tests, marks kept by the editor tools)
remaining: none
-->
