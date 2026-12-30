# Tile and object contacts

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Know which tile stopped an object and on which side: a block hit from below, a wall, a floor

- Module: `traits`, `physics`
- Types: `CollisionSystem`, `TileContactListener`, `MoverSide`, `Box`
- Example: `BlockHitExample`
- Since: 11.0.0

`collision.addTileContactListener((object, side, shape) -> ...)` on a system with tiles (`setTiles`); called inside the step after the push-out of each object stopped by a solid shape or a one-way platform: the side of the object that touches, `MoverSide.LEFT`, `RIGHT` (X pass), then `FLOOR` or `CEILING` (Y pass), at most one per axis; `shape` is the cell at the bound, the nearest to the object center when several share it, valid during the call only (copy it); `Math.floor(shape.getX())` and `getY()` give the cell of a map at 1 m per tile. A resting object reports nothing; listeners may change traits and record structural changes, as a `CollisionListener`; `removeTileContactListener` stops one; no allocation, runtime thread only

## Test circles, cast a ray or sweep a box or a circle against boxes and circles, and find the first tile or shape a ray meets (line of sight, aim, thrown ball)

- Module: `physics`
- Types: `Circle`, `Ray`, `RayHit`, `RayCaster`, `ConvexShape`, `ShapeQuery`, `Box`, `BoxBuffer`
- Example: `LineOfSightExample`
- Since: 11.0.0

`Ray.box`, `Ray.circle`, `Ray.shape` (an `OrientedBox` or a `ConvexPolygon` at its pose), `Ray.sweepBox` and `Ray.sweepCircle` write the first contact into a reused `RayHit` (fraction of the ray, point, normal out of the shape met; the point of a sweep is the center of the moving shape) and return `false` when there is none; `new RayCaster()` then `caster.cast(query, x, y, dx, dy, hit, shape)` finds the nearest shape of a `ShapeQuery` (the solid tiles of a `TileMap`) and copies it into `shape`; the overlap is strict, so a ray along the seam of two tiles meets neither; to sweep a ball against the tiles near its path, `near.query(walls, path)` of a `BoxBuffer` kept by the game gives their boxes; no allocation once the caster's buffer fits; the objects of a world: `CollisionSystem.castRay`, the row of `RayCastExample`

## Describe turned boxes and convex polygons, compute their mass and moment of inertia, and find the contact points of any two circles, boxes or polygons (the narrow phase of rigid bodies)

- Module: `physics`
- Types: `OrientedBox`, `ConvexPolygon`, `ConvexShape`, `MassData`, `ContactManifold`, `Circle`
- Example: `BoxStackExample`
- Since: 11.0.0

`new OrientedBox(x, y, halfWidth, halfHeight, angle)` (degrees counter-clockwise) and `new ConvexPolygon(new double[] {x0, y0, x1, y1, ...})` (3 to 8 local vertices, counter-clockwise, strictly convex) placed by `setPose(x, y, angle)`, both a `ConvexShape` with `getVertexX(i)`, `getVertexY(i)` and bounds. `massData.compute(shape, density)` (kg/m²) gives `getMass()` (kg), the center of mass and `getInertia()` (kg·m² about it). `manifold.collide(a, b)`, for circles and convex shapes, tells whether they meet and fills `getCount()` (up to 2), the unit normal from `a` toward `b`, and per point `getPointX(i)`, `getPointY(i)`, `getDepth(i)`, `getFeature(i)` (a key kept while the same edges touch)

## Give objects a mass, a rotation, friction and bounce: stacks that rest, balls that bounce, crates that slide down a ramp, on solid tiles (rigid bodies)

- Module: `dynamics`, `physics`, `traits`
- Types: `RigidBody`, `BodyType`, `DynamicsSystem`, `DynamicsSettings`, `OrientedBox`, `ConvexPolygon`, `Circle`, `ShapeQuery`, `TraitFactoryRegistry`
- Example: `BoxStackExample`
- Since: 11.0.0

Register `RigidBody.TYPE` beside `Transformable.TYPE` (its position is the center of mass, meters, Y up), then add `new TransformCaptureSystem(world)` and `new DynamicsSystem(world)` (slot 3500). `body.setShape(...)` with a circle, a box or a polygon (copied; a body without a shape is not stepped); `setType(BodyType.STATIC | KINEMATIC | DYNAMIC)` (default `DYNAMIC`), `setDensity` (kg/m², 1), `setAngle` (degrees), `setVelocity` (m/s), `setAngularVelocity` (degrees/s), `setDamping`, `setGravityScale`, `setFixedRotation`, `setFriction` (0.6), `setRestitution` (0), `setLayer`, `setMask`. `applyForce`, `applyTorque`, `applyImpulse` (and `At` a point) act at the next step. `system.getSettings()` holds the gravity (`(0, -9.81)`) and the solver; `system.setTiles(map)` holds the bodies on the tiles. In an object definition file, `registry.register(RigidBody.ID, bodies, RigidBody.FACTORY)`, id `lionengine:rigid-body`: `type` (`"static"`, `"kinematic"`, `"dynamic"`), one shape (`radius`, `halfWidth` and `halfHeight`, `vertices`, `outline`, or `parts`), then the fields above in lower camel case (`linearDamping`, `velocityX`, `trigger`, `swept`...)

