# Feature: ropes and climbing edges

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game: a character falling past a horizontal rope or the edge of a ledge catches it with its hands, moves along it, climbs up, lets go or jumps from it). It builds on the cell marks of [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md); the choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision). Batch 2, the climb down from a line the character stands on (asked by a game in issue [#1382](https://github.com/b3dgs/lionengine/issues/1382)), was validated by the owner on 2026-12-18, answer "Accept all A". Each batch records its final names and the details it fixes in its ADR.

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `traits` (the trait and the system), `examples`; it reads the cell marks through the `physics` query of [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md)
- Requirements: `REQ-STD-024` (new); kept: `REQ-MAP-023`, `REQ-STD-005`, `REQ-STD-023`, `REQ-DET-001`, `REQ-RT-006`
- Applicable ADRs: [ADR-0011](../decisions/0011-ecs-dynamic-objects-traits-and-standard-traits.md) and [ADR-0034](../decisions/0034-camera-and-ecs-defaults-noise-clamp-slots-capacities-events-shapes.md) (traits, systems and their slots), [ADR-0083](../decisions/0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) (the push-out and the grounded flag), [ADR-0263](../decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md) (the collision on slopes), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) (the parameters of a trait factory), [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) (determinism); the ADR of [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) (the marks and their query)
- Open questions involved: none
- Editor impact: a new trait factory with its parameter schema (the hands, the catch distance, the delay, the kinds), checked by the completeness suite and edited in the object editors like every trait; the marks of a rope or an edge are painted by [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md) and drawn by [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md)

## Objective

A character falls past a horizontal rope stretched between two trees: its hands catch it, it hangs, moves hand over hand along it, climbs onto it or drops, or jumps from it. A ledge works the same: the hands catch its edge while falling, and the character pulls itself up onto the ledge. Which cells are ropes or edges is painted on the level as marks of cells ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md), "Cell marks"); how far the hands reach and how long after letting go they may catch again are parameters of the character. The way back of the climb up: a character standing on a rope or on the edge of a ledge climbs down to hang from it (batch 2).

## Out of scope

