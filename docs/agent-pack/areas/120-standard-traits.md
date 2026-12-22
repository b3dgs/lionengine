# Standard traits

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Jump with the standard traits: coyote time, jump buffer and variable height

- Module: `traits`
- Types: `JumpSystem`, `Jumpable`
- Example: `JumpExample`
- Since: 11.0.0

Register `world.register(Jumpable.TYPE)` with `Movable.TYPE`, set `jumpable.setImpulse(metersPerSecond)` (positive, Y up), optionally `setCoyoteTime`, `setJumpBuffer` (0.1 s each), `setVariableHeight(true)` and `setCutFactor` (0.5), then `world.addSystem(new JumpSystem(world))` (or `(world, excluded)`; slot 1000), with `GravitySystem`, `MovementSystem` and a `CollisionSystem` with tiles, which writes `grounded`. Each step, a game system below 1000 copies its jump action into `jumpable.setJumpHeld(held)`; the system sees a press (held now, not at its previous step) and a release by itself, nothing to clear. A press jumps if `grounded` (written by the collision of the previous step) or within the coyote time after the last grounded step; otherwise it is kept for the jump buffer and jumps at the first step that sees the object grounded. The jump replaces the vertical velocity by the impulse, clears `grounded` and consumes both windows (no double jump); holding the jump never jumps again. With the variable height on, a release while ascending multiplies the vertical velocity by the cut factor, once per jump. `getCoyoteRemaining()` and `getBufferRemaining()` read the windows (s). Objects need `Movable` and `Jumpable`; no allocation per step; runtime thread only (REQ-STD-004, REQ-STD-008, REQ-STD-011, ADR-0084, `features/standard-traits.md`)

## Run the standard traits together in their order, with game systems between them, from the game loop

- Module: `traits`, `ecs`, `runtime`
- Types: `TransformCaptureSystem`, `JumpSystem`, `GravitySystem`, `MovementSystem`, `CollisionSystem`, `LifetimeSystem`, `CollisionListener`, `World`, `GameLoop`
- Example: `PipelineExample`
- Since: 11.0.0

Register the six trait types, then add `new TransformCaptureSystem(world)` with `world.addSystem(system)`, then `JumpSystem` (1000), `GravitySystem` (2000), `MovementSystem` (3000), `CollisionSystem` (4000, its tiles given with `setTiles`) and `LifetimeSystem` (5000), each at its own slot; game systems take the slots between them (ADR-0034: input below 1000, velocity decisions 1000 to 2000, collision reactions 4000 to 5000, bookkeeping after 5000). Each `world.update(stepSeconds)` runs them in slot order with the constant step, then flushes: an object created by a reaction or removed on expiry exists or vanishes at the end of the step. Give `world::update` (or a method calling it) to the `GameLoop` as its update callback; the state depends on the steps only, never on the display rate (test `PipelineExampleTest` with `ControllableClock`). Runtime thread only (REQ-STD-008, ADR-0085, `features/standard-traits.md`)

## Create a platformer hero, an enemy or a spark from an object definition file with the standard traits

- Module: `traits`, `ecs`
- Types: `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`, `StandardTraits`, `TraitFactoryRegistry`, `ObjectDefinition`
- Example: `HeroDefinitionExample`
- Since: 11.0.0

Create a `TraitFactoryRegistry` for the world and call `StandardTraits.register(registry)` once for every standard trait (a type the world has already keeps its storage; ADR-0463), or register the few a game uses one by one: `registry.register(Movable.ID, movables, Movable.FACTORY)`; the ids are the `ID` constants, `lionengine:transformable`, `lionengine:movable`, `lionengine:gravity`, `lionengine:jumpable`, `lionengine:collidable`, `lionengine:lifetime`. Parameter names are the field names in lower camel case (`maxSpeed`, `terminalVelocity`, `coyoteTime`, `offsetX`, ...), with the defaults of the fields; `Gravity.acceleration`, `Jumpable.impulse`, the `Collidable` `width` and `height` and `Lifetime.duration` are required; `Collidable` `layer` and `mask` are `int` bit sets (`-1` for every layer). The runtime state (previous position, `grounded`, the jump held flag, the coyote and buffer times remaining) is not a parameter and is refused. Read each file once (`JsonReader`, `ObjectDefinition.read`), then `create()` per object; no allocation when creating (REQ-RT-007, REQ-DEF-002, ADR-0137)

