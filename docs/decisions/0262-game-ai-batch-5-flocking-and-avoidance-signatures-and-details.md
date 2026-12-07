# ADR-0262 — Game AI batch 5: flocking and avoidance signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md) decision 4; reviewed in its pull request
- Related requirements: `REQ-STD-020`
- Open questions resolved: none; opened: `OQ-242`
- Supersedes / superseded by: none

## Context

Batch 5 of [`../features/game-ai.md`](../features/game-ai.md) adds to the `Steering` of batch 4 ([ADR-0255](0255-game-ai-batch-4-steering-signatures-and-details.md)) the behaviors of the neighbours (separation, alignment, cohesion) and the avoidance of the tiles and the objects by ray casts, option B of `OQ-227` point 4 (ADR-0230 decision 4). The feature page fixes the formulas, the neighbours (the objects of a query of the flock within a radius, the object itself excluded, walked in the query order), the ray (from the edge of the object's own box along its heading, of length `max(minimum, |v| * time)`, cast with a `RayCaster` against a `ShapeQuery` and with `CollisionSystem.castRay` against the objects of a mask), the change at the nearest hit and the cases that give nothing. It leaves the signatures and a few details to the batch. The flock is read through the trait readers of [ADR-0157](0157-trait-reader-over-a-query.md); the ray casts are those of [ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md), none of them changed.

## Decision

1. **Signatures.** Four methods of `Steering`, used between `start` and `apply` as the behaviors of batch 4, with the same refusals and the same rule for a weight of `0`:
   - `separate(TraitReader<Transformable> flock, double radius, double weight)`;
   - `align(TraitReader<Transformable> positions, TraitReader<Movable> velocities, double radius, double weight)`, the two readers of the same query (the same `Query` instance), the velocity of a neighbour read at its position in the query;
   - `cohere(TraitReader<Transformable> flock, double radius, double weight)`;
   - `avoid(RayCaster caster, ShapeQuery shapes, CollisionSystem objects, int mask, double lookAhead, double minimum, double weight)`.

   A flock is a reader of a query rather than a list of objects: the game creates it once with its query (ADR-0157), the steering reads it without allocation, and the size of the query is the count walked. The caster is the game's, one per system, so its buffer grows once (a warm-up cost, as `RayCaster` states).
2. **The neighbours.** A neighbour is an object of the reader other than the steered one, compared by identity with the `Transformable` given to `start`, whose squared distance to the object is under the squared radius (strict, as the radius of `flee`; no square root for the test). A radius of `0` gives no neighbour. An object outside the query excludes nothing: a member at its position is a neighbour. A neighbour at the same position counts for the alignment and the cohesion and gives no direction to the separation. The sums are taken in the query order.
3. **The formulas.** Separation: `w` is the sum, over the neighbours at a distance `d > 0`, of the unit vectors away from each one scaled by `1 - d / radius`; its length limited to `1`, `Δv = s * w`; nothing when `w` is zero. Alignment: `Δv = mean(v_j) - v`. Cohesion: the seek of batch 4 toward the mean position, so `Δv = -v` when that mean is the position of the object. Without a neighbour, none adds anything. Every behavior checks the maximum speed (an infinite one is refused at the first behavior, as in batch 4), the alignment included, which does not use it.
4. **The ray.** The heading is the unit vector of the velocity, `+X` when the object does not move, as for the wander. The box is that of the `Transformable`: its position at the center, its width and height. The ray starts where the heading, from the center, leaves the box grown on each side by four ulps of `|x| + |y| + width / 2 + height / 2`, the coordinate of the side it leaves by taken exactly: strictly outside the box, so an object whose collision shape lies within its box (a box of the same size, a circle of half its smaller side) never meets itself. From the exact edge, the rounding of the position put the origin inside such a circle for 393,067 of 1,000,000 rays along an axis (positions up to `10^5` m, sizes 0.05 m to 3 m), where the ray gives a hit at `0` with a normal `(0, 0)` and hides any other: with the margin, none. The length is `max(minimum, |v| * lookAhead)`.
5. **The nearest hit.** The shapes are cast first with `RayCaster.cast`, then the objects with `CollisionSystem.castRay` (those of its last step, in the layers of the mask, triggers never): the object is kept only when its fraction is strictly smaller, so on a tie the shape is kept. At the nearest hit, `Δv = s * (1 - f) * n`; nothing when nothing is hit or when its normal is `(0, 0)`, that is when the ray starts inside a shape or an object: one that touches the box of the object contains the grown origin. A game without tiles gives a query that finds nothing, `(area, results) -> 0`; a mask of `0` meets no object.
6. **Determinism and allocation.** Only `Math.sqrt`, sums in the query order and the casts of ADR-0210: the same world and calls give the same velocities, bit for bit. Nothing is allocated per object or step once the caster's buffer fits: `FlockAllocationTest` steps 200 objects with every behavior, the movement and the collision.
7. **The cost.** Each of the three behaviors of the neighbours walks the whole query, `n²` for a flock of `n` (a spatial index is not in the scope of the batch): measured by `FlockBenchmarkTest` (tag `benchmark`), 200 objects in a median step of 0.39 ms and 1,000 in 6.7 ms, recorded in [`../testing.md`](../testing.md), "Measured budgets".

## Options considered

### A list of objects or of positions for the flock

Rejected: the game would copy its query into a list at each step, or keep both in step; a reader is created once and follows its query (ADR-0157).

### One `flock(...)` call for the three behaviors, walking the query once

Rejected: the feature page names three behaviors with their own weights, and a game may use one alone (the showcase batch uses the separation only); three walks cost three times one, measured.

### The ray from the exact edge of the box

Rejected: it meets the object's own circle in two rays in five along an axis (decision 4), and then hides the obstacles ahead.

### Several rays, or the box of the object swept along its heading

Not taken: the feature page states one ray. The gap it leaves is `OQ-242`.

## Consequences

- Positive consequences: a flock keeps apart, aligns and stays together, and turns from the walls and the objects ahead, with a few calls in its game system, deterministically and without allocation.
- Costs / constraints: one ray keeps the heading of an object off a shape, not its whole body, and a ray that starts inside a shape gives nothing, so an object pressed into a shape by its neighbours goes on into it. `FlockExample` gives each pillar a collision shape grown by half a bird and as much again, and a low cohesion; at the same density a flock of 30 birds still pressed one 0.14 m into a pillar (`OQ-242`). The cost of a flock grows with the square of its size.
- Impact on modules and APIs: `Steering` gains `separate`, `align`, `cohere` and `avoid` (no new type, no new dependency: `traits` already uses `ecs` and `physics`); example `FlockExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `SteeringFlockTest`, `SteeringAvoidTest`, `FlockTest`, `FlockAllocationTest`, `FlockBenchmarkTest` (benchmark), `FlockExampleTest`; `Math` only, shared code on API 26.

## Validation

Within ADR-0230, accepted by the owner on 2026-12-07; the signatures are reviewed in the pull request of the batch.
