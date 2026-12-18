# Feature: ropes and climbing edges

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game: a character falling past a horizontal rope or the edge of a ledge catches it with its hands, moves along it, climbs up, lets go or jumps from it). It builds on the cell marks of [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md); the choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision). The batch records its final names and the details it fixes in its ADR.

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `traits` (the trait and the system), `examples`; it reads the cell marks through the `physics` query of [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md)
- Requirements: `REQ-STD-024` (new); kept: `REQ-MAP-023`, `REQ-STD-005`, `REQ-STD-023`, `REQ-DET-001`, `REQ-RT-006`
- Applicable ADRs: [ADR-0011](../decisions/0011-ecs-dynamic-objects-traits-and-standard-traits.md) and [ADR-0034](../decisions/0034-camera-and-ecs-defaults-noise-clamp-slots-capacities-events-shapes.md) (traits, systems and their slots), [ADR-0083](../decisions/0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) (the push-out and the grounded flag), [ADR-0263](../decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md) (the collision on slopes), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) (the parameters of a trait factory), [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) (determinism); the ADR of [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) (the marks and their query)
- Open questions involved: none
- Editor impact: a new trait factory with its parameter schema (the hands, the catch distance, the delay, the kinds), checked by the completeness suite and edited in the object editors like every trait; the marks of a rope or an edge are painted by [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md) and drawn by [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md)

## Objective

A character falls past a horizontal rope stretched between two trees: its hands catch it, it hangs, moves hand over hand along it, climbs onto it or drops, or jumps from it. A ledge works the same: the hands catch its edge while falling, and the character pulls itself up onto the ledge. Which cells are ropes or edges is painted on the level as marks of cells ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md), "Cell marks"); how far the hands reach and how long after letting go they may catch again are parameters of the character.

## Out of scope

