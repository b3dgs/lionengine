# ADR-0228 — Game AI: A* with costs and diagonal moves in `pathfinding`, a shared state machine in `core` with animation states in `graphics`, steering in `traits`

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the owner
- Related requirements: `REQ-PATH-002`, `REQ-FSM-001`, `REQ-ANIM-004`, `REQ-STD-018`, `REQ-STD-019` (created by this decision); kept: `REQ-PATH-001`, `REQ-ANIM-002`
- Open questions resolved: `OQ-225`
- Supersedes / superseded by: amends [ADR-0141](0141-grid-distance-map-in-a-pathfinding-module.md) decision 4 (diagonal moves, costs and A* deferred until a game needs them)

## Context

Rank 16 of the gap analysis ([`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4) asks for A* with costs and diagonal moves, steering helpers, and a state machine for AI and animation. The engine has the breadth-first distance map of `pathfinding` (ADR-0141), whose decision 4 deferred A* until a game needs it; the showcase games write the rest by hand: Grim Hollow's monsters hold a `Mind` enum and a timer with an if/else chain of transitions, a seek with `Math.hypot`, a separation push and an eight-neighbour walk of `GridDistances` without corner cutting; Pearl Puff's jellies switch over a `HunterMode`; Star Moth and the `multiplayer` example normalize directions toward a target; animations are chosen by name next to each change of state, and a game polls `AnimatorState.FINISHED` to leave a one-shot animation. No module has a generic state machine (`SceneFlow` of `runtime` is for scenes) or a vector type: the engine works with raw `double` values.

Constraints: no allocation in the step (ADR-0019, `REQ-RT-006`, `REQ-PERF-001`), one machine's runs reproducible (`REQ-DET-001`), no frontend type, the Android minimum API 26 (ADR-0162), and no new public API without a decision (`AGENTS.md` section 3).

## Decision

The owner's answers to the four points of `OQ-225`, given on 2026-12-07: the recommended option of points 1, 2 and 3, option B of point 4. The rules, formulas and batches are in [`../features/game-ai.md`](../features/game-ai.md); each batch proposes its signatures and records the details it settles in its own ADR.

1. **Placement (point 1, A).** No new module. A* goes in `pathfinding`; the state machine in `core`, beside `Timer` and `Tween` (ADR-0194), so that `graphics` and the games use the same one; the animation states in `graphics`; the steering in `traits`, on `Transformable` and `Movable`. No module gains a dependency; `traits` does not depend on `pathfinding`, a path reaches the steering as world points.
2. **A* (point 2, A).** A `CostGrid` extending `PathGrid` gives the cost of entering a passable cell, at least `1` (default `1`); four or eight moves, a diagonal only when both cells beside it are passable (no corner cutting), a diagonal costing `sqrt(2)` times the cell; the wrap-around of `GridDistances`; a Manhattan or octile heuristic, so the path is a cheapest one; ties broken by `h`, then the cell index; the cells from start to goal written into a reusable path object of the caller; an unreachable goal gives no path; no allocation per search. No search budget and no partial path.
3. **State machine (point 3, A).** The states are the constants of an enum; one immutable definition per kind of object (an optional `enter`, `update` and `exit` per state, the allowed transitions) is shared by every object of the kind; each object holds only a small track (current and previous state, time in state, a pending request, an entered flag). An update makes at most one change: a request pending since the last update first, otherwise the state returned by the `update` handler, applied at the end of the update, `exit` before `enter`. A change the definition does not allow throws. The animation states of `graphics` play one `Animation` per state on its entry and can request a next state when a one-shot animation finishes.
4. **Steering (point 4, B).** Seek, flee, arrive, pursue, evade, wander (from the world's `RandomSource`) and path following, plus separation, alignment and cohesion with the neighbours of a query and obstacle avoidance by ray casts against a `ShapeQuery` and the objects of a `CollisionSystem`. Each behavior gives a change of velocity; the weighted sum, limited by a maximum acceleration held by a new standard trait `Steerer` (with its factory `lionengine:steerer`), is written into the `Movable` velocity, whose maximum speed the movement applies. Deterministic, no allocation per step.

## Options considered

### Point 1 — placement

- **A (chosen): split over `pathfinding`, `core`, `graphics` and `traits`.** Each part goes where its data lives; the state machine, in `core`, is usable by `graphics` for the animation states. Cost: four modules touched, in separate batches.
- **B: a new optional module `ai`** with the steering, the state machine and the path following. One place for the AI, but `graphics` cannot depend on an optional module, so no animation states; a new module to declare (POMs, `modules.md`, the Android build).
- **C: `pathfinding` and `core` only.** The steering in `pathfinding` widens a grid-search module to movement in meters; no animation states.

### Point 2 — A*

- **A (chosen): costs of at least 1, four or eight moves without corner cutting, wrap-around, a reusable result, no budget.**
- **B: A plus a budget of expanded cells and the path to the nearest reached cell.** Bounds the time of one search on a large grid; more rules to specify and test. Left to a later decision.
- **C: integer costs, a diagonal of 14 tenths, no wrap-around.** Exact arithmetic, inexact diagonals, and Pearl Puff's tunnels left out.

### Point 3 — state machine

- **A (chosen): a shared immutable definition and a small track per object.** No allocation, a thousand objects of a kind share one definition, the track lives in the game's trait.
- **B: one machine object per object holding its state and its callbacks.** Simpler to read, more memory, callbacks captured per object, hard to recycle with a pooled trait.
- **C: a state tracker only.** The transitions stay in the game's `switch`; little to gain over an enum field and a timer.

### Point 4 — steering

- **A: seek, flee, arrive, pursue, evade, wander, path following.**
- **B (chosen): A plus flocking (separation, alignment, cohesion) and obstacle avoidance by ray casts.** Covers the crowd push and the walls Grim Hollow handles by hand; the neighbours read from a query cost `n²` for a flock of `n`, measured by the batch.
- **C: seek, flee, arrive and path following only.**

## Consequences

- Positive consequences: the games stop rewriting a path search, a seek and a state switch; a pose follows its state without code at each change; every part is deterministic and allocation-free like the rest of the step.
- Costs / constraints: six batches ([`../features/game-ai.md`](../features/game-ai.md)); new public types in four modules; a flock of a thousand objects costs a million distance tests per step (documented and measured, not budgeted).
- Impact on modules and APIs: `pathfinding` (`CostGrid`, `GridMoves`, `GridPathFinder`, `GridPath`), `core` (the state machine), `graphics` (`AnimationStates`), `traits` (`Steerer`, `Steering`), `examples`; `showcase` optionally. ADR-0141 decision 4 is amended: A* with costs and diagonal moves is decided here; the distance map is unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): the requirements and traceability rows of the five requirements; a new area of `engine-features.md`; `modules.md` and `api-index.md` updated by each batch with its code; shared code on API 26, arrays and `Math` only, covered by the Android verification job.

## Validation

Accepted by the owner on 2026-12-07 in the session that wrote the feature page: point 1, A; point 2, A; point 3, A; point 4, B.
