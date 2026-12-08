# ADR-0279 — Game AI batch 9: the neighbour grid, signatures and details

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: the owner (answers of 2026-12-08 to the question round of the batch: the names and signatures, the grid on its own arrays rather than on the broad phase, the positions copied by the build, the edge rules and the merge of the cells), the batch within [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md) decision 7; reviewed in its pull request
- Related requirements: `REQ-STD-021`; kept: `REQ-STD-020`, `REQ-PERF-001`, `REQ-DET-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none

## Context

Batch 9 of [`../features/game-ai.md`](../features/game-ai.md) ("Paths for many units", neighbour grid) adds to `traits` a grid of the objects of a flock, read by separation, alignment and cohesion in place of the reader of the whole query of [ADR-0262](0262-game-ai-batch-5-flocking-and-avoidance-signatures-and-details.md), whose cost grows with the square of the flock (6.7 ms a step for 1,000 objects). The page fixes the rule that matters: each result equal (`==`) to that of the same behavior over the whole query, so the objects are read in ascending order of their position in the query and the objects left out are farther than the radius. It leaves to the batch the signatures, the use of the broad phase of `physics`, and three points the code showed open: an object exactly on the edge of a cell, a radius larger than the grid, and the merge of the cells read. The question round of the batch asked the owner these points; the owner took the recommended option of each.

## Decision

1. **Signatures (owner).** A public final class `NeighbourGrid` of `traits`:
   - `NeighbourGrid(double x, double y, double width, double height, double cellSize, int capacity)`: the bottom-left corner of the rectangle, its size, the size of a square cell, all in meters, and the largest count of objects of a build; `ceil(width / cellSize)` columns and `ceil(height / cellSize)` rows. Refused with `IllegalArgumentException`: a corner not finite, a size or a cell size not positive and finite, a capacity under `1`, more than `Integer.MAX_VALUE - 1` cells;
   - `build(TraitReader<Transformable> flock)`: copies the `Transformable` and the position of each object of the query and sorts the objects by cell, each cell in the query order (a counting sort); a `null` reader is an `IllegalArgumentException`, a query of more objects than the capacity an `IllegalStateException`, nothing changed by either;
   - `getCount()` (the objects of the last build, `0` before the first) and `getCapacity()`;
   - on `Steering`, `separate(NeighbourGrid grid, double radius, double weight)`, `align(NeighbourGrid grid, TraitReader<Movable> velocities, double radius, double weight)` and `cohere(NeighbourGrid grid, double radius, double weight)`, with the refusals of their forms over a reader, a `null` grid as a `null` reader, a grid never built an `IllegalStateException`, and velocities that do not read the query of the last build an `IllegalArgumentException`.

   The behaviors read the grid through package-private methods (`select`, `next`, `get`, `getX`, `getY`): nothing of the cells is public.
2. **Its own arrays, not the broad phase (owner).** The `BroadPhase` of `physics` is an unbounded grid of boxes hashed into tables that grow by allocation, whose area query gives its boxes unsorted; the grid of the page is a fixed rectangle of points with border cells, allocated once. The grid owns its arrays, allocated at construction: per cell one `int`, per object of capacity one reference, two `double`, two `int` and one bit. `traits` gains no dependency.
3. **The positions copied by the build (owner).** The behaviors read the `Transformable` and the position each object had at the build, from arrays, and compare the steered object by identity as their forms over a reader do. Their result is that over the whole query as long as no position changes between the build and the reads and no flush comes between them: a game system builds the grid at the start of its update, the steering writing only velocities, `MovementSystem` moving the objects after the decisions. The alignment reads the velocities through its reader, as they are at the call, so an object steered earlier in the same update is read with its new velocity, as over the whole query.
4. **The cells (owner).** An object at `(px, py)` is in column `floor((px - x) / cellSize)` and row `floor((py - y) / cellSize)`, each clamped to the grid: an object on the edge between two cells is in the one to its right or above it, an object outside the rectangle in the nearest border cell, a position that is not a number in the first cell of its axis. The behaviors read the cells of the corners `(px - r - m, py - r - m)` and `(px + r + m, py + r + m)` by the same function, and every cell between them, `m` four ulps of `|px| + |py| + r`; a radius larger than the grid reads every cell. The function of the cell never decreases with the coordinate (each rounding is monotone and the clamp too), so the cells read hold every object between the two corners. An object the whole query counts has `fl(dx)² + fl(dy)² < fl(r²)`, so `|fl(dx)| < r`, so its exact distance along each axis is under `r` and its coordinate lies between `fl(px - r)` and `fl(px + r)`: the box without the margin is already enough, and the margin, approved with the rule, costs nothing measurable and is kept as an allowance.
5. **The merge of the cells (owner).** Reading a radius marks one bit per object of the cells read, in a `long` per 64 positions of the query, then takes the marks in ascending order, word by word, clearing each as it is read; a selection not read to the end is cleared by the next one and by a build. Each candidate then passes the exact test of the form over a reader (the same expression, the steered object excluded by identity), so the sums are taken over the same objects in the same order. The cost of a read is the objects of the cells read plus one word per 64 positions between the lowest and the highest one read.
6. **Measured.** `FlockBenchmarkTest` (tag `benchmark`) times both forms in the same run, the grid of cells of 2.5 m (the radius of the alignment) over the room: two runs on the 4-processor cloud container give a median step of 1,000 objects of 1.9 and 2.0 ms through the grid against 7.0 and 5.7 ms over the whole query, the avoidance, the movement and the collision included in both ([`../testing.md`](../testing.md), "Measured budgets").

## Options considered

### Signatures

- A, `NeighbourGrid` with its corner, size, cell size and capacity, `build` from a reader, and overloads of the three behaviors (chosen): the names of the page, one call a step for the game, the forms over a reader unchanged.
- B, a grid built on `BroadPhase`: one point box per object, its area query sorted at each read; its tables grow in a warm-up and its grid has no border, so the rectangle of the page loses its meaning.

### The positions

- A, copied by the build (chosen): contiguous arrays, the same values as the traits as long as nothing moves between the build and the reads.
- B, read from the traits at each read: slower, and no stronger guarantee, the cells being those of the build anyway.

### The edge rules and the merge

- A, the clamp to the border cells, the margin of four ulps, the merge by a bit per position (chosen): the cost of the merge does not grow with the cells read, and the order is the query order by construction.
- B, a merge of the sorted runs of the cells read by their heads: its cost grows with the number of cells read, which a radius larger than the grid makes every cell.

## Consequences

- Positive consequences: a flock of 1,000 objects keeps the same moves, bit for bit, in about a third of the step; a game moves from the whole query to the grid with one object and one call a step.
- Costs / constraints: the game sizes the grid to its world and its flock (a capacity, a rectangle); objects outside the rectangle crowd its border cells and cost more; the positions must not change between the build and the reads.
- Impact on modules and APIs: `traits` gains `NeighbourGrid` and three overloads of `Steering`; no new dependency; `FlockExample` reads its neighbours through a grid. A `null` passed as the flock of one of the three behaviors needs a typed `null` now that two overloads take an object (`SteeringFlockTest`).
- Impact on tests and documentation (including Android/DEX compatibility): `NeighbourGridTest` (40 seeded flocks of 250 objects inside and around the rectangle, a third on the edges of the cells, every velocity of each behavior through the grid equal, bit for bit, to that over the whole query for five cell sizes and seven radii; the neighbours just inside the radius across the edges; the cells read in query order; the border cells; the capacity; the refusals), `NeighbourGridFlockTest` (seeded flocks of 200 and 1,000 objects, 600 steps, every velocity equal at every step, the small flock leaving the rectangle), `FlockAllocationTest` with the grid, `FlockBenchmarkTest` with the grid; `Math`, arrays and `Long.numberOfTrailingZeros` only, shared code on API 26.

## Validation

Owner answers of 2026-12-08 to the question round of the batch; the signatures are reviewed in its pull request.
