# Rigid bodies

Bodies with a mass that turn, slide with friction, bounce, pile up and hang from joints, in an optional module beside the kinematic collision of the characters.

- State: Available
- Modules: `physics` (shapes, mass, manifolds), `dynamics` (optional), `traits`, `multiplayer` (the codec), `examples`; `showcase` (Fox Hop, Windfall Ridge)
- Requirements: `REQ-PHYS-003`, `REQ-PHYS-004`, `REQ-DYN-001` to `REQ-DYN-007`
- Decision records (the reasons, opened by number): ADR-0016, ADR-0082, ADR-0210, ADR-0221, ADR-0224, ADR-0227, ADR-0233, ADR-0239, ADR-0257, ADR-0266, ADR-0271, ADR-0307, ADR-0463, ADR-0476, ADR-0590, ADR-0591, ADR-0621

## What it does

- Steps static, kinematic and dynamic bodies made of a circle, a box, a convex polygon, a concave outline or several shapes.
- Holds them on every tile of a map: solid tiles, slopes, one-way platforms and cells solid on some sides.
- Solves their contacts with friction and bounce, lets still piles sleep, and stops fast bodies at walls.
- Links two bodies by a distance (rigid or a spring), a hinge (limits, motor) or a weld.
- Reports the contacts, and finds the nearest body a ray meets.
- Makes the bodies solid for the characters of the kinematic collision, which stand on them and push them.

## Rules

Meters, seconds, kilograms, degrees, m/s, degrees/s, N, N·s, N·m, kg/m²; Y up.

### Shapes and mass (`physics`)

- `OrientedBox` (a center, half extents, an angle) and `ConvexPolygon` (3 to 8 vertices) are the two `ConvexShape`s, placed by a pose. A polygon whose vertices are not strictly convex and counter-clockwise is refused. Angles are kept as given.
- `CompoundShape` holds several shapes placed by one pose: `add(circle)`, `add(convexShape)`, each given where it stands in the coordinates of the compound, and `addOutline(vertices)`, a concave outline cut into convex parts. An outline has 3 vertices or more, counter-clockwise, and does not cross itself, or it is refused. Adding a part allocates, placing the compound does not.
- `MassData.compute(shape, density)` gives the mass, the center of mass and the moment of inertia of a circle, a box, a polygon or a compound. The parts of a compound may overlap, and an overlap counts twice.
- `ContactManifold` holds the contact of two shapes: a unit normal from the first to the second, and at most 2 points with their depth and a feature key that stays the same while the same features touch. Touching shapes are in contact, at depth `0`.

### The body

`RigidBody` stands beside a `Transformable`, which holds the center of mass. A body without a shape is not stepped.

| Value | Default | Rule |
|---|---|---|
| type | `DYNAMIC` | `STATIC` never moves; `KINEMATIC` moves by its velocity and pushes without being pushed |
| shape | none | copied, its pose ignored; a polygon or a compound is shifted so that its center of mass is the position of the body |
| density | `1` | a dynamic body of density `0` is refused |
| angle | `0` | counter-clockwise from `+X`, normalized to `[0, 360)` at each step |
| velocity, angular velocity | `0` | |
| linear and angular damping | `0` | each step multiplies the velocity by `1 / (1 + step * damping)` |
| gravity scale | `1` | |
| fixed rotation | no | keeps the angle |
| friction | `0.6` | of two bodies: the square root of the product |
| restitution | `0` | of two bodies: the larger one |
| layer, mask | those of `Collidable` | two bodies meet when each mask includes the layer of the other |
| trigger | no | its contacts are reported, never solved; it wakes no body and links no island |
| swept | no | a dynamic body then crosses no static or kinematic body nor tile that holds it in a step |
| sleeping | no | dynamic bodies only |

Forces, torques and impulses, at the center or at a world point, add up until the next step, which applies them and clears them. The trait `Gravity` has no effect on a body.

### The settings

`DynamicsSystem.getSettings()`, read at each step:

| Setting | Default |
|---|---|
| gravity | `(0, -9.81)` m/s² |
| velocity iterations, position iterations | `8`, `3` |
| slop, correction factor | `0.005` m, `0.2` |
| restitution threshold (relative normal speed) | `1` m/s |
| friction and restitution of the tiles | `0.6`, `0` |
| sleep: enabled, time, speed, spin | yes, `0.5` s, `0.01` m/s, `2` degrees/s |
| push force of the movers | `500` N |

### The step

`new DynamicsSystem(world)`, or with a cell size and the traits it excludes. Its slot is `3500`, between `MovementSystem` and `CollisionSystem`. In order:

1. the velocities: gravity, loads, damping;
2. the contacts of the pairs with a dynamic body, by bounding boxes grown by the slop then by manifolds, and those with the tiles of `setTiles(shapes)`, met whatever the layers (below);
3. the sleeping islands with an awake body wake; a sleeping contact costs no iteration;
4. the velocity iterations, joints in creation order, then contacts in ascending ID: sequential impulses on the normal and the friction, warm started from the previous step. The bounce applies above the threshold only;
5. the time of impact of the swept bodies: the body moves to its first hit and keeps its velocity;
6. the positions and angles, then the position iterations: the overlap beyond the slop is corrected without changing the velocities;
7. the sleep;
8. the end, then the begin, of the contacts are reported.