## Steer an object toward a point, away from one, onto a moving target, at random or along a path found by A*

- Module: `traits`, `ecs`
- Types: `Steerer`, `Steering`, `Movable`, `Transformable`, `MovementSystem`, `GameSystem`, `RandomSource`
- Example: `SteeringExample`
- Since: 11.0.0

Register `world.register(Steerer.TYPE)` with `Transformable.TYPE` and `Movable.TYPE`; give each steered object a finite `movable.setMaxSpeed(s)` (an infinite one throws `IllegalStateException` at the first behavior) and optionally `steerer.setMaxAcceleration(a)` (m/s², positive, no limit by default), or the registry id `lionengine:steerer` with the parameter `maxAcceleration` (ADR-0137). A game system of the decision band (slots 1000 to 2000, before `MovementSystem`) owns one `Steering` and, for each object: `steering.start(transformable, movable, steerer, stepSeconds)`, then its behaviors, each with a weight (positive or zero), summed in the order of the calls: `seek(x, y, w)` (`Δv = s * u - v`), `flee(x, y, radius, w)` (`-s * u - v` under the radius, nothing beyond), `arrive(x, y, slowingRadius, w)` (`s * min(1, d / radius) * u - v`, `-v` at the point), `pursue(target, targetMovable, maxPrediction, w)` and `evade(target, targetMovable, maxPrediction, radius, w)` with the `Transformable` and the `Movable` of the target (seek or flee the target moved by its velocity times `min(d / s, T)`), `wander(distance, radius, jitter, random, w)` (the world's `RandomSource`; the wander angle of the steerer moves by `(2r - 1) * jitter * step`), `follow(points, count, reachRadius, slowingRadius, w)` (`x, y` pairs the game computes from the cells of a `GridPath`; the path index of the steerer moves on within the reach radius, the object arrives at the last point, `true` once within reach of it; set the index back to `0` with `steerer.setPathIndex(0)` for a new path); then `steering.apply()`, the only write of the velocity: the sum, its length limited to the maximum acceleration times the step, added to the velocity, the steering ended. Deterministic for the same world, seed and calls; runtime thread only; no allocation (REQ-STD-019, ADR-0230, ADR-0255, ADR-0463, `features/game-ai.md`)

## Steer a flock: keep apart, align, stay together, and turn away from the walls and the objects ahead

- Module: `traits`, `ecs`, `physics`
- Types: `Steering`, `NeighbourGrid`, `TraitReader`, `Query`, `RayCaster`, `ShapeQuery`, `CollisionSystem`, `Collidable`
- Example: `FlockExample`
- Since: 11.0.0

Create the query of the flock once (`world.createQuery(transformables, movables, steerers)`) and its readers (`transformables.createReader(flock)`, `movables.createReader(flock)`, ADR-0157), and one `NeighbourGrid` built from the positions at the start of each update (next row; its capacity holds the whole flock). In the game system of the steering, between `steering.start(...)` and `steering.apply()` as the behaviors of the row above: `separate(grid, radius, w)` (`Δv = s * w`, `w` the sum of the unit vectors away from each neighbour scaled by `1 - d / radius`, its length limited to `1`), `align(grid, velocities, radius, w)` (`Δv = mean(v_j) - v`, the velocities a reader of the query the grid was built from, else `IllegalArgumentException`), `cohere(grid, radius, w)` (seek the mean position of the neighbours); a neighbour is a member other than the steered `Transformable` (by identity) closer than the radius, walked in the query order; no neighbour, nothing. `avoid(caster, shapes, objects, mask, lookAhead, minimum, w)`: a ray from just outside the box of the `Transformable` (its position at the center, its width and height) along the heading (`+X` at rest), of length `max(minimum, |v| * lookAhead)`, cast with the system's own `RayCaster` against a `ShapeQuery` (the tiles; `(area, results) -> 0` without tiles) and with `CollisionSystem.castRay` against the objects of its last step in the layers of `mask`; at the nearest hit (the shape on a tie) `Δv = s * (1 - f) * n`; nothing on a miss or a `(0, 0)` normal (the ray starting inside a shape). One ray keeps the heading, not the body, off an obstacle: grow the collision shapes of the obstacles by the half size of the objects and a clearance, and keep the cohesion low (the one ray kept by the owner, ADR-0271). Deterministic; runtime thread only; no allocation once the buffer of the caster fits (REQ-STD-020, ADR-0230, ADR-0262, ADR-0463, `features/game-ai.md`)

## Read the neighbours of a flock from a grid, built once per step

- Module: `traits`, `ecs`
- Types: `NeighbourGrid`, `Steering`, `TraitReader`, `Transformable`, `Movable`
- Example: `FlockExample`
- Since: 11.0.0

Create one `new NeighbourGrid(x, y, width, height, cellSize, capacity)` per game system: the bottom-left corner and the size of the rectangle the flock flies in, square cells (about the radius of the behaviors: nine cells read), the largest count of objects of the flock (sizes positive and finite, capacity at least `1`, else `IllegalArgumentException`). At the start of each update, before steering any object: `grid.build(positions)`, the reader of the positions of the flock's query (more objects than the capacity: `IllegalStateException`, the previous content kept). Then, between `steering.start(...)` and `steering.apply()`: `separate(grid, radius, w)`, `align(grid, velocities, radius, w)` (the velocities a reader of the query of the last build, else `IllegalArgumentException`), `cohere(grid, radius, w)`; a grid never built is an `IllegalStateException`. They read only the cells around the steered object, in the query order, and give the velocities a walk of the whole flock would, bit for bit, as long as no position changes between the build and the reads (no flush either). An object on the edge of two cells is in the one to its right or above it, an object outside the rectangle in the nearest border cell (crowded border cells cost more). 1,000 objects: about 2 ms a step with the avoidance, the movement and the collision. Runtime thread only; no allocation after construction (REQ-STD-021, ADR-0272, ADR-0279, ADR-0463, `features/game-ai.md`)

## Run an object through a loop, along walls and ceilings, or on any curve of lines and arcs, falling off when too slow

- Module: `physics`, `traits`, `ecs`
- Types: `Track`, `TrackRider`, `TrackSystem`, `Transformable`, `Movable`, `Collidable`, `World`
- Example: `LoopExample`
- Since: 11.0.0

Build a `Track` once from a start point and angle (degrees, counter-clockwise from `+X`, Y up): `new Track(x, y, angle).line(length).arc(radius, sweep).line(length)` (a positive sweep turns left; its up side, where a rider stands, is on its left: a loop is `arc(radius, 360)` starting at angle `0`, standing on `(x, y)`; invalid values throw `IllegalArgumentException`); `getX(d)`, `getY(d)`, `getAngle(d)`, `getDirectionX(d)`, `getDirectionY(d)` give its place at a distance `d` along it, `cross(x0, y0, x1, y1)` the first place a segment crosses from the up side (or `Track.NO_CROSSING`). Register `world.register(TrackRider.TYPE)` beside `Transformable.TYPE`, `Movable.TYPE` and `Collidable.TYPE`, create `new TrackSystem(world)` (or with excluded storages), `addTrack(track)` and `world.addSystem(system)` (slot 3100, after `MovementSystem`, before `CollisionSystem`). Give each rider `rider.setGravity(g)` (along the track, m/s², negative down) and `rider.setGripSpeed(s)` (under it, it falls off a wall or a ceiling; `0` never), or the registry id `lionengine:track-rider` (`gravity`, `gripSpeed`). A rider enters a track at its start going forward or lands on a floor of it, rides with the speed of its velocity along the track, leaves it at its ends; read `isRiding()`, `getAngle()` (to draw it turned), `getSpeed()`, and let it go with `leave()`. Its box stays upright; it is grounded from the step after it leaves on a floor.

## Write a game-defined trait and system on the model of the standard traits

- Module: `ecs`, `traits`
- Types: `TraitType`, `TraitStorage`, `TraitReader`, `SlottedSystem`, `Query`, `World`
- Example: `PatrolExample`
- Since: 11.0.0

A data-only trait class with private fields and accessors in world units and a public `TraitType` constant `TYPE` (`create` in the reset state, `reset` back to it); a system created with the world and the storages of `register` (and optionally an array of excluded types), one query from `world.createQuery` exposed by `getQuery()`, one `TraitReader` per trait type of the query (`storage.createReader(query)`, once, in the constructor) so that the step reads `reader.get(i)` for `i` from `0` to `query.getCount()` without checking each object again (`query.getId(i)` gives the ID when a change needs it; ADR-0157), a slot in the game ranges of ADR-0034 given by `getSlot()` (`SlottedSystem`), added with `world.addSystem(system)`, its storages read with `world.getStorage(type)`; no allocation per step and the bytes per instance measured (test `PatrolExampleTest`). The example's `Patrol` and `PatrolSystem` (slot 1500) walk guards between two bounds with `Gravity`, `Movement` and `Collision`. Recipe: `game-development-guide.md`, "Recipe: a game-defined trait and system" (REQ-STD-007, REQ-TRAIT-001, ADR-0085)

## Read the ground under the two feet of a character: the floor found under each foot, its height, its kind and its marks, an edge or a marked floor

- Module: `traits`
- Types: `GroundProbe`, `GroundContact`, `GroundKind`, `CollisionSystem`
- Example: `TileSidesExample`
- Since: 11.0.0

`new GroundProbe(collisionSystem)` (which reads the tiles of the system) and, after the step, `probe.probe(x, bottom, width, up, down, contact)` with a `GroundContact` of the caller: the feet are the points `x - width / 2` (`GroundContact.LEFT`) and `x + width / 2` (`RIGHT`), one point for a width of `0`; for each foot the highest floor at its X whose top is from `up` meters above the bottom to `down` meters under it, edges included: the top of a solid shape or of a platform, a sided `TOP`, or the floor of a slope there. `contact.getFeet()` (`NONE`, `LEFT`, `RIGHT`, `BOTH`), `isFound(foot)`, `getHeight(foot)` (`Double.NEGATIVE_INFINITY` when not found), `getKind(foot)` (`GroundKind.SOLID`, `PLATFORM`, `SIDE`, `SLOPE`, the first kept on a tie, `NONE` when not found), `getMarks(foot)` (the marks of the mark query of the system, `setMarkQuery`, at the center of the floor's cell). Read only: the push-out keeps its one point and the grounded flag; the solid and platform objects are not probed. A non-finite position, a negative or non-finite width, `up` or `down`, or a `null` contact is an `IllegalArgumentException`. No allocation in steady state, runtime thread only (REQ-STD-023, ADR-0424)

## Hang from a rope or a climbing edge marked on the cells: catch it while falling, move along it, climb up, let go or jump; climb down from it to hang

- Module: `traits`, `physics`, `tilemap`
- Types: `Hanger`, `HangKind`, `HangSystem`, `HangListener`, `HangEvent`, `HangState`, `MarkQuery`, `TileMarks`
- Example: `RopeExample`
- Since: 11.0.0

Declare the kinds of lines, `new HangKind(marks, move, climb)` (a mask of cell marks, not `0`; moved along or held still; climbed or not; the line at the top of its cells, or `new HangKind(marks, move, climb, height)` with a height in `[0, 1]` of the cell from its bottom; refused with an `IllegalArgumentException`). Register `world.register(Hanger.TYPE)` beside `Transformable.TYPE`, `Movable.TYPE`, `Collidable.TYPE` and `Jumpable.TYPE`, create `new HangSystem(world, kinds)` (1 to 32 kinds, copied, for example `HangKind.rope(marks)` and `HangKind.ledge(marks)`; or with excluded storages), `setMarkQuery(tileMarks)` (the marks of the cells, a `MarkQuery` such as the `TileMarks` of the map; none: nothing caught), `setTiles(map)` (the solid shapes a climb must not overlap; none: every climb fits) and `world.addSystem(system)` (slot 3200, after `MovementSystem` and `TrackSystem`, before `CollisionSystem`). Give each hanger `setHands(x, y)` (meters from the middle of the top of its box; put them beyond the side it faces to grab a ledge beside its box), `setCatchDistance(m)`, `setDelay(s)` (`Hanger.DEFAULT_DELAY`, 0.25 s, after a release or a jump), `setClimbDuration(s)` and `setKinds(mask)` (the kind indexes caught, `Hanger.ALL_KINDS`), or the registry id `lionengine:hanger` (`handsX`, `handsY`, `catchDistance`, `delay`, `climbDuration`, `kinds` as a list of indexes). A line is a run of cells of one row whose marks meet the marks of a kind; a free hanger, its delay over and not moving up, catches the highest line under its hands crossed in the step (`handsEnd - catchDistance <= line <= handsPrevious`, the X of the hands in the span, ends included): put with its hands on it, velocity `0`, not grounded. Hanging, it moves along a kind that allows it with its horizontal velocity, stopped at the ends and by walls, or is held still; read `getState()`, `isHanging()`, `getKind()`, `getLineMinX()`, `getLineMaxX()`, `getLineY()`. From the game's input: `system.climb(id)` (a kind that allows it and a box that fits standing on the line, centered on the hands; stands after the climb duration, grounded at the next step), `system.release(id)`, `system.jump(id, vx, vy)` (each `false` when it does not hang), and `system.descend(id)` for a free hanger whose `Jumpable` is grounded on a line of a kind that allows climbing and that it catches (`false` in the air, on no such line, or when its box hanging there would overlap a solid shape of `setTiles`; a rope stood on needs a floor that is not a solid shape, a one-way platform of the tiles of the `CollisionSystem`): it climbs down for the climb duration, `CLIMBING` with `isDescending()`, held where it stood, then hangs with its hands on the line at the X of the middle of the bottom of its box. `addHangListener((id, event, kind, minX, maxX, y) -> ...)` gets `HangEvent.CATCH` (also at the end of a climb down), `RELEASE` (also when the line under the hands loses its marks), `JUMP` and `CLIMB` (the end of a climb up, or the start of a climb down in the call of `descend`, told by `isDescending()`). No allocation per step once its buffers fit, runtime thread only (REQ-STD-024, ADR-0426, ADR-0444)

## Fire a shot straight or aimed at a point, falling under gravity or not, living a while, ending on the first object of its mask, on a wall or at its life, with the id of its effect

- Module: `traits`, `ecs`, `physics`
- Types: `Projectile`, `ProjectileSystem`, `ProjectileListener`, `ProjectileEnd`, `CollisionSystem`, `Lifetime`, `Gravity`
- Example: `ProjectileExample`
- Since: 11.0.0

Register `world.register(Projectile.TYPE)` beside `Transformable.TYPE`, `Movable.TYPE`, `Collidable.TYPE` and, as the shot needs, `Gravity.TYPE` and `Lifetime.TYPE`; create `new ProjectileSystem(world)`, `world.addSystem(system)` (slot 4500, after `CollisionSystem` and before `LifetimeSystem`) and register it to the collision three times, once each: `collision.addCollisionListener(system)`, `collision.addSolidContactListener(system)`, `collision.addTileContactListener(system)`. Give each shot `setSpeed(metersPerSecond)` (positive, required), `setAimed(true)` to aim, `setHittingTiles(false)` to ignore the tile contacts, `setEffect("game:spark")` (not empty), or the registry id `lionengine:projectile` (`speed`, `aimed`, `hitsTiles`, `effect`), and a swept `Collidable` with its layer and mask. Once the shot is alive (after the flush that creates it): `system.fire(id, dx, dy)` (velocity `speed` along the direction, normalized, a zero direction refused) or `system.aim(id, x, y)` (an aimed shot with a `Gravity`: the lower arc at its speed through the point from its position, 45 degrees toward it when out of reach; otherwise straight at the point). At its slot the system ends each shot at most once, first on a hit of an object (the lowest ID of the enter pairs of the step, or of the solid, platform and pushable objects and the bodies that stopped it), then on a solid tile contact when it hits tiles (a non-trigger mover), then at the end of its life, calls `addProjectileListener((projectile, end, x, y, other, effect) -> ...)` in ascending ID (`ProjectileEnd.HIT_OBJECT`, `HIT_TILE`, `EXPIRED`; `other` the object hit or `World.NO_OBJECT`; the effect id or `null`), the game creating the effect object, and removes the shot at the flush. Deterministic (only `sqrt`), no allocation per step, runtime thread only (REQ-STD-025, ADR-0428, ADR-0463)

## Query shapes and sort object identifiers in a system of the game without allocating at each step

- Module: `physics`, `core`
- Types: `BoxBuffer`, `ShapeQuery`, `Box`, `Sorts`
- Example: `LineOfSightExample` (the buffer of boxes), `SortsExample` (the sort)
- Since: 11.0.0

`new BoxBuffer()` once per system, then `int count = buffer.query(shapes, area)` and `buffer.get(i)`: the buffer owns the boxes, grows and queries again when they do not fit, and never shrinks; two queries read at the same time need two buffers. `box.setBounds(minX, minY, maxX, maxY)` sets the area from its edges. `Sorts.sort(ids, count)` sorts the first `count` values of a `long[]` in place, without allocation; outside the path of a step, `Arrays.sort` is faster (REQ-PHYS-001, REQ-PERF-001, ADR-0463)