Ropes that swing, sag or slope (a hanging line is horizontal); vertical ropes, ladders and chains climbed up and down; standing and walking on a rope (a rope cell's tile is a floor only if the game gives it one); hanging from an object (a moving rope); the animation of the climb (the game plays it; the engine moves the character at the end of the climb); the input (the game calls the operations from its actions).

## Expected behavior

### Hanging lines

- **Kinds.** A game declares the kinds of hanging lines a character can catch, each with: the marks that make a cell of that kind (a mask, read through the mark query), whether moving along it is allowed, whether climbing up onto it is allowed, and the height of the line in its cell (a fraction of the side of the cell, `1` its top by default). A starting point: a record `HangKind(marks, move, climb, height)`; the two kinds of the game are a rope (move yes, climb no) and an edge (move no, climb yes).
- **A line** is a run of consecutive cells of one row marked with the marks of one kind: it spans from the left edge of its first cell to the right edge of its last cell, at the height of its kind. Two cells of the same row and kind with a gap between them are two lines.

### The trait and the system

- **`Hanger`** (a starting point for the name), a trait of `traits`, data only: the point of the hands relative to the position of the object (default: the middle of the top of its `Collidable` box), the catch distance (meters, at least `0`, default `0`), the delay before catching again (seconds, at least `0`, default `0.25`), the kinds it catches (an index set of the kinds of its system), its state (free, hanging, climbing), the line held and the time left before it may catch again. Its factory reads its parameters through their schema ([ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md)).
- **`HangSystem`**, a standard system over the objects with a `Transformable`, a `Movable` and a `Hanger`, given the kinds and the mark query, in a slot between `MovementSystem` (3000) and `CollisionSystem` (4000), after the track riders (3100): a starting point `3200`.

### Rules, at each step, for each hanger in ascending ID

1. **Catch.** A free hanger whose delay is over and whose vertical velocity is not upward catches a line of a kind it catches when its hands' X is inside the span of the line (edges included) and the line is between its hands at the previous position and its hands at the end of the step widened upward by the catch distance: `handsEnd - catchDistance <= line <= handsPrevious` (Y up). When several lines qualify, the highest one is caught, then the lowest ID of kind. The hanger is put with its hands on the line, its velocity set to `0`, its grounded flag cleared, its state hanging.
2. **Hanging.** A hanging hanger stays with its hands on the line: the gravity and the vertical move of the step are cancelled; its horizontal velocity moves it along the line when its kind allows it, and stops at the ends of the span (the hands at the end, the horizontal velocity set to `0`), else its horizontal velocity is set to `0`.
3. **Climb up** (an operation the game calls on a hanging hanger of a kind that allows it): the hanger is moved up so that the bottom of its box stands on the line at its X, if its box fits there (no solid shape of the collision overlapping it); else the call returns `false` and nothing changes. The move is done after a duration given by the trait (seconds, at least `0`, default `0`: at once); during it the hanger is climbing: not moved, not pushed out, not caught. At the end it is free and standing (the grounded flag set by the next push-out).
4. **Let go** (an operation): the hanger becomes free and falls; its delay starts.
5. **Jump** (an operation with a velocity): the hanger becomes free with that velocity; its delay starts.
6. **Lost line.** A line whose marks are removed while it is held is let go at the next step, as by the operation.

- **Events.** Catching, letting go, jumping and the end of a climb are reported to listeners of the system (a starting point: `HangListener` with the object, the kind and the line), synchronously in the step, in ascending ID.
- **With the collision.** A hanging or climbing hanger is still a mover of the push-out on X (a wall stops it moving along a rope); it is never grounded while hanging. A catch happens before the push-out of the same step, so a falling hanger catches an edge before it lands on the floor under it only if its hands reach the line first.
- **Determinism and cost.** The result depends only on the positions, the velocities, the marks and the IDs; no allocation per step once the query buffer fits.

## Envisaged APIs / contracts

Starting points: `Hanger`, `HangerFactory`, `HangKind`, `HangSystem` (`SLOT`, the operations `climb(id)`, `release(id)`, `jump(id, vx, vy)`), `HangListener`, in `traits`; the mark query of `physics` from [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md). No frontend type, no `tilemap` type in `traits`.

## Batches (order)

1. **Hanging on ropes and edges** (`REQ-STD-024`). Depends on [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) batch 1 (the marks). Files to read: this page; the "Cell marks" section of that page and its ADR; `traits` `CollisionSystem`, `MovementSystem`, `GravitySystem`, `Jumpable`, `JumpSystem`, `TrackSystem` (a system with operations on its objects) and their tests; `TileMarks` and `MarkQuery`. Acceptance: the tests below; the example `RopeExample` (a box falling past a rope, moving along it, letting go, catching a second rope two tiles under it after the delay, and climbing onto a ledge). Model: Opus, effort high.

## Lifecycle and concurrency

Runtime thread, as every system of the world. The system holds the kinds and the query; it owns nothing to close.

## Units and Android/DEX compatibility

Meters, seconds, meters per second. No new Java API or dependency; the batch runs its headless tests on Android through the existing device test of `traits`.

## Dependencies

`traits` on `ecs` and `physics`, as today; never on `tilemap`.

## Tests

- Unit tests: the parameters of the trait and their refusals; the lines of a row of marks (runs, gaps, two kinds side by side).
- Integration tests: a fall onto a rope caught (hands on the line, velocity `0`, the event); a fall beside the span not caught; the catch distance (a line passed just over is caught with a distance, missed without); moving along a rope and stopped at its end; a wall stopping the move; an edge that does not allow moving; climbing up onto a ledge, refused under a ceiling; letting go; jumping; no catch again before the delay, a catch after it; two ropes 2 tiles apart: letting go of the upper one, the lower one is caught after the delay and not before; a moving-up hanger never caught; the same results with the IDs reversed.
- Allocation tests: a step with hangers catching, hanging and moving allocates nothing in steady state.

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **Where the hanging lives (decision 1).** A: a trait and a standard system of `traits`, the kinds declared by the game, the operations called from its input. B: only a query of the lines in `physics`, the game moving its character itself. **Recommended: A** (the rules of the catch and of the delay are the same for every game, and their tests live with the collision).
2. **The catch (decision 2).** Taken by the agent to keep the round of the owner within fifteen questions, reversible, reviewed in the pull request of the batch; A: the hands cross the line during the step, widened upward by the catch distance, only while not moving up. B: the hands within the catch distance of the line, in any direction. **Recommended: A** (a character jumping up through a rope does not stick to it).

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done on 2026-12-17 ([ADR-0426](../decisions/0426-ropes-and-climbing-edges-the-hanger-and-the-hang-system.md)): `Hanger`, `HangKind`, `HangSystem`, `HangListener`, `HangEvent`, `HangState` in `traits`, the example `RopeExample`; the details the batch fixed (the hands relative to the middle of the top of the box, the climb centered on the hands, the mark and shape queries given by setters) are in its ADR. `lionengine:hanger` is registered in the editor by `EngineExtension` since the batch of [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md) ([ADR-0428](../decisions/0428-projectiles-entries-checkpoints-and-exits-of-a-level.md)). Remaining outside this page's batch: the device test of `android/verification`.

## Acceptance criteria

- [x] Requirement covered (`REQ-STD-024`).
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `RopeExample`, its rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Kinematic collision" area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (the device tests `TraitsTest.testRope` and `testClimbingEdge` on the API 26 emulator, 2026-12-18).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 505
phase: 6
modules: `traits`, `examples`
requirements: REQ-STD-024
batches: 1
done: 1 (2026-12-17, ADR-0426)
remaining: none
-->
