# Game AI: grid paths, state machines, animation states and steering

Tools for the behavior of the objects of a game: cheapest paths on a grid, for one unit or for a group; a state machine shared by the objects of a kind, with the animation of each state; and steering toward, away from and among other objects.

- State: Available
- Modules: `pathfinding`, `core`, `graphics`, `traits`
- Requirements: `REQ-PATH-002` to `REQ-PATH-005`, `REQ-FSM-001`, `REQ-FSM-002`, `REQ-ANIM-004`, `REQ-STD-019` to `REQ-STD-021`
- Decision records (the reasons, opened by number): ADR-0141, ADR-0230, ADR-0232, ADR-0235, ADR-0238, ADR-0255, ADR-0262, ADR-0265, ADR-0271, ADR-0272, ADR-0274, ADR-0278, ADR-0279, ADR-0292, ADR-0462, ADR-0463, ADR-0471, ADR-0475, ADR-0588, ADR-0621

## What it does

- Finds a cheapest path with A* between two cells, or toward an area, over several steps if asked, or to the closest cell that can be reached.
- Computes a field of costs from one or more goals, and the destinations of a group around a target.
- Runs the states of an enemy or of a character, states that hold others included, and plays the animation of each.
- Turns a target, a path, the neighbours and the obstacles into the velocity of a `Movable`.

The game owns its grid, map and world points; it adapts its data to `CostGrid` and computes the world points of a path from the cells.

## Rules

### A* paths

- `CostGrid` extends `PathGrid` with `getCost(x, y)`, the cost of entering a passable cell: finite, at least `1`, `1` by default. The cost of an impassable cell is not read.
- `GridMoves`: `FOUR` (left, right, down, up) or `EIGHT` (these and the diagonals), or the six neighbors of a hexagon by one of the four `HEXAGON_` constants ([`map-shapes.md`](map-shapes.md)). A diagonal needs both cells it passes beside to be passable. With `setWrap(x, y)`, off by default, a move off an edge reaches the opposite one, corners by the same rule.
- Entering a cell costs `getCost` by a straight move and `getCost * sqrt(2)` by a diagonal (`GridPathFinder.DIAGONAL`). The start costs nothing.
- The heuristic is the Manhattan distance for `FOUR`, the octile distance `max(dx, dy) + (sqrt(2) - 1) * min(dx, dy)` for `EIGHT`, each axis the short way round when it wraps. It never overestimates: the path is a cheapest one.
- The open cells are ordered by `f = g + h`, then `h`, then the cell index `y * width + x`. The neighbours are read in the order left, right, down, up, down-left, down-right, up-left, up-right. The same grid and call give the same path on every platform.
- `find(grid, startX, startY, goalX, goalY, path)` writes the cells from the start to the goal, both included, and the total cost into a `GridPath`; a start equal to the goal gives one cell of cost `0`. `find` has no budget and ignores `setClosest`. Without a path, and for an impassable goal, it returns `false` with the path emptied.
- An `IllegalArgumentException`, the path unchanged: a `null` grid or path, a grid of another size, a path that holds less than width × height cells, a start out of the grid or impassable, a goal out of the grid, a cost read that is not finite or is under `1`.
- A finder and a field are built for one grid size, positive and at most the cells an `int` counts, else an `IllegalArgumentException`.
- An index out of a `GridPath` is an `IndexOutOfBoundsException`.

### Paths for many units

