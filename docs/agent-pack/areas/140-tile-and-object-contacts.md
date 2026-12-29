# Tile and object contacts

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Know which tile stopped an object and on which side: a block hit from below, a wall, a floor

- Module: `traits`, `physics`
- Types: `CollisionSystem`, `TileContactListener`, `MoverSide`, `Box`
- Example: `BlockHitExample`
- Since: 11.0.0

`collision.addTileContactListener((object, side, shape) -> ...)` on a system with tiles (`setTiles`); called inside the step after the push-out of each object stopped by a solid shape or a one-way platform: the side of the object that touches, `MoverSide.LEFT`, `RIGHT` (X pass), then `FLOOR` or `CEILING` (Y pass), at most one per axis; `shape` is the cell at the bound, the nearest to the object center when several share it, valid during the call only (copy it); `Math.floor(shape.getX())` and `getY()` give the cell of a map at 1 m per tile. A resting object reports nothing; listeners may change traits and record structural changes, as a `CollisionListener`; `removeTileContactListener` stops one; no allocation, runtime thread only (REQ-STD-012, ADR-0136)

## Test circles, cast a ray or sweep a box or a circle against boxes and circles, and find the first tile or shape a ray meets (line of sight, aim, thrown ball)

- Module: `physics`
- Types: `Circle`, `Ray`, `RayHit`, `RayCaster`, `ConvexShape`, `ShapeQuery`, `Box`, `BoxBuffer`
- Example: `LineOfSightExample`
- Since: 11.0.0

`Ray.box`, `Ray.circle`, `Ray.shape` (an `OrientedBox` or a `ConvexPolygon` at its pose, ADR-0476), `Ray.sweepBox` and `Ray.sweepCircle` write the first contact into a reused `RayHit` (fraction of the ray, point, normal out of the shape met; the point of a sweep is the center of the moving shape) and return `false` when there is none; `new RayCaster()` then `caster.cast(query, x, y, dx, dy, hit, shape)` finds the nearest shape of a `ShapeQuery` (the solid tiles of a `TileMap`) and copies it into `shape`; the overlap is strict, so a ray along the seam of two tiles meets neither; to sweep a ball against the tiles near its path, `near.query(walls, path)` of a `BoxBuffer` kept by the game gives their boxes (ADR-0463); no allocation once the caster's buffer fits; the objects of a world: `CollisionSystem.castRay`, the row of `RayCastExample`

## Describe turned boxes and convex polygons, compute their mass and moment of inertia, and find the contact points of any two circles, boxes or polygons (the narrow phase of rigid bodies)

- Module: `physics`
- Types: `OrientedBox`, `ConvexPolygon`, `ConvexShape`, `MassData`, `ContactManifold`, `Circle`
- Example: `BoxStackExample`
- Since: 11.0.0

`new OrientedBox(x, y, halfWidth, halfHeight, angle)` (half extents positive, degrees counter-clockwise from `+X`, kept as given) and `new ConvexPolygon(new double[] {x0, y0, x1, y1, ...})` (3 to 8 local vertices, counter-clockwise, strictly convex, otherwise `IllegalArgumentException`) placed by `setPose(x, y, angle)`, both read through their common type `ConvexShape`; `getVertexX(i)`, `getVertexY(i)` and the bounds `getMinX()` to `getMaxY()` for a broad phase; `massData.compute(shape, density)` (kg/m²) gives `getMass()` (kg), the world center of mass `getCenterX()`, `getCenterY()` and `getInertia()` (kg·m² about it); `manifold.collide(a, b)` for two circles, a circle and a `ConvexShape` (either order) or two `ConvexShape` returns whether they meet and fills `getCount()` (0 to `ContactManifold.MAX_POINTS`, 2), the unit normal from `a` toward `b`, and per point `getPointX(i)`, `getPointY(i)` (the middle of the two surfaces), `getDepth(i)` (touching gives a contact of depth 0) and `getFeature(i)` (an opaque key kept while the same edges touch, for warm starting); no allocation; details in ADR-0224 and ADR-0227 (REQ-PHYS-003)