- An island is the dynamic bodies linked by contacts and joints. It falls asleep when all its bodies stayed under the sleep speeds for the sleep time, and touch no moving kinematic body. A body wakes by a load, a change of its velocity or type, an awake body of its island, a contact that begins or ends, or `setSleeping(false)`.
- The same world and inputs give the same bits on every platform (ADR-0476).

### The tiles

`setTiles(map)` gives the whole map. The bodies are held by the solid tiles alone with `setTiles(map::query)`, or with any other `ShapeQuery` that is not a `TileShapes`.

- A solid tile is a static box. A slope is solid under its surface, and met from every side.
- A platform is met from above only: a contact begins when the whole body was above its top at the start of the step, and lasts while the body rests on it. A body that comes from below or from a side, or that starts inside, crosses it.
- A cell solid on some of its sides follows the same rule for each of its solid sides.
- Where two tiles meet, the side of one that the other hides stops nothing, as soon as one of the two is a slope: a body slides over the seams of a hill. A slope that changes its angle still costs speed, as a real corner does.

### Several shapes in one body

- The parts share the density, the friction, the restitution, the layer and the flags of the body.
- Each part is met on its own: a table stands on its two feet, a cup holds a ball.
- The body is one for everything else: one contact per other body or tile, one mass, one sleep.

### Contacts reported

- A `RigidContactListener` receives at most one event per pair and step, inside the step, in ascending ID. The `RigidContact` given is reused: body A has the lower ID, body B is `World.NO_OBJECT` for a tile, then named by its center; the unit normal from A to B, the point, the normal impulse of the step (`0` for a trigger). Between bodies of several shapes the impulse is the sum of those of the parts, the normal and the point those of the strongest.
- The contact of a removed body ends at the next step. Contacts between sleeping bodies neither begin nor end.
- A listener may change trait data and record structural changes; it does not flush the world.

### Rays

`castRay(x, y, dx, dy, mask, hit)` gives the nearest body of the last step the ray meets, by its real shape, else `World.NO_OBJECT` with the hit unchanged: never a trigger, only a layer of the mask, the lower ID on a tie. It meets neither the tiles nor the objects of the collision system: the game casts the same ray with them and keeps the lowest fraction ([`collision.md`](collision.md)).

### Joints

Created by the system between two objects that have a `RigidBody`, from anchors in world meters at their current poses:

- `createDistanceJoint(a, b, ax, ay, bx, by)`: keeps the length between two anchors, pushing as it pulls. `setSpring(frequency, dampingRatio)` makes it a spring (Hz).
- `createRevoluteJoint(a, b, x, y)`: the bodies turn about a point. `setLimits(lower, upper)` in `[-180, 180]`, from an angle of `0` at the creation; `setMotor(speed, maxTorque)`.
- `createWeldJoint(a, b, x, y)`: keeps the relative position and angle.

Two jointed bodies do not collide with each other unless `setCollideConnected(true)`. A joint links their islands. Creating, removing or changing one wakes its bodies. It ends by `removeJoint`, or at the flush that removes the body or its trait of one of them, reported to the `JointListener`s.

### With the kinematic collision

- `attach(collision)`, once, couples the system with a `CollisionSystem` of the same world. The world must hold the types `Collidable` and `Movable`. An object is a rigid body or a mover, never both: `RigidBody`, `Collidable` and `Movable` together are refused at the flush with an `IllegalStateException`.
- For the bodies, the objects of role `SOLID` and `PLATFORM` are kinematic boxes, a platform met from above only.
- For the movers, a body that is not a trigger is a solid object at its real shape, a circle by its box, a body of several shapes as one solid object per shape. It blocks a mover only from the side it was on at the start of the step, and a mover that starts a step inside a body is left free of it (ADR-0307).
- A mover of role `NONE`, not swept, that walks into a dynamic body pushes it at the contact, by an impulse of at most the push force times the step, applied at the start of the next step. It is stopped when the body does not give way. A mover has no weight for the bodies under it.

### In multiplayer

`DynamicsCodecs.RIGID_BODY` replicates a body whatever its shape, its angle interpolated along the shorter arc. The body of a client has the shape, the mass and the inertia of the server, bit for bit, so it may be predicted; a shape changed on the server changes on the clients.

A body that moves is sent whole, its shape included: 107 bytes for a box, 99 for a circle, 92 and 16 per vertex for a polygon, 92 for a compound and 25 per circle, 1 and 16 per vertex for each of its polygons. A body at rest sends nothing.