- `GoalArea(x, y, width, height, reach)` is a rectangle of cells inside the grid, at least 1 by 1, and its `GoalReach`: `INSIDE`, its passable cells; `BESIDE`, the passable cells of the ring around it, the corners included, without the cells off the grid, or across the edge when it wraps. The cells of the rectangle need not be passable for `BESIDE` (a building, a tree).
- `search(grid, startX, startY, area, budget, path)` is the A* above toward the nearest goal cell, with the distance to the rectangle, or to the rectangle grown by one cell, as heuristic. A start that is a goal is found at once.
- `budget` is the most cells closed in one call, at least `1`, or `GridPathFinder.UNLIMITED`. A call that reaches it answers `IN_PROGRESS`; `resume()` goes on with the same budget and settings. The path given is written at the end only, and is the same as in one call, cell for cell. `getClosedCount()` gives the cells closed by the last call, to share a budget among searches.
- `setClosest(true)`, off by default: when no goal can be reached, the answer is `PARTIAL`, with the path to the closed cell nearest the area by the heuristic, ties by the lower cost, then the lower index; it may be the start alone. Without it, the answer is `NONE` with the path emptied.
- A finder has one search in progress: another one, or `find`, abandons it. A refused cost abandons it too. `resume()` without one is an `IllegalStateException`.
- The grid may change between two calls: a cell already read keeps its cost, and the game checks the next cell as it walks.
- An area out of the grid and a budget under `1` are an `IllegalArgumentException`.

### Cost fields and destinations

- `CostField(width, height, moves, maxSources)`, with the same `setWrap`, takes goal areas with `addSource` (one more than the maximum is an `IllegalStateException`) and keeps them until `clearSources`.
- `compute(grid)` gives each cell the cost of a cheapest path from it to a goal cell of any source, counted as A* counts it, and the next cell along it: `getCost`, `getNext` (a cell index), `isReached`. A goal cell costs `0` and has no next cell. A cell not reached has an infinite cost and `CostField.NONE` as next cell. Without a source, nothing is reached.
- The open cells are ordered by cost, then cell index, so the field is the same everywhere. `compute` does the whole field in one call.
- `computeNearest(grid, area, limit, cells)` writes the indices of the passable cells nearest the area, by the cost of their path, then by index, and returns their count, at most `limit`; `limit` is at least `1` and the array holds as many, else an `IllegalArgumentException`. It reads its own area and keeps the sources, but its search replaces the costs of the last `compute`. The game gives them to its units as destinations.
- A cost that is not valid is refused as by A*, and no cell is reached then.

### State machine

- A `StateMachine<S, C>` is built once per kind of object by a `StateMachineBuilder` over the constants of an enum and is immutable: an optional `StateHandler` per state (`enter`, `update`, `exit`, each doing nothing by default) and the transitions allowed. `allow(from, to)` declares one, `allowAll()` every one but the re-entry of a state, which needs `allow(state, state)`. `C` is the context the game gives to the handlers.
- Each object has a `StateTrack`: state, previous state, time in the state in seconds, pending request, and the flag `isEntered()`, true when the last call entered the state. The game clears it with the trait that holds it.
- `start(track, context, initial)` sets the state, clears the rest and calls `enter`.
- `update(track, context, stepSeconds)`, once per step, makes at most one change:
  1. a pending request is taken: `exit` of the state, the new state at time `0`, `enter`;
  2. else the time grows by the step and `update` of the handler returns the next state, the same one to stay; another one is entered at once in the same way.
- `request(track, next)` records a change for the next update; the last one wins. It is checked when it is made and when it is taken.
- A transition not allowed, or `null` returned by a handler, is an `IllegalStateException`, `Transition not allowed: <from> -> <to>`, and the state stays. So is a track not started. A `null` argument and a step that is negative or not finite are an `IllegalArgumentException`.

### Nested states

- `builder.nest(parent, child)` puts a state in another, at any depth; a state is in one other at most, never in itself, else an `IllegalArgumentException`.
- The track is always in a state that holds no other. A start, a change or a request that names a holder enters the first state nested in it.
- `machine.isIn(track, state)` is true for the current state and for those that hold it; `machine.getTime(track, state)` is the time since that state was entered.
- The handlers are updated from the outermost to the innermost. The first one that returns a state it is not in makes the change, and the ones after it are not updated in that step.
- A transition allowed from a holder is allowed from every state in it, but the re-entry of one of these or of the state itself, which is declared.
- A change calls `exit` from the innermost and `enter` from the outermost, for the states that differ only: the holders kept go on, with their time.
- The first start of a track on a machine with nested states allocates its times; nothing does after.

