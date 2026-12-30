# Standard traits

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Jump with the standard traits: coyote time, jump buffer and variable height

- Module: `traits`
- Types: `JumpSystem`, `Jumpable`
- Example: `JumpExample`
- Since: 11.0.0

Register `Jumpable.TYPE` with `Movable.TYPE`; `jumpable.setImpulse(metersPerSecond)` (positive, up), optionally `setCoyoteTime`, `setJumpBuffer` (0.1 s each), `setVariableHeight(true)` and `setCutFactor` (0.5). Add `new JumpSystem(world)` (slot 1000) with `GravitySystem`, `MovementSystem` and a `CollisionSystem` with tiles, which writes `grounded`. Each step, a game system below slot 1000 copies the jump action into `jumpable.setJumpHeld(held)`; the system finds the press and the release by itself. A press jumps if grounded or within the coyote time, else is kept for the jump buffer until the object lands; holding never jumps again, and there is no double jump. With the variable height, a release while rising multiplies the vertical velocity by the cut factor, once. `getCoyoteRemaining()`, `getBufferRemaining()` (s)

## Run the standard traits together in their order, with game systems between them, from the game loop

- Module: `traits`, `ecs`, `runtime`
- Types: `TransformCaptureSystem`, `JumpSystem`, `GravitySystem`, `MovementSystem`, `CollisionSystem`, `LifetimeSystem`, `CollisionListener`, `World`, `GameLoop`
- Example: `PipelineExample`
- Since: 11.0.0

Register the trait types, then `world.addSystem(...)` with `TransformCaptureSystem`, `JumpSystem` (1000), `GravitySystem` (2000), `MovementSystem` (3000), `CollisionSystem` (4000, its tiles with `setTiles`) and `LifetimeSystem` (5000), each at its own slot. Game systems take the slots between them: input below 1000, velocity decisions 1000 to 2000, collision reactions 4000 to 5000, bookkeeping after 5000. `world.update(stepSeconds)`, the update callback of the `GameLoop`, runs them in slot order, then flushes: an object created or removed by a system appears or vanishes at the end of the step

## Create a platformer hero, an enemy or a spark from an object definition file with the standard traits

- Module: `traits`, `ecs`
- Types: `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`, `StandardTraits`, `TraitFactoryRegistry`, `ObjectDefinition`
- Example: `HeroDefinitionExample`
- Since: 11.0.0

Create a `TraitFactoryRegistry` for the world and call `StandardTraits.register(registry)` once, or register the few a game uses: `registry.register(Movable.ID, movables, Movable.FACTORY)`. The ids are `lionengine:transformable`, `movable`, `gravity`, `jumpable`, `collidable`, `lifetime`; the parameters are the fields in lower camel case (`maxSpeed`, `coyoteTime`, `offsetX`...) with their defaults; `Gravity.acceleration`, `Jumpable.impulse`, `Collidable` `width` and `height`, `Lifetime.duration` are required, and `layer` and `mask` are `int` bit sets (`-1` for every layer). Runtime state (`grounded`, the timers) is refused. Read each file once (`JsonReader`, `ObjectDefinition.read`), then `create()` per object

## Steer an object toward a point, away from one, onto a moving target, at random or along a path found by A*

- Module: `traits`, `ecs`
- Types: `Steerer`, `Steering`, `Movable`, `Transformable`, `MovementSystem`, `GameSystem`, `RandomSource`
- Example: `SteeringExample`
- Since: 11.0.0

