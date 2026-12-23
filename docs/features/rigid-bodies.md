# Feature: rigid bodies (mass, rotation, friction, bounce, joints)

**Status: VALIDATED** (written on 2026-12-07 on the owner's request to lift the known limitation of kinematic collision, [ADR-0210](../decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) decision 1, and validated the same day by the owner's answers to `OQ-222`: the recommended option of each point, recorded by [ADR-0221](../decisions/0221-rigid-body-dynamics-module.md), ACCEPTED.) The point numbers below are those of `OQ-222`.

- Owner: project owner
- Roadmap phase: after Phase 5, optional (a physics puzzle, a stack that topples, a rope bridge, a vehicle; [`../roadmap.md`](../roadmap.md))
- Affected modules: `physics` (oriented shapes, contact manifolds, mass properties), new optional module `dynamics`, `traits` (a dynamic body seen as a solid object by the kinematic movers), `multiplayer` (the codec of `RigidBody`, late batch), `examples`, `android/` (device test); optional: `showcase`
- Requirements: `REQ-PHYS-003` (R1), `REQ-DYN-001` (R2), `REQ-DYN-002` (R3), `REQ-DYN-003` (R4), `REQ-DYN-004` (R5), `REQ-DYN-005` (R6); kept: `REQ-PHYS-001`, `REQ-PHYS-002`, `REQ-DET-001`, `REQ-DET-002`, `REQ-RT-006`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0001`](../decisions/0001-technical-baseline-and-conventions.md) and [`ADR-0162`](../decisions/0162-android-minimum-api-26.md) (Java and Android baseline), [`ADR-0017`](../decisions/0017-fixed-step-game-loop.md) (fixed step), [`ADR-0013`](../decisions/0013-world-coordinates-and-angles.md), [`ADR-0014`](../decisions/0014-meters-to-pixels-numeric-type-and-rotation.md) and [`ADR-0016`](../decisions/0016-angle-range-and-normalization.md) (Y up, degrees, counter-clockwise from `+X`), [`ADR-0021`](../decisions/0021-scene-world-viewport-and-object-model.md) (`physics` on `core` only), [`ADR-0024`](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) (determinism), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (dependencies), [`ADR-0082`](../decisions/0082-standard-traits-collision-box-broad-phase-collidable-and-events.md) (box, broad phase, layers and masks), [`ADR-0210`](../decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) (kinematic collision, its non-goal amended by ADR-0221); [`ADR-0221`](../decisions/0221-rigid-body-dynamics-module.md) (this feature, ACCEPTED), [`ADR-0224`](../decisions/0224-rigid-bodies-batch-1-shapes-mass-and-manifolds.md) (batch 1: shapes, mass properties and manifolds), [`ADR-0227`](../decisions/0227-rigid-bodies-batch-2-dynamic-bodies-and-solver-details.md) (batch 2: the shared convex shape type, the angle range, the details of the bodies and the solver)
- Open questions involved: `OQ-222` (resolved by ADR-0221), `OQ-223` (the angle range of `RigidBody`, resolved by ADR-0227: `[0, 360)`), `OQ-224` (the batch of the factory `lionengine:rigid-body`, resolved by ADR-0257: built in batch 5), `OQ-241` (the points of batch 5 not asked and its limits, resolved by [ADR-0271](../decisions/0271-owner-answers-on-the-assumptions-of-oq-239-oq-241-and-oq-242.md): the points confirmed, the limits those of the module)

## Objective

Kinematic collision (ADR-0210) stops, carries and pushes objects, but nothing has a mass, turns, slides with friction, bounces or hangs from a joint. This feature adds rigid-body dynamics as an optional module, `dynamics`, for the games that want them: a stack of boxes that topples, a ball that bounces and rolls down a slope, a crate that slides on ice, a rope bridge, a swinging lamp, a vehicle on two wheels. Characters stay kinematic movers (precise platform control), beside the bodies.

## Out of scope

- Soft bodies, cloth, fluids, particles driven by the solver (the particles of `graphics` stay visual only), 3D.
- Concave shapes as one body (a game composes them from convex ones), shapes with several fixtures in one body (a later decision), tile slopes (floor slopes of the kinematic collision only, [`tile-map-extensions.md`](tile-map-extensions.md), ADR-0229; a slope can be a static polygon body). The one-way platforms, the slopes and the sided cells of a tile map are not supported for the rigid bodies: `DynamicsSystem.setTiles` reads the solid shapes only, so a body falls through them; a platform a body must rest on is an object of role `PLATFORM` ([ADR-0476](../decisions/0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 3).
- Rollback network play (a codec of the state is given, not a lockstep).
- Continuous collision between two dynamic bodies; only a fast dynamic body made swept against static and kinematic bodies (batch 3).
- An editor of bodies and joints; bodies are made in code or in definition files.

## Expected behavior

All values below are decided by ADR-0221 (the recommended options of `OQ-222`, point 6 A: as written).

### Module and bodies (points 1 and 2)

- **Module.** `dynamics` (`lionengine-dynamics`), headless, on `core`, `physics`, `ecs` and `traits` only; no core module depends on it.
- **Trait `RigidBody`** (beside `Transformable`, which holds the position of the center of mass and the previous position used for interpolation):
  - type: `STATIC` (never moves, infinite mass), `KINEMATIC` (moved by its velocity set by the game, infinite mass, pushes dynamic bodies), `DYNAMIC` (moved by forces, impulses and contacts); default `DYNAMIC`;
  - shape: a circle (radius), an oriented box (half extents) or a convex polygon of 3 to 8 vertices in counter-clockwise order (refused otherwise), in body coordinates around the center of mass; the shapes are value types of `physics`;
  - density: kg/m² (an area density of a 2D world), default `1.0`; mass and moment of inertia computed from the shape; a dynamic body of zero density is refused;
  - angle: degrees, counter-clockwise from `+X` (ADR-0013, ADR-0014), normalized to `[0, 360)` (ADR-0016) at each step (owner answer to `OQ-223`, [ADR-0227](../decisions/0227-rigid-bodies-batch-2-dynamic-bodies-and-solver-details.md)); radians only inside the module;
  - linear velocity (m/s), angular velocity (degrees/s), linear and angular damping (1/s, default `0`), gravity scale (default `1`), a flag to keep the rotation fixed (a character-like body);
  - friction, default `0.6`, combined as the square root of the product of the two; restitution, default `0`, combined as the maximum of the two;
  - layer and mask with the rule of `Collidable` (each one's mask includes the other one's layer, ADR-0082); a trigger flag (contacts reported, no response);
  - a swept flag (batch 3) and the sleep state.
- **Gravity.** One vector per dynamics system, m/s², default `(0, -9.81)`; the `Gravity` trait of `traits` is not used by rigid bodies.
- **Forces and impulses.** The game applies a force (N) or an impulse (N·s) at the center or at a world point, and a torque; forces are cleared after each step.

### Step and solver (point 3)

- **Slot.** The dynamics system runs at a slot of its own, after `MovementSystem` (3000) and before `CollisionSystem` (4000): `3500`, with the previous positions captured by `TransformCaptureSystem` as for every object.
- **Order of a step**, each sub-step in ascending body ID and contact key:
  1. integrate the velocities (gravity, forces, damping);
  2. broad phase on the bounding boxes (the `BroadPhase` of `physics`), the solid tiles of the `ShapeQuery` as static boxes found by area;
  3. narrow phase: contact manifolds of at most two points for each pair (separating axis and clipping for polygons and boxes, closest points for circles), with a contact key from the two IDs and the features, kept from step to step;
  4. velocity iterations, default `8`: sequential impulses on the normal (clamped at zero accumulated) and the friction (clamped by the friction times the normal impulse), warm started from the impulses of the same contact at the previous step; restitution applied only above a relative normal speed of `1 m/s`;
  5. integrate the positions and angles;
  6. position iterations, default `3`: split position correction of the penetration beyond a slop of `0.005 m`, factor `0.2`, never changing the velocities;
  7. sleeping: a body whose linear speed stays under `0.01 m/s` and angular speed under `2 degrees/s` for `0.5 s`, with all the bodies of its island (bodies linked by contacts and joints), sleeps; a contact with an awake body, a force, an impulse or a change of its velocity wakes it.
- **Determinism.** The same world and inputs give the same bits on every platform (`REQ-DET-001`, [ADR-0476](../decisions/0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 4): the sine and the cosine are those of `Angles` of `core`; no hash order, no clock, no global random source. `REQ-DET-002` still promises nothing for a whole game.
- **Allocation.** None per step once the arrays and the broad phase fit the busiest step (`REQ-RT-006`).

### Rays (ADR-0476)

- `DynamicsSystem.castRay(x, y, dx, dy, mask, hit)` returns the ID of the nearest body the ray meets, by its real shape where the last step left it, or `World.NO_OBJECT`; never a trigger, only a body whose layer is in the mask, the lower ID on a tie. The hit is the one of `Ray` of `physics` ([`collision.md`](collision.md), "Ray casts").
- Neither the tiles nor the objects of an attached collision system are met: the game casts the same ray by `RayCaster` and `CollisionSystem.castRay`, and keeps the lowest fraction (example `PlankCoverExample`).

### Joints (point 4)

- **Distance joint**: two anchor points keep a length (m), rigid, or a spring of a frequency (Hz) and a damping ratio.
- **Revolute joint**: two bodies share an anchor point and turn about it; optional lower and upper angles (degrees) and a motor (a speed in degrees/s and a maximum torque in N·m).
- **Weld joint**: two bodies keep their relative position and angle.
- Solved in the velocity iterations with the contacts, warm started; a joint links two bodies and wakes their island; removing a body removes its joints at the flush, reported to a listener.

### Coexistence with kinematic collision (point 5)

- An object is a rigid body (`RigidBody`) or a mover of the kinematic push-out (`Collidable` with a `Movable`), never both: an object with both traits is refused at the flush.
- For the rigid bodies, the solid tiles are static boxes and the objects of role `SOLID` and `PLATFORM` of `CollisionSystem` are kinematic bodies (a platform one-way by the rule of ADR-0132).
- For the kinematic movers, a dynamic body is a solid object at its real shape at the end of the dynamics step, a box or polygon by its outline turned with it, a circle by its box (they stand on it and are stopped by it, ADR-0210, ADR-0307); a body blocks a mover only from the side it was on at the start of the step, and a mover that starts a step inside a body is left free of it (ADR-0307); a mover of role `NONE` walking into a dynamic body applies to it, at the contact, an impulse bounded by a push force set on the dynamics system (default `500 N`), and is stopped by it when the body does not give way.
- **Contacts.** A contact listener of the module receives the begin and end of the contact of each pair (IDs, the normal, the point and the normal impulse of the step) after the step, at most one event per pair and step, synchronously, without allocation.

## Envisaged APIs / contracts

Indicative names, proposed by the batches under [`../conventions.md`](../conventions.md) and reviewed in their pull requests: in `physics`, `OrientedBox`, `ConvexPolygon`, `MassData` and a `ContactManifold` filled without allocation; in `dynamics`, the trait `RigidBody` (with its factory for definition files, `lionengine:rigid-body`), `BodyType`, `DynamicsSystem`, `DynamicsSettings` (gravity, iterations, slop, sleep times, push force), `RigidContactListener`, `DistanceJoint`, `RevoluteJoint`, `WeldJoint` and a joint storage; in `traits`, the seam through which `CollisionSystem` sees the dynamic bodies as solid objects.

## Batches (order)

Each one a pull request:

1. **Shapes and manifolds** (`REQ-PHYS-003`). In `physics`: oriented box, convex polygon, mass properties, the contact manifolds of every pair of circle, box and polygon. Depends on: none. Read: this page; ADR-0221; `Box`, `Circle` and their tests. Acceptance: manifolds against brute-force references on seeded random shapes; mass properties against closed forms; allocation test. Model Opus, effort `high`.
2. **Dynamic bodies** (`REQ-DYN-001`, `REQ-DYN-002`). Module `dynamics`, `RigidBody`, `DynamicsSystem` with integration, broad and narrow phase, sequential impulses with friction and restitution, warm starting, position correction, the solid tiles as static boxes; example `BoxStackExample` (a stack of ten boxes, a bouncing ball, a ramp). Depends on: batch 1. Acceptance: a ten-box stack at rest after 10 s within `0.01 m` of its initial positions at 30, 60 and 120 steps per second; a ball of restitution `0.5` bouncing to a quarter of its height within 5 %; a box on a ramp of 30° sliding only when the friction is under `tan 30°`; allocation and determinism tests. Model Opus, effort `high`.
3. **Sleeping, triggers, swept bodies and contacts** (`REQ-DYN-001`, `REQ-DYN-003`). Islands and sleeping, triggers, the swept flag against static and kinematic bodies, `RigidContactListener`; a benchmark of 1,000 bodies. Depends on: batch 2. Model Opus, effort `medium`.
4. **Joints** (`REQ-DYN-004`). Distance, revolute (limits, motor) and weld joints; example `RopeBridgeExample`. Depends on: batch 2. Acceptance: a pendulum's period within 2 % of `2π·sqrt(L/g)` for small angles; a revolute motor reaching its speed; a rope bridge holding a box. Model Opus, effort `high`.
5. **Coexistence with kinematic collision** (`REQ-DYN-005`). Tiles, solid and platform objects as bodies; dynamic bodies as solid objects for the movers; the push of a mover; the codec of `RigidBody` in `multiplayer`; the Android device test. Depends on: batches 2 and 3; [`collision.md`](collision.md) batches 4 and 5. Model Opus, effort `high`.
6. **The showcase** (optional): a physics puzzle level or crates that topple in a showcase game. Depends on: batches 2 to 5. Model Sonnet, effort `medium`.

Requirements (all Should, created on 2026-12-07 with these identifiers; their full text is in [`../requirements.md`](../requirements.md)):

- R1, `REQ-PHYS-003`: `physics` provides oriented boxes, convex polygons of 3 to 8 vertices, mass properties and contact manifolds of at most two points for every pair of circle, box and polygon, without allocation.
- R2, `REQ-DYN-001`: the optional module `dynamics` steps static, kinematic and dynamic rigid bodies with mass, inertia, rotation, gravity, damping, forces and impulses, deterministically on one machine and without allocation per step.
- R3, `REQ-DYN-002`: contacts are solved by sequential impulses with Coulomb friction, restitution above a threshold, warm starting and split position correction; a stack of boxes comes to rest.
- R4, `REQ-DYN-003`: bodies sleep by islands; triggers report without response; a swept body does not cross static and kinematic bodies; contacts are reported to listeners.
- R5, `REQ-DYN-004`: distance, revolute (limits, motor) and weld joints.
- R6, `REQ-DYN-005`: rigid bodies coexist with kinematic collision: tiles and solid or platform objects are bodies for them, dynamic bodies are solid objects for the movers, and a mover pushes a dynamic body with a bounded impulse.

## Lifecycle and concurrency

The bodies are traits of the world, created and removed through its structural changes and applied at the flush; the dynamics system owns its arrays, broad phase, contacts and joints, keeps them between steps (warm starting, sleeping) and drops the state of a removed body at the flush. Runtime thread only, as every system (ADR-0021); listeners run inside the step and may only record structural changes.

## Units and Android/DEX compatibility

Meters, seconds, kilograms, degrees in the public API (radians inside), m/s, degrees/s, N, N·s, N·m, kg/m². `double` arithmetic, `Angles` of `core` for the sine and the cosine (ADR-0476) and `Math` functions of API 1 (`sqrt`, `abs`, `min`, `max`, `signum`); no new JDK API is planned; each batch checks its APIs against [`../android-compatibility.md`](../android-compatibility.md) and batch 5 adds the device test (`DynamicsTest`). The module is project code (point 1, A): no external library is added.

## Dependencies

`dynamics` depends on `core`, `physics`, `ecs` and `traits` only; `physics` stays on `core` only (ADR-0021). Forbidden: any frontend, renderer, platform or audio module; the core modules must not depend on `dynamics`.

## Tests

- Unit tests: shapes, mass properties and manifolds against references; the solver scenes (stack, bounce, ramp and friction, pendulum, motor, weld); sleeping and waking; triggers; swept bodies; joints removed with their bodies.
- Contract tests: the `ShapeQuery` suite for the tiles seen as static bodies.
- Integration tests: `CollisionSystem` with `DynamicsSystem` (a character standing on a box that topples, pushing a crate, riding a kinematic platform with bodies on it).
- Platform/performance tests: allocation and determinism tests, a benchmark of 1,000 bodies (budget to measure, ADR-0079), the Android device test.

## State

- Decided on 2026-12-07: the owner's answers to `OQ-222` (the recommended option of each point), ADR-0221 ACCEPTED, `REQ-PHYS-003` and `REQ-DYN-001` to `REQ-DYN-005` created.
- Batch 1 done on 2026-12-07 (`REQ-PHYS-003`): `OrientedBox`, `ConvexPolygon`, `MassData` and `ContactManifold` in `physics`, their details in [ADR-0224](../decisions/0224-rigid-bodies-batch-1-shapes-mass-and-manifolds.md); no example yet (`BoxStackExample` comes with batch 2). Open for batch 2 then: `OQ-223`, the angle range of `RigidBody`.
- Batch 2 done on 2026-12-07 (`REQ-DYN-001`, `REQ-DYN-002`): module `dynamics` with `RigidBody`, `BodyType`, `DynamicsSystem` (slot `3500`) and `DynamicsSettings`, the step and its solver, the solid tiles as static boxes, and `ConvexShape`, the common type of the boxes and polygons of `physics`; example `BoxStackExample`; details in [ADR-0227](../decisions/0227-rigid-bodies-batch-2-dynamic-bodies-and-solver-details.md), which resolves `OQ-223` (`[0, 360)`, the owner's answer) and records the reading of the stack test (a sink of the slop per contact) with the measured values. Opened: `OQ-224`, the batch of the factory `lionengine:rigid-body` (assumed batch 5). Batches 3 and 4 come next.
- Batch 3 done on 2026-12-07 (`REQ-DYN-001`, `REQ-DYN-003`): islands and sleeping (`RigidBody.isSleeping` and `setSleeping`, the sleep settings of `DynamicsSettings`), sensors (`RigidBody.setSensor`), bullets against static and kinematic bodies and tiles (`RigidBody.setBullet`, a time of impact by conservative advancement), `RigidContactListener` and `RigidContact`, and the benchmark of 1,000 bodies, reported without a budget; details and the owner's answers in [ADR-0233](../decisions/0233-rigid-bodies-batch-3-sleeping-sensors-bullets-and-contact-events.md), with the measured values. At 30 steps per second the ten-box stack falls asleep before its last millimeter of settling, so the stack test of batch 2 runs with the sleeping off (ADR-0233).
- Batch 4 done on 2026-12-07 (`REQ-DYN-004`): `DistanceJoint` (rigid, or a spring of a frequency and a damping ratio), `RevoluteJoint` (limits in degrees, a motor of a speed and a maximum torque) and `WeldJoint`, subclasses of `Joint`, created and removed by `DynamicsSystem` from world anchors, solved with the contacts and warm started, their error corrected whole, their two bodies kept from colliding unless allowed, linking the islands; the joints of a removed body removed at the flush and reported to the `JointListener`s; example `RopeBridgeExample` (with a sensor and a `RigidContactListener`); details, the owner's answers and the measured values in [ADR-0239](../decisions/0239-rigid-bodies-batch-4-joints.md) (the reserved `ADR-0234` and the numbers up to `ADR-0238` having been taken meanwhile by other batches; the reserved open question not needed). Batch 5 comes next.
- Batch 5 done on 2026-12-07 (`REQ-DYN-005`): `DynamicsSystem.attach` sets the interface `SolidBodies` of `traits` on a `CollisionSystem` created with the tile storages (`setSolidBodies`); the objects of role `SOLID` and `PLATFORM` are kinematic boxes for the bodies, read each step (a platform one-way); the bodies that are not sensors are solid objects for the movers at their bounding boxes; a mover of role `NONE` pushes a dynamic body at the contact with an impulse bounded by the push force (`DynamicsSettings.setPushForce`, `500 N`) and is stopped when the body does not give way; an object with `RigidBody`, `Collidable` and `Movable` is refused at the flush; the codec `DynamicsCodecs.RIGID_BODY` in `multiplayer` (apart from `StandardCodecs` since ADR-0466) and the factory `RigidBody.FACTORY` (`lionengine:rigid-body`, resolving `OQ-224`); example `PushCratesExample`; the device test `DynamicsTest` of the Android verification application. Details and the measured values in [ADR-0257](../decisions/0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md). The five points the prompt asked to put to the owner were not asked (unattended session): the recommended option of each was taken, and `OQ-241` listed them with the limits of the batch (a body a box for the movers, the movers without weight, the platform tiles and the pushable objects not bodies, polygons not replicated); the owner confirmed the points and accepted the limits as those of the module (ADR-0271, 2026-12-08). Only the optional showcase (batch 6) remains.
- Batch 6 done on 2026-12-08 (`REQ-DYN-005`, `REQ-DOC-001`), the showcase: an optional toppling stretch of Fox Hop (owner's answer), a column of three light crates the fox knocks over and pushes into a pit, and a heavy post leaning at the edge of a new pit, which the fox topples across it and crosses on; the pushable crate of the game stays kinematic (owner's answer). The level places its bodies with objects of type `body` naming definition files read through `RigidBody.FACTORY`; the dynamics of each life runs at `3500` with the gravity of the game and the solid tiles, attached to the collision as in `PushCratesExample`; no engine change and no open question. Details, the owner's answers and the measured values in [ADR-0266](../decisions/0266-rigid-bodies-batch-6-the-toppling-stretch-of-fox-hop.md) (the reserved `ADR-0257` and `OQ-242` having been taken meanwhile). Every batch is done.
- Changed on 2026-12-10 (`REQ-DYN-005`, owner's answer to `OQ-256`, option A): the movers meet the real shapes of the bodies instead of their bounding boxes (`SolidBodies.getSolidOutline`), a body blocks a mover only from the side it was on at the start of the step, and a mover that starts a step inside a body is left free of it; limit (a) of `OQ-241` is lifted and the Fox Hop probe of the column of crates goes from 70 lifts to none. Details and the measured values in [ADR-0307](../decisions/0307-movers-meet-the-real-shapes-of-the-rigid-bodies.md).
- 2026-12-22, review ([ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): `new DynamicsSystem(world)`, `(world, excluded)` or `(world, cellSize, excluded)`, the excluded trait types of `REQ-STD-011` included; `setTiles(shapes)` replaces `setShapeQuery`, the solid shapes only; `attach(collision)` reads its storages from the world, which must have `Collidable` and `Movable`; `RigidBody.ID`. Rays that meet bodies and the other tiles are `OQ-291`, portable trigonometry `OQ-292`, the words `sensor` and `bullet` `OQ-295`.
- 2026-12-23, follow-up of the review ([ADR-0476](../decisions/0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md)): `DynamicsSystem.castRay` and `Ray.shape` (example `PlankCoverExample`); the same bits on every platform (`Angles`), a pile of 1,000 awake bodies 14 % slower for it, 2 % when it sleeps; `setTrigger`, `isTrigger`, `setSwept` and `isSwept` replace `setSensor`, `isSensor`, `setBullet` and `isBullet`, `RigidContact.isTrigger` replaces `isSensor`, and the parameters `trigger` and `swept` replace `sensor` and `bullet` in the definition files (the entries above keep the words of their day); `setDensity` leaves the shape at its place. The one-way platforms, the slopes and the sided cells of a map are written as not supported. Editor impact: the two parameters of `lionengine:rigid-body` are renamed in the schema the editor reads, nothing else. Closes `OQ-291`, `OQ-292` and `OQ-295`.
- 2026-12-23, answer to the open questions of the review ([ADR-0488](../decisions/0488-an-angle-already-in-one-turn-returned-at-once.md)): `Angles` returns at once an angle already in one turn, the same bits: a pile of 1,000 awake bodies costs about 3 % less, no gain is shown when it sleeps. Editor impact: none. Closes `OQ-327`.

## Acceptance criteria

- [x] ADR-0221 accepted, this page `VALIDATED`, the requirements created.
- [x] Requirements covered.
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (the device test `DynamicsTest`; job `android` of the full build of pull request #1412, 2026-12-22).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 345
phase: after 5
modules: `physics`, `dynamics` (optional), `traits`, `multiplayer`, `examples`; optional: `showcase`
requirements: REQ-PHYS-003, REQ-DYN-*
batches: 6
done: 1 (2026-12-07, ADR-0224), 2 (2026-12-07, ADR-0227), 3 (2026-12-07, ADR-0233), 4 (2026-12-07, ADR-0239), 5 (2026-12-07, ADR-0257), 6 (2026-12-08, ADR-0266)
remaining: none
-->