### Animation states

- `AnimationStates<S>`, built by `AnimationStatesBuilder` and immutable, gives the `Animation` of each state; a state without one leaves the animator as it is.
- `animation(state, animation, next)` gives the state that follows an animation played once; an animation of another loop is refused.
- `update(machine, track, animator)`, or with an `AnimatedSprite`, is called after the update of the machine, once after its start, and before the update of the animator. A state just entered plays its animation from the first frame, a re-entry included. When the animation is `FINISHED`, the next state is requested, unless a request is already pending, and entered at the next update of the machine.

### Steering

- A steered object has a `Transformable`, a `Movable` with a finite maximum speed (an infinite one is an `IllegalStateException` at the first behavior) and a `Steerer`: the maximum acceleration in m/s², positive, infinite by default; the wander angle in `[0, 360)` degrees, `0` by default; the index of the next point of its path, `0` by default, set back by the game for a new path. Its id in a definition file is `lionengine:steerer`.
- A game system owns one `Steering` and runs before the movement (slots 1000 to 2000). For each object: `start(transformable, movable, steerer, step)`, the behaviors, each with a weight of zero or more, then `apply()`, the only write.
- Each behavior gives a change of velocity `Δv`; the sum is weighted, in the order of the calls. `apply()` limits its length to the maximum acceleration times the step and adds it to the velocity; the movement then applies the maximum speed.
- Below, `s` is the maximum speed, `v` the velocity, `d` the distance to the point and `u` the unit vector toward it, `(0, 0)` at the point.

| Behavior | `Δv` |
|---|---|
| `seek` a point | `s * u - v` |
| `flee` a point | `-s * u - v` within the radius, nothing beyond or at the point |
| `arrive` | `s * min(1, d / slowingRadius) * u - v` |
| `pursue`, `evade` a target | seek, or flee within a radius, its position moved by its velocity times `min(d / s, maxPrediction)` |
| `wander` | seek the point at `distance` ahead (along `v`, or `+X` at rest) plus `radius` in the direction of the wander angle, which first grows by `(2r - 1) * jitter * step`, `r` the next `nextDouble()` of the `RandomSource` given |
| `follow` a path of world points | the index moves on while the next point is within the reach radius; seek it, or arrive at the last one; `true` when the last one is within the reach radius |
| `separate` | `s * w`, `w` the sum of the unit vectors away from the neighbours scaled by `1 - d / radius`, its length at most `1` |
| `align` | the mean velocity of the neighbours minus `v` |
| `cohere` | seek the mean position of the neighbours |
| `avoid` | `s * (1 - f) * n`, `f` the fraction and `n` the normal of the nearest hit; nothing without a hit or with the normal `(0, 0)` |

- The neighbours are the objects of a `NeighbourGrid` nearer than the radius, without the object itself. One at the same position counts for `align` and `cohere`, and gives no direction to `separate`. A separation fades to nothing at its radius.
- `avoid` casts one ray along the heading, `max(minimum, |v| * lookAhead)` long, from the edge of the box of the object, against the shapes of a `ShapeQuery` and the objects of a `CollisionSystem` with a mask; the shape wins a tie. The ray never meets the object itself. It keeps the heading, not the whole body, off a shape, and gives nothing once it starts inside one: a game grows its obstacles by the size of the object (ADR-0271).
- A path is an array of `x, y` pairs and a count of points. A path index past its end is an `IllegalStateException`; a behavior before `start` too.

### Neighbour grid

- `NeighbourGrid(x, y, width, height, cellSize, capacity)` covers a rectangle of the world with square cells. `build(flock)`, once per step, reads the `TraitReader<Transformable>` of the query of the flock and copies the positions. An object outside the rectangle is in the nearest border cell.
- A flock larger than the capacity is an `IllegalStateException` and the grid keeps its content; so is a behavior over a grid never built. `align` takes a reader of the velocities of the same query, else an `IllegalArgumentException`.
- The behaviors read the cells around the radius in the order of the query: every velocity equals, bit for bit, that of a walk of the whole flock.

