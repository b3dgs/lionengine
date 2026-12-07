# Feature: game AI (A* paths, steering, state machines for AI and animation)

**Status: VALIDATED** (written on 2026-12-07 for rank 16 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4, at the owner's request, and validated the same day by the owner's answers to `OQ-227`: the recommended option of points 1, 2 and 3, option B of point 4; recorded by [ADR-0230](../decisions/0230-game-ai-a-star-steering-and-state-machines.md), ACCEPTED.) The point numbers below are those of `OQ-227`.

- Owner: project owner
- Roadmap phase: 5–6 (before or during the first game: an enemy that walks around the walls, a guard that patrols, chases and gives up, a flock, a character whose animation follows its state; [`../roadmap.md`](../roadmap.md))
- Affected modules: `pathfinding` (A*), `core` (state machine), `graphics` (animation states), `traits` (steering), `examples`; optional: `showcase`
- Requirements: `REQ-PATH-002` (R1), `REQ-FSM-001` (R2), `REQ-ANIM-004` (R3), `REQ-STD-019` (R4), `REQ-STD-020` (R5); kept: `REQ-PATH-001`, `REQ-ANIM-002`, `REQ-DET-001`, `REQ-RT-006`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0141`](../decisions/0141-grid-distance-map-in-a-pathfinding-module.md) (module `pathfinding`, its decision 4 amended by ADR-0230), [`ADR-0058`](../decisions/0058-animator-transitions-finish-and-frame-advance.md) (`Animator` states and the finish of a `ONCE` animation), [`ADR-0080`](../decisions/0080-standard-traits-transformable-movable-capture-and-movement.md) (`Transformable`, `Movable`, the movement at slot 3000), [`ADR-0137`](../decisions/0137-standard-traits-factories-of-the-standard-trait-ids.md) (factories of the standard trait IDs), [`ADR-0157`](../decisions/0157-trait-reader-over-a-query.md) (trait reader over a query), [`ADR-0194`](../decisions/0194-tweens-timers-and-easing-in-core.md) (the shape of the small runtime helpers of `core`), [`ADR-0210`](../decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) (rays against a `ShapeQuery` and the objects of `CollisionSystem`), [`ADR-0013`](../decisions/0013-world-coordinates-and-angles.md) and [`ADR-0016`](../decisions/0016-angle-range-and-normalization.md) (Y up, degrees counter-clockwise from `+X`), [`ADR-0017`](../decisions/0017-fixed-step-game-loop.md) (fixed step); [`ADR-0230`](../decisions/0230-game-ai-a-star-steering-and-state-machines.md) (this feature, ACCEPTED), [`ADR-0232`](../decisions/0232-game-ai-batch-1-a-star-signatures-and-details.md) (batch 1: the signatures and details of A*), [`ADR-0235`](../decisions/0235-game-ai-batch-2-state-machine-signatures-and-details.md) (batch 2: the signatures and details of the state machine), [`ADR-0238`](../decisions/0238-game-ai-batch-3-animation-states-signatures-and-details.md) (batch 3: the signatures and details of the animation states), [`ADR-0255`](../decisions/0255-game-ai-batch-4-steering-signatures-and-details.md) (batch 4: the signatures and details of the steering)
- Open questions involved: `OQ-227` (resolved by ADR-0230)

## Objective

The engine finds the distance of every cell to one target (`GridDistances`, ADR-0141), and the games write the rest by hand: Grim Hollow's monsters keep a `Mind` enum with a timer and an if/else chain, seek their target with `Math.hypot` and push each other apart; Pearl Puff's jellies switch modes in a `switch`; the animation of a pose is chosen next to each change of state. This feature gives every game three tools for that code:

- a cheapest path between two cells of a grid with costs per cell and diagonal moves (A*), in `pathfinding`;
- a state machine whose definition is shared by every object of a kind, in `core`, and the animation of each state played on an `Animator`, in `graphics`;
- steering behaviors that turn a target, a path, the neighbours and the obstacles into the velocity of a `Movable`, in `traits`.

## Out of scope

- A search budget or a partial path to the nearest cell (option B of point 2), jump point search, hierarchical or any-angle paths, path smoothing, replanning as the grid changes (D* Lite), a flow field with costs: a later decision when a game needs them.
- Behavior trees, utility AI, goal-oriented planning, a scripting language (a non-goal of `vision.md`).
- A state machine with nested or parallel states, a history state, transitions read from a file, events with a payload.
- A blend or a cross-fade between two animations, an animation graph with parameters (the animator plays one animation at a time, ADR-0058).
- A system that runs the steering by itself, priorities that truncate the behaviors (the sum is weighted), a spatial grid of the neighbours (the neighbours are read from a query), steering in 3D, a codec of the steering state for `multiplayer` (the AI runs where the world is authoritative, the copies receive positions).
- Owning a grid, a map or a path of world points: the game adapts its data, as for `PathGrid`.

## Expected behavior

### Placement (point 1, A)

No new module. A* goes in `pathfinding` (on `core` alone, ADR-0141 decision 1); the state machine in `core`, root package `com.b3dgs.lionengine`, beside `Timer` and `Tween`, so that `graphics` and every other module can use it; the animation states in `graphics`, package `com.b3dgs.lionengine.graphics`; the steering in `traits`, package `com.b3dgs.lionengine.traits`, on `Transformable` and `Movable`. No module gains a dependency: `traits` already depends on `ecs`, `physics` and `core`; `graphics` on `core`. `traits` does not depend on `pathfinding`: a path reaches the steering as world points that the game computes from the cells.

### A* (point 2, A)

- **Grid.** A new interface `CostGrid` extends `PathGrid` with `getCost(x, y)`: the cost of entering a passable cell, a finite value of at least `1` (`1` for plain ground, `3` for a forest); its default returns `1`, so a grid of uniform cost implements `CostGrid` without writing it. The cost of an impassable cell is never read. `GridDistances` and `PathGrid` do not change.
- **Moves.** An enum `GridMoves`: `FOUR` (left, right, down, up) and `EIGHT` (the four and the four diagonals). A diagonal move is allowed only when both cells it passes beside are passable (no corner cutting). On an axis that wraps around, a move off an edge reaches the opposite edge, through passable cells only, as in `GridDistances`; a diagonal move across a wrapped edge follows the same corner rule with the wrapped cells.
- **Cost of a path.** Entering a cell costs `getCost(x, y)` by a straight move and `getCost(x, y) * sqrt(2)` by a diagonal move (the constant `1.4142135623730951`); the cost of a path is the sum over the cells it enters, so the start costs nothing.
- **Search.** A search object `GridPathFinder` is built for a grid size and a `GridMoves`, owns all its arrays, and has the wrap-around of each axis as a setting, off until set. `find(grid, startX, startY, goalX, goalY, path)` searches with A*: the heuristic is the Manhattan distance for `FOUR` and the octile distance `max(dx, dy) + (sqrt(2) - 1) * min(dx, dy)` for `EIGHT`, each axis distance taken the short way round on an axis that wraps; with every cost at least `1` the heuristic never overestimates, so the path found is a cheapest one. The open set is ordered by `f = g + h`, then by `h`, then by the cell index `y * width + x`, lower first; the neighbours are visited in a fixed order (left, right, down, up, then down-left, down-right, up-left, up-right); a cell closed is opened again only if a strictly cheaper way to it is found (rounding of the diagonal costs). The same grid and the same call give the same path on every platform.
- **Result.** A `GridPath`, built by the caller for a capacity in cells, receives the cells from the start to the goal, both included, readable by index (column, row) with the total cost; `find` returns `true` when a path exists. Start equal to goal: a path of one cell, cost `0`. No path: `false`, the path emptied (length `0`, cost `0`).
- **Errors.** `IllegalArgumentException`, the path unchanged: a `null` grid or path, a grid of another size than the search, a path whose capacity is under `width * height`, a start or a goal out of the grid or impassable, a cost read during the search that is under `1`, not finite or `NaN` (the message names the cell). A size that is not positive, a grid of more cells than an `int` counts, or a `null` `GridMoves` is refused at construction.
- **Cost and threads.** No allocation after construction, checked by an allocation test; the arrays hold about 32 bytes per cell (2 MiB for 256 by 256 cells, ADR-0232); runtime thread only, the grid not changing during a call. The time of a search on a 256 by 256 grid is recorded in [`../testing.md`](../testing.md): about 15 ms from corner to corner with costs 1 to 4, 0.1 ms on an open grid of cost 1 (ADR-0232).

### State machine (point 3, A)

- **States.** The constants of an enum type `S`. A definition `StateMachine<S, C>` is built once per kind of object by a builder and is immutable: for each state an optional handler with `enter`, `update` and `exit` (each a no-op by default), and the allowed transitions, declared from a state to others (re-entry, from a state to itself, included only if declared), or all at once. `C` is the game's context type, given to every handler call (the world, the traits of the object).
- **Per object.** A `StateTrack<S>` holds the current state, the previous one (`null` before the first change), the time in the current state in seconds, a pending request and a flag telling that the last call entered the current state. The game keeps one per object, in its own trait, created with the trait and cleared when the trait is recycled. Many tracks share one definition.
- **Start.** `start(track, context, initial)` sets the state, clears the previous state, the time and the request, sets the entered flag and calls `enter` of the initial state.
- **Update.** `update(track, context, stepSeconds)`, once per step, does exactly one of:
  1. a request is pending (made since the last update, by a listener or another system): it is taken and applied: `exit` of the current state, the previous state set, the new state set, the time `0`, `enter` of the new state, the entered flag set;
  2. otherwise the entered flag is cleared, the time grows by the step, and `update` of the handler runs and returns the next state: the current one to stay, another one to change, applied at the end of the update as in 1.
  At most one change per update: a request made by an `enter` or an `update` handler stays pending for the next update.
- **Requests.** `request(track, next)` records a change, the last request winning. A change that the definition does not allow from the current state, whether requested or returned by a handler, throws `IllegalStateException` naming both states, and nothing changes.
- **Errors.** A `null` argument, a step that is negative, not finite or `NaN`, an update or a request on a track never started: `IllegalArgumentException` or `IllegalStateException` (for the track), nothing changed. A handler that throws stops the update loudly, as a system does.
- **Cost and threads.** No allocation in `start`, `update` or `request`, checked by an allocation test; the definition may be shared by any number of tracks, the tracks belong to the runtime thread.

### Animation states (point 3, A)

- An `AnimationStates<S>` is built once per kind of object, immutable: the `Animation` of each state (a state without one leaves the animator as it is), and for a state whose animation is `ONCE`, an optional next state, requested on the state machine when the animation finishes (an attack back to idle). A next state given for an animation that is not `ONCE` is refused when it is built.
- `update(machine, track, animator)`, called after the update of the machine and before the update of the animator: when the track entered its state in the last call, the animation of that state is played from its first frame (`Animator.play`); otherwise, when the state has a next state and the animator is `FINISHED`, the next state is requested (applied at the next update of the machine). The same for an `AnimatedSprite`. No allocation.

### Steering (point 4, B)

- **Agent.** A new standard trait `Steerer`, with the trait factory `lionengine:steerer` for definition files (ADR-0137): the maximum acceleration in m/s² (positive; by default `Double.POSITIVE_INFINITY`, no limit: the velocity reaches the wanted one in one step), and the state of the behaviors that need one: the wander angle in degrees in `[0, 360)` (`0` by default) and the index of the next point of a path (`0` by default, set back by the game for a new path). An object steered has a `Transformable`, a `Movable` with a finite maximum speed (`s` below; an infinite one is refused at the first behavior) and a `Steerer`.
- **Use.** A `Steering` helper, owned by a game system that runs before the movement (decision band, slots 1000 to 2000), is started for one object, receives its behaviors, each with a weight, then applies them: each behavior gives the change of velocity it wants, `Δv`; the weighted sum is turned into the acceleration `ΣΔv / step`, its length limited to the maximum acceleration; the velocity becomes `v + a * step` and is written into the `Movable`, whose maximum speed the movement then applies (ADR-0080). Nothing is written before the apply. Below, `p` is the position, `v` the velocity, `d` the distance to a point and `u` the unit vector toward it; a zero length gives no direction.
- **Behaviors of batch 4.**
  - *Seek* a point: `Δv = s * u - v`; at the point, `Δv = -v`.
  - *Flee* a point within a radius: `Δv = -s * u - v` when `d` is under the radius, nothing otherwise or at the point.
  - *Arrive* at a point with a slowing radius: `Δv = s * min(1, d / radius) * u - v`; at the point, `Δv = -v`.
  - *Pursue* and *evade* a moving point (a position and a velocity) with a maximum prediction time `T`: seek or flee the point moved by its velocity times `min(d / s, T)`.
  - *Wander* with a circle distance, a radius and a jitter in degrees per second, from a `RandomSource` the game gives (the world's): the wander angle grows by `(2r - 1) * jitter * step`, `r` the next `nextDouble()`, and is normalized to `[0, 360)`; the object seeks the point at the circle distance ahead of it (along `v`, along `+X` when it does not move), plus the radius in the direction of the wander angle turned from that heading.
  - *Follow a path* of world points (an array of `x, y` pairs and a count, the game's) with a reach radius and a slowing radius: while the next point is not the last and is within the reach radius, the index moves on; the object seeks the next point, or arrives at the last one; the behavior tells when the object is within the reach radius of the last point.
- **Behaviors of batch 5.**
  - *Separation*, *alignment* and *cohesion* with the neighbours: the objects of a query of the flock (each with a `Transformable` and a `Movable`) within a radius, the object itself excluded, walked in the query order. Separation: `Δv = s * w`, with `w` the sum of the unit vectors away from each neighbour scaled by `1 - d / radius`, its length limited to `1`. Alignment: `Δv = mean(v_j) - v`. Cohesion: seek the mean position of the neighbours. No neighbour: nothing. The cost is the size of the query for each object (a flock of `n` costs `n²`): the batch measures 200 and 1,000 objects and records them in [`../testing.md`](../testing.md).
  - *Obstacle avoidance* with a look-ahead time and a minimum length: a ray from the edge of the object's own box along its heading, of length `max(minimum, |v| * time)`, cast against the solid shapes of a `ShapeQuery` (the tiles, with a `RayCaster` of `physics`) and the objects of a `CollisionSystem` with a mask (its `castRay`); at the nearest hit at fraction `f` with a normal `n`, `Δv = s * (1 - f) * n`; nothing when nothing is hit or the normal is `(0, 0)`. The ray starts outside the object's own box, so the object never meets itself.
- **Order and determinism.** The behaviors are summed in the order the game calls them; the same world, seed and calls give the same velocities; no allocation per object or step once the caster's buffer fits (a warm-up cost, as `RayCaster`), checked by allocation tests. Runtime thread only.

## Envisaged APIs / contracts

- `pathfinding`: `CostGrid` (interface, extends `PathGrid`), `GridMoves` (enum), `GridPathFinder` and `GridPath` (classes).
- `core`: `StateMachine<S extends Enum<S>, C>` with its builder, the handler interface of a state, `StateTrack<S>`.
- `graphics`: `AnimationStates<S extends Enum<S>>` with its builder.
- `traits`: the trait `Steerer` with its factory `lionengine:steerer`, the helper `Steering`.

Java signatures are proposed by each batch under [`../conventions.md`](../conventions.md) and reviewed in its pull request; each batch records the details it settles in its own ADR.

## Batches (order)

Each one a pull request:

1. **A* paths** (`REQ-PATH-002`). In `pathfinding`: `CostGrid`, `GridMoves`, `GridPathFinder`, `GridPath`; example `GridPathExample` (a map with roads, a forest of cost 3 and water, four and eight moves). Depends on: nothing. Read: this page, "A*"; ADR-0141; ADR-0230; `GridDistances`, `PathGrid`, `GridDistancesTest`, `TextGrid`; `PathExample` and its test. Acceptance: the cost of every path found equal, within `1.0E-9`, to that of a Dijkstra reference on 200 seeded random grids (costs, walls, four and eight moves, wrap-around); no corner cut; the same path for the same call; the refusals; an allocation test; the time of a search on 256 by 256 cells in `testing.md`. Model Opus, effort `high`.
2. **State machine** (`REQ-FSM-001`). In `core`: `StateMachine`, its builder, the state handler, `StateTrack`; example `StateMachineExample` (a guard that patrols, chases, attacks and gives up, headless). Depends on: nothing. Read: this page, "State machine"; ADR-0230; ADR-0194; `Timer`, `Tween` and their tests; `TimerExample`. Acceptance: the order of the calls (`exit` before `enter`, one change per update, a pending request taken first, the time in state), the refusals of a transition not allowed, an allocation test. Model Opus, effort `high`.
3. **Animation states** (`REQ-ANIM-004`). In `graphics`: `AnimationStates` over `Animator` and `AnimatedSprite`; example `AnimationStatesExample` (idle, run, jump and an attack back to idle). Depends on: batch 2. Read: this page, "Animation states"; ADR-0058; `Animator`, `AnimatedSprite`, `AnimatorExample`. Acceptance: the animation played on the entry of a state only, the next state requested when a `ONCE` animation finishes, the refusal of a next state on a looping animation, an allocation test. Model Opus, effort `medium`.
4. **Steering** (`REQ-STD-019`). In `traits`: the trait `Steerer` and its factory, `Steering` with seek, flee, arrive, pursue, evade, wander and path following; example `SteeringExample` (an object that follows the A* path of batch 1 as world points and arrives at its end; a hunter pursuing a runner that evades). Depends on: batch 1 for the example only. Read: this page, "Steering"; ADR-0080, ADR-0137; `Movable`, `MovementSystem`, `PatrolExample` and its system. Acceptance: each formula against hand-computed values; the acceleration limit; the arrival at rest within `0.01 m` at 30, 60 and 120 steps per second; the wander the same for the same seed; the factory; allocation tests. Model Opus, effort `high`.
5. **Flocking and obstacle avoidance** (`REQ-STD-020`). In `traits`: separation, alignment, cohesion over a query, avoidance of tiles and objects by ray casts; example `FlockExample` (a flock crossing a room with pillars). Depends on: batch 4. Read: this page, "Steering"; ADR-0157, ADR-0210; `CollisionSystem.castRay`, `RayCaster`, `ObjectRayCaster`. Acceptance: no object of the flock inside a pillar or a wall over 10 s; the neighbours within the radius only; the ray never meeting the object itself; the times of 200 and 1,000 objects in `testing.md`; allocation tests. Model Opus, effort `high`.
6. **The showcase** (optional). Grim Hollow's monsters on `StateMachine` and the steering (seek, arrive, separation) and Pearl Puff's jellies on `StateMachine`, their game code removed where it repeats the engine. Depends on: batches 2, 4 and 5. Model Sonnet, effort `medium`.

Batches 1 and 2 are independent and may run in parallel ([`../agent-workflow.md`](../agent-workflow.md), "Running batches in parallel").

Requirements (all Should, created on 2026-12-07 with these identifiers; their full text is in [`../requirements.md`](../requirements.md)):

- R1, `REQ-PATH-002`: `pathfinding` finds a cheapest path between two cells with A*, with costs per cell of at least 1, four or eight moves without corner cutting and an optional wrap-around, deterministically and without allocation per search.
- R2, `REQ-FSM-001`: `core` gives an immutable state machine over the constants of an enum, shared by the objects of a kind, each holding its own track; enter, update and exit per state, declared transitions, one change per update, requests applied at the next update, no allocation.
- R3, `REQ-ANIM-004`: `graphics` plays the animation of each state of a state machine on its entry, and requests the next state when a one-shot animation finishes.
- R4, `REQ-STD-019`: `traits` steers an object through the velocity of its `Movable`: seek, flee, arrive, pursue, evade, wander and path following, weighted, limited by a maximum acceleration, deterministically and without allocation.
- R5, `REQ-STD-020`: `traits` adds separation, alignment and cohesion with the neighbours of a query and the avoidance of tiles and objects by ray casts.

## Lifecycle and concurrency

Everything here is plain objects of the runtime thread, created once and reused: a `GridPathFinder` per grid size and moves, a `GridPath` per object or request, a `StateMachine` and an `AnimationStates` per kind of object (immutable, shareable), a `StateTrack` and a `Steerer` per object (recycled with their trait), a `Steering` per system. Nothing is released; nothing holds a resource or a thread.

## Units and Android/DEX compatibility

Cells and costs (`double`) for A*; seconds for the time in a state; meters, m/s and m/s² for the steering, Y up, angles in degrees counter-clockwise from `+X` (ADR-0013, ADR-0016). Only arrays, `Math` and `StrictMath`, and the existing engine types: shared code on the Android minimum (API 26, ADR-0162), built and linted by the Android verification job with the other shared modules. No new dependency.

## Dependencies

No new dependency between modules: `pathfinding` → `core`; `graphics` → `core`; `traits` → `ecs`, `physics`, `core`. Forbidden: `traits` → `pathfinding`, `graphics` → `traits`, any frontend.

## Tests

- Unit tests: the A* against a Dijkstra reference on seeded random grids, the corner rule, the wrap-around, the ties, the refusals; the state machine's order of calls, requests and refusals; the animation states; each steering formula, the acceleration limit, the wander seed, the path following, the flocking and the avoidance.
- Contract tests: none (one implementation each).
- Integration tests: the examples run headless through their tests; the steering with `MovementSystem` and `CollisionSystem` in a world; the optional showcase batch keeps the games' tests passing.
- Platform/performance tests: allocation tests of each batch; the measured times of a 256 by 256 search and of a flock of 200 and 1,000 objects, recorded in [`../testing.md`](../testing.md) (no budget).

## State

Specified and decided on 2026-12-07 (owner answers to `OQ-227`, ADR-0230). Each batch records here what it delivered, with its date, ADR and the gaps it found.

- Batch 1 (A* paths), 2026-12-07, [ADR-0232](../decisions/0232-game-ai-batch-1-a-star-signatures-and-details.md): `CostGrid`, `GridMoves`, `GridPath`, `GridPathFinder` in `pathfinding`, example `GridPathExample`; `GridPathFinderTest` checks the cost of every path against a Dijkstra reference on 200 seeded random grids. Gap found: a search across a large grid whose costs are well above 1 expands nearly every cell (about 15 ms for 256 by 256 cells on the cloud container), since the heuristic counts the minimum cost; the search budget of option B of point 2 would bound it if a game needs it.
- Batch 2 (state machine), 2026-12-07, [ADR-0235](../decisions/0235-game-ai-batch-2-state-machine-signatures-and-details.md): `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack` in `core`, example `StateMachineExample` (a guard that patrols, chases, attacks and gives up, the second chase started by a request); `StateMachineTest` checks the order of the calls, one change per update, the requests and the refusals, `StateMachineAllocationTest` that `start`, `update` and `request` allocate nothing. Details settled by the batch: `allowAll()` leaves re-entry to `allow(state, state)`; a request is checked when made and again when applied; a handler returning `null` is refused as a transition not allowed. No gap found.
- Batch 3 (animation states), 2026-12-07, [ADR-0238](../decisions/0238-game-ai-batch-3-animation-states-signatures-and-details.md): `AnimationStates`, `AnimationStatesBuilder` in `graphics`, example `AnimationStatesExample` (a hero that stands, runs, jumps and attacks, the attack back to idle with no handler); `AnimationStatesTest` checks the play on entry only, a state without an animation leaving the animator as it is, the next state requested on `FINISHED` and entered at the next update of the machine, the refusals, and the form of an `AnimatedSprite`, `AnimationStatesAllocationTest` that the updates allocate nothing. Details settled by the batch: a next state on an animation that is not `ONCE` is refused by the builder call that gives it; a re-entry plays the animation from its first frame; a request already pending is kept rather than replaced by the next state; the game calls the update once after the start of the track. No gap found.
- Batch 4 (steering), 2026-12-07, [ADR-0255](../decisions/0255-game-ai-batch-4-steering-signatures-and-details.md): `Steerer` (with its factory `lionengine:steerer`) and `Steering` in `traits`, example `SteeringExample` (a walker that follows the A* path of `GridPathExample` as world points and comes to rest on its last point; a hunter that pursues a runner that evades it and catches it); `SteeringTest` checks each formula against hand-computed values, the acceleration limit, the weighted sum, the arrival at rest within 0.01 m at 30, 60 and 120 steps per second, the wander seed and the path following, `SteeringWorldTest` the steering with `MovementSystem` in a world, `SteeringAllocationTest` that 200 objects with every behavior allocate nothing. Details settled by the batch: the step is given to `start`; `apply` is the only write of the velocity and ends the steering; a maximum acceleration of `0` is refused, a weight of `0` still runs its behavior; a path index past the path is refused, not moved back; the angle of the wander is reduced to an eighth of a turn before `StrictMath`, which allocates when it reduces a larger one (64 bytes a call on the JDK 25 of the build), as `Easing` and `ParticleAngles` do. No gap found.
- Batch 5 (flocking and obstacle avoidance), 2026-12-07, [ADR-0262](../decisions/0262-game-ai-batch-5-flocking-and-avoidance-signatures-and-details.md): `Steering.separate`, `align`, `cohere` over the trait readers of the query of the flock and `Steering.avoid` (a `RayCaster` against a `ShapeQuery`, `CollisionSystem.castRay` against the objects of a mask) in `traits`, example `FlockExample` (twenty birds crossing a room with five pillars, each pillar grown by half a bird and a clearance); `SteeringFlockTest` checks the three behaviors against hand-computed values, the neighbours within the radius only and never the object itself, a neighbour at the same position and an object outside the flock, `SteeringAvoidTest` the hits of a shape and of an object, the nearest one, nothing on a miss or a `(0, 0)` normal, the heading and the length of the ray, and the ray never meeting the object itself (its own circle and box inside a ring of walls, at fixed and 50 seeded places), `FlockTest` and `FlockExampleTest` that no bird enters a pillar or a wall over 10 s and that two runs give the same positions, `FlockAllocationTest` that 200 objects with every behavior, the movement and the collision allocate nothing, `FlockBenchmarkTest` (tag `benchmark`) the times of 200 and 1,000 objects. Details settled by the batch: a flock is a `TraitReader` of its query, the velocities of the alignment a reader of the same query; a neighbour is compared by identity with the steered `Transformable`; one at the same position counts without a direction; the ray starts on the box of the object grown by four ulps, so it never meets its own shape; on a tie between a shape and an object the shape is kept. Gaps found: one ray keeps the heading, not the whole body, off a shape, and gives nothing once it starts inside a shape (`OQ-242`); the cost of a flock grows with the square of its size, 6.7 ms a step for 1,000 objects (no spatial index in the scope).

## Acceptance criteria

- [ ] Requirements covered.
- [ ] API reviewed in the pull request.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc.
- [ ] Headless examples, their rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 375
phase: 5–6
modules: `pathfinding`, `core`, `graphics`, `traits`
requirements: REQ-PATH-002, REQ-FSM-001, REQ-ANIM-004, REQ-STD-019, REQ-STD-020
batches: 6
done: 1 (2026-12-07, ADR-0232), 2 (2026-12-07, ADR-0235), 3 (2026-12-07, ADR-0238), 4 (2026-12-07, ADR-0255), 5 (2026-12-07, ADR-0262)
remaining: 6 (optional); next: batch 6 (the showcase)
-->