## Give objects a mass, a rotation, friction and bounce: stacks that rest, balls that bounce, crates that slide down a ramp, on solid tiles (rigid bodies)

- Module: `dynamics`, `physics`, `traits`
- Types: `RigidBody`, `BodyType`, `DynamicsSystem`, `DynamicsSettings`, `OrientedBox`, `ConvexPolygon`, `Circle`, `ShapeQuery`, `TraitFactoryRegistry`
- Example: `BoxStackExample`
- Since: 11.0.0

Register `RigidBody.TYPE` beside `Transformable.TYPE` (the center of mass, meters, Y up), then `world.addSystem(new TransformCaptureSystem(world))` and `world.addSystem(new DynamicsSystem(world))` (slot 3500; `(world, excluded)` and `(world, cellSize, excluded)` too); `body.setShape(circle)` or `body.setShape(box or polygon)` (copied, pose ignored, a polygon recentered on its centroid; a body without a shape is not stepped), `setType(BodyType.STATIC | KINEMATIC | DYNAMIC)` (default `DYNAMIC`, a zero density refused), `setDensity` (kg/m², default 1), `setAngle` (degrees, normalized to `0, 360)` at each step), `setVelocity` (m/s), `setAngularVelocity` (degrees/s), `setDamping`, `setGravityScale`, `setFixedRotation`, `setFriction` (default 0.6, combined as the square root of the product), `setRestitution` (default 0, the larger one), `setLayer` and `setMask` (the rule of `Collidable`); `applyForce`, `applyForceAt`, `applyTorque`, `applyImpulse`, `applyImpulseAt` act at the next step and are cleared; `system.getSettings()` sets the gravity (default `(0, -9.81)`), the iterations (8 and 3), the slop (0.005 m), the correction factor (0.2), the restitution threshold (1 m/s) and the tile friction and restitution; `system.setTiles(map)` holds every dynamic body on the tiles of the map: solid, slopes, one-way platforms, sided cells (`map::query` for the solid ones only, ADR-0591); the same bits on every platform (ADR-0476), no allocation per step once grown; from an object definition file, `registry.register(RigidBody.ID, bodies, RigidBody.FACTORY)` (`lionengine:rigid-body`): `type` (`"static"`, `"kinematic"`, `"dynamic"`), one shape (`radius`, `halfWidth` and `halfHeight`, `vertices`, `outline`, or `parts`), `density`, `friction`, `restitution`, `linearDamping`, `angularDamping`, `gravityScale`, `fixedRotation`, `trigger`, `swept`, `sleeping`, `layer`, `mask`, `angle`, `velocityX`, `velocityY`, `angularVelocity`, all optional with the defaults of `RigidBody` ([ADR-0257); details in ADR-0221 and ADR-0227 (REQ-DYN-001, REQ-DYN-002, REQ-RT-007)

## Give one rigid body several shapes or a concave outline (a hammer, a cup, a cart, a table), and let bodies slide down the slopes and land on the one-way tiles of a map (rigid bodies)

- Module: `physics`, `dynamics`, `tilemap`
- Types: `CompoundShape`, `RigidBody`, `MassData`, `DynamicsSystem`, `TileShapes`
- Example: `SledgeHillExample`
- Since: 11.0.0

`compound.add(circle)` and `compound.add(box or polygon)` keep each shape where it stands in the coordinates of the compound; `compound.addOutline(new double[] {x0, y0, x1, y1, ...})` cuts a concave outline (3 vertices or more, counter-clockwise, not crossing itself, else `IllegalArgumentException`) into convex parts; then `body.setShape(compound)` (copied, pose ignored). The position of the body is the center of mass of the whole: `massData.compute(compound, density)` gives it in the coordinates of the parts, to place the body by its bottom; an overlap of two parts counts twice in the mass. The parts share the friction, the restitution, the layer and the flags of the body, which reports one contact per other body or tile. In a definition file: `outline`, or `parts`, an array of objects with a `radius`, a `halfWidth` and `halfHeight` or `vertices`, and `x`, `y`, `angle`. `system.setTiles(map)` reads every shape of the map: a slope is solid under its surface, a platform holds the bodies that come from above, a sided cell holds them by its solid sides; a body thrown up through a one-way tile lands on it. Not replicated by `DynamicsCodecs.RIGID_BODY` (ADR-0590, ADR-0591, REQ-PHYS-004, REQ-DYN-006, REQ-DYN-007)

## Hear when rigid bodies start and stop touching, make zones that only report what enters them, keep fast bodies from crossing thin walls, and let bodies at rest sleep (rigid bodies)

- Module: `dynamics`
- Types: `RigidContactListener`, `RigidContact`, `RigidBody`, `DynamicsSystem`, `DynamicsSettings`
- Example: `RopeBridgeExample` (a trigger and a contact listener), `PlankCoverExample` (a swept shot)
- Since: 11.0.0

`system.addContactListener(listener)` (several, in registration order; `removeContactListener`; `null`, a duplicate or an unknown one refused): after each step, every `onEnd`, then every `onBegin`, each in ascending contact key, at most one per pair and step; the `RigidContact` given is a view reused for every event, valid during the call: `getObjectA()` (lower ID), `getObjectB()` (higher ID, or `World.NO_OBJECT` for a tile: `isTile()`, `getTileX()`, `getTileY()`), the normal from `A` toward `B`, the middle point, the normal impulse of the step (of its last step for an end, `0` for a trigger), `isTrigger()`; a removed body ends its contacts at the next step with its stale ID. `body.setTrigger(true)`: its contacts are reported, never solved, never wake a body. `body.setSwept(true)` on a dynamic body: it stops at its first hit of a static or kinematic body or a solid tile in a step, however fast (time of impact by conservative advancement), and the next step solves the contact. Sleeping: an island of dynamic bodies still under `0.01 m/s` and `2 degrees/s` for `0.5 s` (`settings.setSleep(time, speed, spin)`, `setSleepEnabled(false)` to keep every body awake) sleeps, its contacts no longer solved; a force, an impulse, a new velocity, an awake body touching it, a moving kinematic body or a contact that ends wakes it; `body.isSleeping()`, `body.setSleeping(true)` to place a settled body asleep; no allocation per step; details in ADR-0233 and ADR-0476 (REQ-DYN-001, REQ-DYN-003)

## Find the nearest rigid body a ray meets (a line of sight behind crates, a laser stopped by a plank), beside the objects of the collision

- Module: `dynamics`, `traits`, `physics`
- Types: `DynamicsSystem`, `CollisionSystem`, `RayHit`, `RigidBody`
- Example: `PlankCoverExample`
- Since: 11.0.0

After a step, `dynamics.castRay(x, y, dx, dy, mask, hit)` returns the ID of the nearest body of the last step whose layer is in the mask, by its real shape at its angle, never a trigger, the lower ID on a tie, or `World.NO_OBJECT` with the hit unchanged; it meets neither the tiles nor the objects without a `RigidBody`: cast the same ray with `collision.castRay` (and a `RayCaster` for the tiles) and keep the lowest `hit.getFraction()`; a body added, reshaped or removed since the step is not met; the time grows with the number of bodies, no allocation once warm (REQ-DYN-001, ADR-0476)

## Join rigid bodies: ropes and springs, hinges that turn with limits and a motor (a swinging lamp, a wheel, a rope bridge), welded bodies (rigid bodies)

- Module: `dynamics`
- Types: `DynamicsSystem`, `Joint`, `DistanceJoint`, `RevoluteJoint`, `WeldJoint`, `JointListener`, `RigidBody`
- Example: `RopeBridgeExample`
- Since: 11.0.0

Once both objects are flushed with a `Transformable` and a `RigidBody`: `system.createDistanceJoint(a, b, ax, ay, bx, by)` (two anchors), `createRevoluteJoint(a, b, x, y)` or `createWeldJoint(a, b, x, y)` (one shared anchor), the anchors in world meters at the current poses, kept in the frame of each body; two distinct objects, finite anchors, a distance above `0` (else `IllegalArgumentException`; a pending object: `IllegalStateException`); acts from the next step and wakes both bodies. `DistanceJoint`: the length at creation (`setLength`), rigid; `setSpring(hertz, dampingRatio)` (`0` Hz rigid again). `RevoluteJoint`: `getAngle()` of `B` from `A` in degrees in `(-180, 180]`, `setLimits(lower, upper)` within `[-180, 180]` and `clearLimits()`, `setMotor(degreesPerSecond, maxTorque)` (N·m) and `clearMotor()`; none by default. `WeldJoint`: keeps the relative position and angle. The two bodies of a joint do not collide (`setCollideConnected(true)` to let them); a joint links and wakes the islands of its dynamic bodies; `system.removeJoint(joint)` ends one; removing a body or its `RigidBody` removes its joints at the flush, reported to `system.addJointListener((joint, objectId) -> ...)` (no structural change in the listener); no allocation per step; details in ADR-0239 (REQ-DYN-004)

## Let characters of the kinematic collision stand on, ride and push rigid bodies, and let bodies land on and ride solid and platform objects: crates a hero pushes, a pillar that topples under it, a moving platform carrying both (rigid bodies)

- Module: `dynamics`, `traits`
- Types: `DynamicsSystem`, `CollisionSystem`, `SolidBodies`, `DynamicsSettings`, `RigidBody`, `Collidable`, `CollisionRole`
- Example: `PushCratesExample`
- Since: 11.0.0

Add both systems to one world, the `DynamicsSystem` (slot 3500) runs before the `CollisionSystem` (4000), then `dynamics.attach(collision)` once (a second call, `null`, or a world without `Collidable` or `Movable` refused). From the next step: the objects whose `Collidable` has the role `SOLID` or `PLATFORM` (not a trigger, a positive size, no `RigidBody`) are kinematic boxes for the bodies, moving from their previous to their current position, a platform one-way; the bodies that are not triggers (and whose object is not a solid, platform or pushable object) are solid objects for the movers at their real shapes (a box or polygon by its outline turned with it, `SolidBodies.getSolidOutline`, a circle by its box; a body blocks a mover only from the side it was on at the start of the step, a mover starting a step inside a body is left free of it, ADR-0307): the movers stand on them, are carried, stopped and crushed by them, the `SolidContactListener`s receiving the body's ID; a mover of role `NONE`, not swept, walking into a dynamic body pushes it at the contact by at most `getSettings().setPushForce(newtons)` (default 500 N) times the step, keeps its speed when the body gives way and is stopped otherwise. An object is a body or a mover: one with `RigidBody`, `Collidable` and `Movable` makes the flush (or `attach`) throw `IllegalStateException`. A game of its own bodies may set `collision.setSolidBodies(SolidBodies)` instead. A limit of the module, accepted by the owner in ADR-0271: movers without weight; details in ADR-0257 (REQ-DYN-005)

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

`ContactSide.of(transformableA, collidableA, transformableB, collidableB, tolerance)` from a `CollisionListener.onEnter` or a system reading the pairs: `ABOVE` when the bottom of A was at or over the top of B at the previous step (less the tolerance, in meters), `BELOW`, `LEFT`, `RIGHT` likewise, `INSIDE` when the boxes already overlapped; above and below first, so a corner is a landing; offsets included; no state, no allocation (REQ-STD-013, ADR-0136)