A codec of a game does the same with `ShapeParts.get(body)`, which gives the values of a polygon or a compound as the body keeps them, and `edit(body)` then `apply(body)`, which set them on another body and return `false` for values that form no shape. `ShapeParts.setCircle(body, radius)` and `setBox(body, halfWidth, halfHeight)` set a circle or a box from its sizes. All of them use the instances of the body again, so that a codec allocates nothing. `setShape` shifts a shape to its center of mass, so a copy made with it differs in the last bits.

## API

Signatures: [`lionengine-physics.txt`](../agent-pack/api/lionengine-physics.txt), [`lionengine-dynamics.txt`](../agent-pack/api/lionengine-dynamics.txt).

| Type | Role | Example |
|---|---|---|
| `RigidBody`, `BodyType` | the trait | `BoxStackExample` |
| `DynamicsSystem`, `DynamicsSettings` | the step and its values | `BoxStackExample` |
| `DistanceJoint`, `RevoluteJoint`, `WeldJoint` (`Joint`), `JointListener` | joints | `RopeBridgeExample` |
| `RigidContactListener`, `RigidContact` | contacts | `RopeBridgeExample` |
| `DynamicsSystem.attach` | with the characters | `PushCratesExample` |
| `DynamicsSystem.castRay` | rays | `PlankCoverExample` |
| `DynamicsSystem.setTiles` | the tiles of a map | `SledgeHillExample` |
| `DynamicsCodecs.RIGID_BODY` (`multiplayer`), `ShapeParts` | bodies over the network, a shape as the body keeps it | `ThrownToolsExample` |
| `CompoundShape` (`physics`), `RigidBody.setShape(CompoundShape)` | several shapes, a concave outline | `SledgeHillExample` |
| `OrientedBox`, `ConvexPolygon`, `ConvexShape`, `MassData`, `ContactManifold` (`physics`) | shapes | `BoxStackExample` |

Fox Hop shows them in a level: a column of crates to knock over, a post that falls across a pit, and a bench of three boards in one body to stand on or to tip over. In the showcase, Windfall Ridge has a chestnut that bounces until it bursts and supply crates under a parachute, both beside its kinematic carts.

## Files and formats

The trait `lionengine:rigid-body` (`RigidBody.FACTORY`) has its members, with their units and limits, in [`parameter-schemas.md`](parameter-schemas.md), "Files and formats". It reads, each with the default of the table above: `type` (`static`, `kinematic`, `dynamic`), one shape (`radius`; `halfWidth` and `halfHeight`; `vertices`, `x0, y0, x1, y1, ...`; `outline`, the same for a concave shape; or `parts`, an array of objects, each with a `radius`, a `halfWidth` and `halfHeight` or `vertices`, and its place `x`, `y`, `angle`), `density`, `friction`, `restitution`, `linearDamping`, `angularDamping`, `gravityScale`, `fixedRotation`, `trigger`, `swept`, `sleeping`, `layer`, `mask`, `angle`, `velocityX`, `velocityY`, `angularVelocity`.

## Lifecycle and threads

- Runtime thread. The bodies are traits of the world. The system owns its joints and its arrays; there is nothing to close.
- A step allocates nothing once its arrays fit the busiest one.
- `dynamics` depends on `core`, `physics`, `ecs` and `traits`; no core module depends on it. A game that replicates bodies depends on `dynamics` itself.

## Platforms

The same bits on the desktop and on Android. No external library.

## Editor impact

The schema of `lionengine:rigid-body` is edited in the object tabs like every trait. A body has no view of its own.

## Tests

- `physics`: `OrientedBoxTest`, `ConvexPolygonTest`, `CompoundShapeTest`, `MassDataTest` and the tests of the manifolds against references.
- `dynamics`: `DynamicsSolverTest` (a stack of ten boxes at rest, a bounce, a ramp), `DynamicsSystemTest`, `DynamicsContactTest`, `DynamicsSleepTest`, `DynamicsSweptTest`, `DynamicsJointTest` and `DynamicsJointLifecycleTest`, `DynamicsCouplingTest`, `DynamicsCoexistenceTest`, `DynamicsRayCastTest`, `DynamicsCompoundTest`, `DynamicsSlopeTest`, `SlopeOutlineTest`, `DynamicsOneWayTest`, `DynamicsDeterminismTest`, `DynamicsAllocationTest`, `RigidBodyTest`, `ShapePartsTest`, `RigidBodyFactoryContractTest`.
- `multiplayer`: `RigidBodyCodecTest`, `RigidBodyReplicationTest` (every shape on a client that knows none, a predicted compound without a correction, no allocation).
- `DynamicsBenchmarkTest` (tag `benchmark`): a pile of 1,000 bodies, reported without a budget.
- One test per example in `examples`.
- On an Android device or emulator: `DynamicsTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- Pushable objects are not bodies.
- A friction, a density or a layer of its own for each shape of a body.
- The replication of a polygon and of a compound.
- A swept body against another dynamic body.
- Soft bodies, cloth, fluids; a rollback of the bodies over a network.
- An editor tool for bodies and joints.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 345
-->