## Give one rigid body several shapes or a concave outline (a hammer, a cup, a cart, a table), and let bodies slide down the slopes and land on the one-way tiles of a map (rigid bodies)

- Module: `physics`, `dynamics`, `tilemap`
- Types: `CompoundShape`, `RigidBody`, `MassData`, `DynamicsSystem`, `TileShapes`
- Example: `SledgeHillExample`
- Since: 11.0.0

`compound.add(circle)` and `compound.add(box or polygon)` keep each shape where it stands in the coordinates of the compound; `compound.addOutline(new double[] {x0, y0, x1, y1, ...})` cuts a concave outline (counter-clockwise, not crossing itself) into convex parts; then `body.setShape(compound)`. The position of the body is the center of mass of the whole: `massData.compute(compound, density)` gives it in the coordinates of the parts, to place the body by its bottom; an overlap of two parts counts twice in the mass. The body reports one contact per other body or tile. In a definition file: `outline`, or `parts`, an array of shapes with `x`, `y`, `angle`. `system.setTiles(map)` reads every shape of the map: slopes are solid under their surface, a platform holds the bodies that come from above. Not replicated by `DynamicsCodecs.RIGID_BODY`

## Hear when rigid bodies start and stop touching, make zones that only report what enters them, keep fast bodies from crossing thin walls, and let bodies at rest sleep (rigid bodies)

- Module: `dynamics`
- Types: `RigidContactListener`, `RigidContact`, `RigidBody`, `DynamicsSystem`, `DynamicsSettings`
- Example: `RopeBridgeExample` (a trigger and a contact listener), `PlankCoverExample` (a swept shot)
- Since: 11.0.0

`system.addContactListener(listener)` hears, after each step, every `onEnd`, then every `onBegin`, one per pair at most. The `RigidContact` is reused, valid during the call: `getObjectA()`, `getObjectB()` (`World.NO_OBJECT` for a tile: `isTile()`, `getTileX()`, `getTileY()`), the normal from `A` toward `B`, the middle point, the normal impulse, `isTrigger()`; a removed body ends its contacts at the next step with its stale ID. `body.setTrigger(true)`: contacts reported, never solved. `body.setSwept(true)` on a dynamic body: it stops at its first hit of a static or kinematic body or a solid tile, however fast. Bodies at rest for `0.5 s` sleep and wake when touched or pushed; `settings.setSleep(time, speed, spin)`, `setSleepEnabled(false)`, `body.isSleeping()`, `body.setSleeping(true)` to place a settled body asleep

## Find the nearest rigid body a ray meets (a line of sight behind crates, a laser stopped by a plank), beside the objects of the collision

- Module: `dynamics`, `traits`, `physics`
- Types: `DynamicsSystem`, `CollisionSystem`, `RayHit`, `RigidBody`
- Example: `PlankCoverExample`
- Since: 11.0.0

After a step, `dynamics.castRay(x, y, dx, dy, mask, hit)` returns the ID of the nearest body of the last step whose layer is in the mask, by its real shape at its angle, never a trigger, the lower ID on a tie, or `World.NO_OBJECT` with the hit unchanged; it meets neither the tiles nor the objects without a `RigidBody`: cast the same ray with `collision.castRay` (and a `RayCaster` for the tiles) and keep the lowest `hit.getFraction()`; a body added, reshaped or removed since the step is not met; the time grows with the number of bodies, no allocation once warm

## Join rigid bodies: ropes and springs, hinges that turn with limits and a motor (a swinging lamp, a wheel, a rope bridge), welded bodies (rigid bodies)

- Module: `dynamics`
- Types: `DynamicsSystem`, `Joint`, `DistanceJoint`, `RevoluteJoint`, `WeldJoint`, `JointListener`, `RigidBody`
- Example: `RopeBridgeExample`
- Since: 11.0.0

Once both objects are flushed with a `Transformable` and a `RigidBody`: `system.createDistanceJoint(a, b, ax, ay, bx, by)` (two anchors), `createRevoluteJoint(a, b, x, y)` or `createWeldJoint(a, b, x, y)` (one shared anchor), in world meters at the current poses. `DistanceJoint`: rigid at its length (`setLength`), a spring with `setSpring(hertz, dampingRatio)`. `RevoluteJoint`: `getAngle()` of `B` from `A` in degrees, `setLimits(lower, upper)` within `[-180, 180]`, `setMotor(degreesPerSecond, maxTorque)` (N·m), `clearLimits()`, `clearMotor()`. The two bodies of a joint do not collide, unless `setCollideConnected(true)`. `system.removeJoint(joint)` ends one; removing a body removes its joints at the flush, told to `system.addJointListener((joint, objectId) -> ...)`