Ropes that swing, sag or slope (a hanging line is horizontal); vertical ropes, ladders and chains climbed up and down; standing and walking on a rope (a rope cell's tile is a floor only if the game gives it one, such as a one-way platform), but for the climb down from it (rule 7); hanging from an object (a moving rope); the animation of the climb (the game plays it; the engine moves the character at the end of the climb); the input (the game calls the operations from its actions).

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
7. **Climb down** (an operation the game calls, batch 2, the mirror of the climb up): a free hanger whose `Jumpable` is grounded on a line under its feet (the cells under the bottom of its box whose marks meet a kind that allows climbing and that the hanger catches, the line of the kind at the height of the bottom of the box) climbs down to hang from it, if its box hanging there overlaps no solid shape of the collision; else (in the air, no such line, the box overlapping a solid shape) the call returns `false` and nothing changes. During the climb, for the climb duration of the trait, it is climbing, the direction told by the trait: held where it stood, without gravity and without falling. At its end it hangs from the line, its hands on it at the X the middle of the bottom of its box stood at (kept inside the span), its velocity `0`, not grounded. A standing character reaches a rope only if the game gives the rope's cell a floor that is not a solid shape, such as a one-way platform.

- **Events.** Catching, letting go, jumping and the end of a climb are reported to listeners of the system (a starting point: `HangListener` with the object, the kind and the line), synchronously in the step, in ascending ID. A climb down reports `CLIMB` at its start, in the call, and `CATCH` at its end; the direction of the trait tells it from the end of a climb up.
- **With the collision.** A hanging or climbing hanger is still a mover of the push-out on X (a wall stops it moving along a rope); it is never grounded while hanging. A catch happens before the push-out of the same step, so a falling hanger catches an edge before it lands on the floor under it only if its hands reach the line first.
- **Determinism and cost.** The result depends only on the positions, the velocities, the marks and the IDs; no allocation per step once the query buffer fits.

## Envisaged APIs / contracts

Starting points: `Hanger`, `HangerFactory`, `HangKind`, `HangSystem` (`SLOT`, the operations `climb(id)`, `release(id)`, `jump(id, vx, vy)`, and `descend(id)` of batch 2 with `Hanger.isDescending()`), `HangListener`, in `traits`; the mark query of `physics` from [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md). No frontend type, no `tilemap` type in `traits`.

## Batches (order)

1. **Hanging on ropes and edges** (`REQ-STD-024`). Depends on [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) batch 1 (the marks). Files to read: this page; the "Cell marks" section of that page and its ADR; `traits` `CollisionSystem`, `MovementSystem`, `GravitySystem`, `Jumpable`, `JumpSystem`, `TrackSystem` (a system with operations on its objects) and their tests; `TileMarks` and `MarkQuery`. Acceptance: the tests below; the example `RopeExample` (a box falling past a rope, moving along it, letting go, catching a second rope two tiles under it after the delay, and climbing onto a ledge). Model: Opus, effort high.
2. **Climbing down from a line** (`REQ-STD-024`, issue [#1382](https://github.com/b3dgs/lionengine/issues/1382)). Depends on batch 1. Files to read: this page (rule 7, decisions 3 to 9); `HangSystem`, `Hanger`, `HangState`, `HangEvent`, `HangListener` and their tests; `RopeExample`. Acceptance: an object standing on a rope line and one on a ledge line climb down (`true`, climbing and descending for the duration, then hanging with the hands on the line, the listener told `CLIMB` then `CATCH`), then move along, climb up, let go and jump as before; `false` and nothing changed in the air, on a kind without climb, on a kind the hanger does not catch and when the hanging box would overlap a solid shape; the existing tests unchanged; `RopeExample` climbs down once. Model: Opus, effort high.

## Lifecycle and concurrency

Runtime thread, as every system of the world. The system holds the kinds and the query; it owns nothing to close.

## Units and Android/DEX compatibility

Meters, seconds, meters per second. No new Java API or dependency; the batch runs its headless tests on Android through the existing device test of `traits`.

## Dependencies

`traits` on `ecs` and `physics`, as today; never on `tilemap`.

## Tests

- Unit tests: the parameters of the trait and their refusals; the lines of a row of marks (runs, gaps, two kinds side by side).
- Integration tests: a fall onto a rope caught (hands on the line, velocity `0`, the event); a fall beside the span not caught; the catch distance (a line passed just over is caught with a distance, missed without); moving along a rope and stopped at its end; a wall stopping the move; an edge that does not allow moving; climbing up onto a ledge, refused under a ceiling; letting go; jumping; no catch again before the delay, a catch after it; two ropes 2 tiles apart: letting go of the upper one, the lower one is caught after the delay and not before; a moving-up hanger never caught; the same results with the IDs reversed.
- Integration tests of the climb down (batch 2): a box standing on a rope given a one-way floor, and one on the edge of a ledge, climb down (climbing and descending for the duration, held where they stood, then hanging with the hands on the line, velocity `0`, not grounded, `CLIMB` then `CATCH`), then move along, climb up, let go and jump as before; refused with nothing changed in the air, on a kind without climb, on a kind not caught, over a solid tile, away from a line, without marks, without a `Jumpable`, while hanging or climbing; the hands kept inside the span; a call from a system after the movement ending as a call between the steps.
- Allocation tests: a step with hangers catching, hanging and moving allocates nothing in steady state; so do rounds of climbing down and up.

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **Where the hanging lives (decision 1).** A: a trait and a standard system of `traits`, the kinds declared by the game, the operations called from its input. B: only a query of the lines in `physics`, the game moving its character itself. **Recommended: A** (the rules of the catch and of the delay are the same for every game, and their tests live with the collision).
2. **The catch (decision 2).** Taken by the agent to keep the round of the owner within fifteen questions, reversible, reviewed in the pull request of the batch; A: the hands cross the line during the step, widened upward by the catch distance, only while not moving up. B: the hands within the catch distance of the line, in any direction. **Recommended: A** (a character jumping up through a rope does not stick to it).

Batch 2, asked in one round on 2026-12-18 from issue [#1382](https://github.com/b3dgs/lionengine/issues/1382) and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

3. **The call.** A: `HangSystem.descend(id)`, the mirror of `climb(id)`, `false` with nothing changed when it does not apply. B: `climb(id)` goes down when the object stands on a line. **Recommended: A.**
4. **The lines.** A: a line under the feet, the cells under the bottom of the box whose marks meet a kind with `climb` set that the hanger catches (`setKinds`), at the height of the kind, the object grounded on it. B: ropes only, kinds with `move` and `climb`. **Recommended: A.**
5. **The refusals.** A: in the air, no such line, or the box hanging from the line overlaps a shape of `setShapeQuery`. B: only in the air. **Recommended: A.**
6. **During the climb.** A: `CLIMBING` for `getClimbDuration()`, `getClimbLeft()` counts down, no gravity and no fall; the transform moves at the end, as for `climb` (the animation is the game's). B: the transform slides along the climb. **Recommended: A.**
7. **The direction.** A: `Hanger.isDescending()`, the state `CLIMBING` both ways: no new value of an enum a game may switch on. B: a new `HangState.DESCENDING`. **Recommended: A.**
8. **The events.** A: `CLIMB` at the start, as `climb` sends it, `isDescending()` telling the direction; `CATCH` at the end, hanging from the line, hands on it, X of the hands kept, velocity `0`, not grounded. B: a new `HangEvent.DESCEND`. **Recommended: A.** (How the batch reads "as `climb` sends it" and "X of the hands kept": [ADR-0444](../decisions/0444-climbing-down-from-a-line-the-hanger-stands-on.md), points 3 and 6.)
9. **This page.** A: the page `ropes-and-climbing-edges.md` gains the climb down in its objective, behavior, tests and a batch 2; "standing and walking on a rope" stays out of scope but for the climb down. B: a new feature page. **Recommended: A.**

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done on 2026-12-17 ([ADR-0426](../decisions/0426-ropes-and-climbing-edges-the-hanger-and-the-hang-system.md)): `Hanger`, `HangKind`, `HangSystem`, `HangListener`, `HangEvent`, `HangState` in `traits`, the example `RopeExample`; the details the batch fixed (the hands relative to the middle of the top of the box, the climb centered on the hands, the mark and shape queries given by setters) are in its ADR. `lionengine:hanger` is registered in the editor by `EngineExtension` since the batch of [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md) ([ADR-0428](../decisions/0428-projectiles-entries-checkpoints-and-exits-of-a-level.md)). Remaining outside this page's batch: the device test of `android/verification`. Batch 2 done on 2026-12-18 ([ADR-0444](../decisions/0444-climbing-down-from-a-line-the-hanger-stands-on.md)): `HangSystem.descend(id)` and `Hanger.isDescending()`, `RopeExample` climbing back down from the ledge; the details it fixed (the hands at the X of the middle of the bottom of the box, kept inside the span; the line read at the position or the previous one; `CLIMB` reported in the call) are in its ADR. The device tests of `android/verification` cover the climb down too (`TraitsTest.testClimbDown`, and `testClimbingEdge` climbing back down), passed on the API 26 emulator on 2026-12-18.

2026-12-22, review ([ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): `new HangSystem(world, kinds[, excluded])`, `Jumpable` optional; `HangKind.rope(marks)` and `HangKind.ledge(marks)`; `setTiles(shapes)` replaces `setShapeQuery`; `addHangListener` and `removeHangListener`, an unknown listener refused. A climb or a climb down is no longer refused by a rounding: the boxes are compared with a tolerance of 1e-6 m, and the box ends out of the side and on the top it touches.

## Acceptance criteria

- [x] Requirement covered (`REQ-STD-024`), the climb down of batch 2 included.
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `RopeExample`, its rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Kinematic collision" area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (the device tests `TraitsTest.testRope` and `testClimbingEdge` on the API 26 emulator, 2026-12-18). Batch 2 adds no JDK API (`double` arithmetic and `Math.clamp`, verified there); the climb down is verified by `TraitsTest.testClimbDown` and by `testClimbingEdge` climbing back down, on the API 26 emulator, 2026-12-18.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 505
phase: 6
modules: `traits`, `examples`
requirements: REQ-STD-024
batches: 2
done: 1 (2026-12-17, ADR-0426), 2 (2026-12-18, ADR-0444)
remaining: none
-->