Register `Steerer.TYPE` with `Transformable.TYPE` and `Movable.TYPE`; each steered object needs a finite `movable.setMaxSpeed(s)`, and optionally `steerer.setMaxAcceleration(a)` (m/s²), or the id `lionengine:steerer` (`maxAcceleration`). A game system between slots 1000 and 2000 owns one `Steering` and, per object: `steering.start(transformable, movable, steerer, stepSeconds)`, its behaviors, summed by their weight `w`, then `steering.apply()`, the only write of the velocity. `seek(x, y, w)`, `flee(x, y, radius, w)`, `arrive(x, y, slowingRadius, w)`, `pursue(target, targetMovable, maxPrediction, w)`, `evade(target, targetMovable, maxPrediction, radius, w)`, `wander(distance, radius, jitter, random, w)` (the world's `RandomSource`), `follow(points, count, reachRadius, slowingRadius, w)`: `x, y` pairs made from the cells of a `GridPath`, `true` once within reach of the last one; `steerer.setPathIndex(0)` for a new path. Formulas: `features/game-ai.md`

## Steer a flock: keep apart, align, stay together, and turn away from the walls and the objects ahead

- Module: `traits`, `ecs`, `physics`
- Types: `Steering`, `NeighbourGrid`, `TraitReader`, `Query`, `RayCaster`, `ShapeQuery`, `CollisionSystem`, `Collidable`
- Example: `FlockExample`
- Since: 11.0.0

Once: the query of the flock (`world.createQuery(transformables, movables, steerers)`), its readers and one `NeighbourGrid` built at the start of each update (next row). Between `steering.start(...)` and `steering.apply()`: `separate(grid, radius, w)`, `align(grid, velocities, radius, w)` (the reader of the velocities of the same query), `cohere(grid, radius, w)`; a neighbour is another member closer than the radius. `avoid(caster, shapes, objects, mask, lookAhead, minimum, w)` casts one ray along the heading, `max(minimum, speed * lookAhead)` long, with a `RayCaster` against a `ShapeQuery` (the tiles; `(area, results) -> 0` for none) and the objects of the `CollisionSystem` in the layers of `mask`. One ray keeps the heading, not the body, off an obstacle: grow the shapes of the obstacles by the half size of the objects and a clearance, and keep the cohesion low. Formulas: `features/game-ai.md`

## Read the neighbours of a flock from a grid, built once per step

- Module: `traits`, `ecs`
- Types: `NeighbourGrid`, `Steering`, `TraitReader`, `Transformable`, `Movable`
- Example: `FlockExample`
- Since: 11.0.0

One `new NeighbourGrid(x, y, width, height, cellSize, capacity)` per game system: the rectangle the flock flies in, square cells of about the radius of the behaviors, the largest count of objects. At the start of each update, `grid.build(positions)` with the reader of the positions of the flock's query (more objects than the capacity: `IllegalStateException`); then the behaviors of the row above read it. Change no position and do not flush between the build and the reads. An object outside the rectangle counts in the nearest border cell, which costs more when crowded

## Run an object through a loop, along walls and ceilings, or on any curve of lines and arcs, falling off when too slow

- Module: `physics`, `traits`, `ecs`
- Types: `Track`, `TrackRider`, `TrackSystem`, `Transformable`, `Movable`, `Collidable`, `World`
- Example: `LoopExample`
- Since: 11.0.0

Build a `Track` once: `new Track(x, y, angle).line(length).arc(radius, sweep).line(length)`, degrees counter-clockwise from `+X`, a positive sweep turning left; a rider stands on its left side, so a loop is `arc(radius, 360)` starting at angle `0`. `getX(d)`, `getY(d)`, `getAngle(d)` give its place at a distance along it. Register `TrackRider.TYPE` beside `Transformable`, `Movable` and `Collidable`, then `new TrackSystem(world)`, `addTrack(track)`, `world.addSystem(system)` (slot 3100). Per rider: `setGravity(g)` (along the track, m/s², negative down) and `setGripSpeed(s)` (slower, it falls off a wall or a ceiling; `0` never), or the id `lionengine:track-rider`. A rider enters at the start going forward or by landing on a floor, and leaves at the ends or with `leave()`; read `isRiding()`, `getAngle()` to draw it turned, `getSpeed()`. Its box stays upright; it is grounded from the step after it leaves on a floor

## Write a game-defined trait and system on the model of the standard traits

- Module: `ecs`, `traits`
- Types: `TraitType`, `TraitStorage`, `TraitReader`, `SlottedSystem`, `Query`, `World`
- Example: `PatrolExample`
- Since: 11.0.0

A trait class holds data only: private fields, accessors in world units, a public `TraitType` constant `TYPE` (`create` in the reset state, `reset` back to it). A system, created with the world and the storages of `register`, makes one query with `world.createQuery` and one `storage.createReader(query)` per trait type in its constructor; its step reads `reader.get(i)` for `i` below `query.getCount()` (`query.getId(i)` for the ID). It implements `SlottedSystem`, `getSlot()` giving a slot of the game ranges, and is added with `world.addSystem(system)`. Recipe: `game-development-guide.md`, "Recipe: a game-defined trait and system"

## Read the ground under the two feet of a character: the floor found under each foot, its height, its kind and its marks, an edge or a marked floor

- Module: `traits`
- Types: `GroundProbe`, `GroundContact`, `GroundKind`, `CollisionSystem`
- Example: `TileSidesExample`
- Since: 11.0.0

`new GroundProbe(collisionSystem)` reads the tiles of the system. After the step, `probe.probe(x, bottom, width, up, down, contact)` with a reused `GroundContact`: the feet are the points `x - width / 2` and `x + width / 2`; for each, the highest floor from `up` meters above the bottom to `down` meters under it. `contact.getFeet()` (`NONE`, `LEFT`, `RIGHT`, `BOTH`), `isFound(foot)`, `getHeight(foot)`, `getKind(foot)` (`GroundKind.SOLID`, `PLATFORM`, `SIDE`, `SLOPE`, `NONE`), `getMarks(foot)` (the marks of the floor's cell, from `setMarkQuery` of the system). It changes nothing, and does not probe the solid and platform objects

## Hang from a rope or a climbing edge marked on the cells: catch it while falling, move along it, climb up, let go or jump; climb down from it to hang

- Module: `traits`, `physics`, `tilemap`
- Types: `Hanger`, `HangKind`, `HangSystem`, `HangListener`, `HangEvent`, `HangState`, `MarkQuery`, `TileMarks`
- Example: `RopeExample`
- Since: 11.0.0

Kinds of lines: `HangKind.rope(marks)`, `HangKind.ledge(marks)`, `new HangKind(marks, move, climb[, height])` (a mask of cell marks; moved along or not; climbed or not; the line at the top of its cells or at a fraction of them), `HangKind.surface(marks, move, climb)` for a rope that follows the slopes. Register `Hanger.TYPE` beside `Transformable`, `Movable`, `Collidable` and `Jumpable`; `new HangSystem(world, kinds)`, `setMarkQuery(tileMarks)` (none: nothing caught), `setTiles(map)` (the shapes a climb must not overlap), `world.addSystem(system)` (slot 3200). Per hanger: `setHands(x, y)` (meters from the middle of the top of its box), `setCatchDistance(m)`, `setDelay(s)` after a release (0.25), `setClimbDuration(s)`, `setGrip(m)`, `setEndMargin(m)`, `setKinds(mask)`, or the id `lionengine:hanger`. A free hanger not moving up catches the highest line its hands cross; hanging, its horizontal velocity moves it along. Read `isHanging()`, `getState()`, `getKind()`, `getLineY()`, `getLineGradient()`. From the input: `system.climb(id)`, `release(id)`, `jump(id, vx, vy)`, `descend(id)` for a grounded hanger to climb down and hang, `cancel(id)` for a hit. `addHangListener((id, event, kind, minX, maxX, y) -> ...)` hears `HangEvent.CATCH`, `RELEASE`, `JUMP` and `CLIMB`

## Fire a shot straight or aimed at a point, falling under gravity or not, living a while, ending on the first object of its mask, on a wall or at its life, with the id of its effect

- Module: `traits`, `ecs`, `physics`
- Types: `Projectile`, `ProjectileSystem`, `ProjectileListener`, `ProjectileEnd`, `CollisionSystem`, `Lifetime`, `Gravity`
- Example: `ProjectileExample`
- Since: 11.0.0

Register `Projectile.TYPE` beside `Transformable`, `Movable`, `Collidable` and, as needed, `Gravity` and `Lifetime`. `new ProjectileSystem(world)`, `world.addSystem(system)` (slot 4500), and give it to the collision three times: `addCollisionListener(system)`, `addSolidContactListener(system)`, `addTileContactListener(system)`. Per shot: `setSpeed(metersPerSecond)` (required), `setAimed(true)` to aim, `setHittingTiles(false)` to cross the tiles, `setEffect("game:spark")`, or the id `lionengine:projectile`, and a swept `Collidable` with its layer and mask. After the flush that creates it, `system.fire(id, dx, dy)` along a direction, or `system.aim(id, x, y)` at a point (with a `Gravity`, the lower arc through it, 45 degrees when out of reach). A shot ends once, on an object, a solid tile or the end of its life: `addProjectileListener((projectile, end, x, y, other, effect) -> ...)` (`ProjectileEnd.HIT_OBJECT`, `HIT_TILE`, `EXPIRED`) lets the game create the effect; the shot is removed at the flush

## Query shapes and sort object identifiers in a system of the game without allocating at each step

- Module: `physics`, `core`
- Types: `BoxBuffer`, `ShapeQuery`, `Box`, `Sorts`
- Example: `LineOfSightExample` (the buffer of boxes), `SortsExample` (the sort)
- Since: 11.0.0

`new BoxBuffer()` once per system, then `int count = buffer.query(shapes, area)` and `buffer.get(i)`: the buffer owns the boxes, grows and queries again when they do not fit, and never shrinks; two queries read at the same time need two buffers. `box.setBounds(minX, minY, maxX, maxY)` sets the area from its edges. `Sorts.sort(ids, count)` sorts the first `count` values of a `long[]` in place, without allocation; outside the path of a step, `Arrays.sort` is faster