## API

| Type | Module | Example |
|---|---|---|
| `GridPathFinder`, `GridPath`, `CostGrid`, `GridMoves` | `pathfinding` | `GridPathExample` |
| `GoalArea`, `GoalReach`, `SearchResult` | `pathfinding` | `GoalAreaExample` |
| `CostField` | `pathfinding` | `GroupMoveExample`, `GoHomeExample` |
| `GridDistances`, `PathGrid`: distances in steps to one cell ([`pathfinding.md`](pathfinding.md)) | `pathfinding` | `PathExample` |
| `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack` | `core` | `StateMachineExample`, `NestedStatesExample` |
| `AnimationStates`, `AnimationStatesBuilder` | `graphics` | `AnimationStatesExample` |
| `Steerer`, `Steering`, `NeighbourGrid` | `traits` | `SteeringExample`, `FlockExample` |

Signatures: [`lionengine-pathfinding.txt`](../agent-pack/api/lionengine-pathfinding.txt), [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt), [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt), [`lionengine-traits.txt`](../agent-pack/api/lionengine-traits.txt).

In the showcase, the monsters of Grim Hollow and the jellies of Pearl Puff run on `StateMachine`, the calm states of the monsters nested in one that watches for the soldier, and the units of Bog and Bone on the paths for many units.

## Lifecycle and threads

- Plain objects of the runtime thread, created once and reused: a finder or a field per grid size and moves, a path per object or request, a machine and its animation states per kind of object, a track and a `Steerer` per object, a `Steering` and a neighbour grid per system.
- `StateMachine` and `AnimationStates` are immutable and shared by any number of objects.
- Nothing allocates after construction; `avoid` once the buffer of its `RayCaster` fits.
- A `GridPathFinder` holds about 40 bytes per cell. The time of a search, a field and a flock is in [`testing.md`](../testing.md).
- `traits` does not depend on `pathfinding`: a path reaches the steering as world points.

## Platforms

Arrays and arithmetic, the same on the desktop and on Android. The wander takes its sine and cosine from `Angles` of `core`, the same bits everywhere.

## Editor impact

`lionengine:steerer` declares its schema: the inspector shows its maximum acceleration. The rest has no data file.

## Tests

- `GridPathFinderTest`, `GridAreaSearchTest`, `CostFieldTest`, `GoalBoundsTest`: the costs, against a Dijkstra or a brute-force reference on seeded random grids, with walls, both moves, the wrap, the budgets and the closest cell.
- `StateMachineTest`, `StateMachineNestedTest`, `AnimationStatesTest`: the order of the calls, the requests, the refusals.
- `SteeringTest`, `SteeringFlockTest`, `SteeringAvoidTest`, `SteeringWorldTest`, `FlockTest`: each formula against values computed by hand, the arrival at 30, 60 and 120 steps per second, a flock that enters no pillar.
- `NeighbourGridTest`, `NeighbourGridFlockTest`: equal bits to the walk of the whole flock.
- `SteererTest`, `SteererFactoryContractTest`; `StateMachineAllocationTest`, `AnimationStatesAllocationTest`, `SteeringAllocationTest`, `FlockAllocationTest`: nothing allocated.
- `FlockBenchmarkTest`, tagged `benchmark`.

## Not done

- Jump points, hierarchical or smoothed paths, and a path repaired as the grid changes.
- Behavior trees: nested states share and interrupt behaviors. Parallel states: a track per region. The last state of a holder remembered, transitions read from a file, a blend between two animations.
- A system that steers by itself, behaviors by priority, steering in 3D, and a codec of the steering for `multiplayer`: the AI runs where the world is authoritative.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 375
-->