## Let characters of the kinematic collision stand on, ride and push rigid bodies, and let bodies land on and ride solid and platform objects: crates a hero pushes, a pillar that topples under it, a moving platform carrying both (rigid bodies)

- Module: `dynamics`, `traits`
- Types: `DynamicsSystem`, `CollisionSystem`, `SolidBodies`, `DynamicsSettings`, `RigidBody`, `Collidable`, `CollisionRole`
- Example: `PushCratesExample`
- Since: 11.0.0

Add both systems to one world, the `DynamicsSystem` (slot 3500) and the `CollisionSystem` (4000), then `dynamics.attach(collision)` once. The `SOLID` and `PLATFORM` objects of the collision then carry and stop the bodies, and the bodies are solid objects for the movers, at their real shapes: the movers stand on them, are carried, stopped and crushed by them, the `SolidContactListener`s receiving the body's ID. A mover of role `NONE`, not swept, walking into a dynamic body pushes it with at most `getSettings().setPushForce(newtons)` (500 N). The movers have no weight: they do not press on the bodies. An object is a body or a mover, never both: `RigidBody` with `Collidable` and `Movable` makes the flush throw `IllegalStateException`

## Give an object a round collision shape and find the nearest object a ray meets (a line of sight, a laser, an aim) with the standard traits

- Module: `traits`, `physics`
- Types: `Collidable`, `CollisionSystem`, `RayHit`, `BroadPhase`
- Example: `RayCastExample`
- Since: 11.0.0

`collidable.setRadius(r)` makes a circle (width and height `2r`, its bounding box against the tiles; `setSize` makes a box again; `radius` in a definition file instead of `width` and `height`); the pairs with a circle are kept by the exact test of the shapes; after a step, `collision.castRay(x, y, dx, dy, mask, hit)` returns the ID of the nearest object of that step whose layer is in the mask, never a trigger, the lower ID on a tie, or `World.NO_OBJECT`, and fills the `RayHit`; it walks the cells of the broad phase along the ray (`BroadPhase.query`), no allocation once warm

## Make a fast object, such as a shot, stop at a thin wall and hit what it crosses between two steps with the standard traits

- Module: `traits`, `physics`
- Types: `Collidable`, `CollisionSystem`
- Example: `BulletExample`
- Since: 11.0.0

`collidable.setSwept(true)` (`swept` in a definition file): the tile push-out moves the object along its path from its previous position and stops it at the first solid tile or platform met from above (at most one contact per axis, the rest of the move slid on the other axis), and a pair with it is kept if it crossed the other object during the step (an enter, then an exit at the next step); the others keep the bound of half of the smallest box per step

## Make lifts, moving planks and doors that block, carry and push the characters with the standard traits

- Module: `traits`, `physics`
- Types: `Collidable`, `CollisionRole`, `CollisionSystem`, `SolidContactListener`, `MoverSide`
- Example: `MovingPlatformExample`
- Since: 11.0.0

`collidable.setRole(CollisionRole.SOLID)` (a wall, a door, a lift) or `CollisionRole.PLATFORM` (a one-way plank; `role` in a definition file, `"solid"` or `"platform"`) on an object the game moves itself (its `Movable`, or its position set before slot 4000), in a world with a `CollisionSystem`: the movers (non-trigger objects of role `NONE` with a `Movable`) standing on it are carried, those in its way pushed, and it stops them like a tile, by their layers and masks; `collision.addSolidContactListener(new SolidContactListener() { ... })` receives `onSolidContact(object, solid, side)` and `onCrushed(object, solid)`; a rider keeps its own velocity

## Make crates the characters push and stand on with the standard traits

- Module: `traits`, `physics`
- Types: `Collidable`, `CollisionRole`, `CollisionSystem`, `SolidContactListener`, `MoverSide`
- Example: `CrateExample`
- Since: 11.0.0

`collidable.setRole(CollisionRole.PUSHABLE)` (`"pushable"` in a definition file) on an object with a `Movable`, in a world with a `CollisionSystem`: a mover of role `NONE` walking into it pushes it on X until a tile, a solid object, another pushable or another mover of role `NONE` stops it (no chain), stands on it and bumps under it; it falls, rides the solid and platform objects and is crushed like any mover; the contacts go to the `SolidContactListener`s, the pushable as the `solid`

## Tell a stomp from a hit: the side from which an object met another one

- Module: `traits`
- Types: `ContactSide`, `CollisionListener`
- Example: `StompExample`
- Since: 11.0.0

`ContactSide.of(transformableA, collidableA, transformableB, collidableB, tolerance)` from a `CollisionListener.onEnter` or a system reading the pairs: `ABOVE` when the bottom of A was at or over the top of B at the previous step (less the tolerance, in meters), `BELOW`, `LEFT`, `RIGHT` likewise, `INSIDE` when the boxes already overlapped; above and below first, so a corner is a landing; offsets included; no state, no allocation
