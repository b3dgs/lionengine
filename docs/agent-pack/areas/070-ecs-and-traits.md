# Ecs and traits

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Create objects and attach behaviors

- Module: `ecs` / `traits`
- Types: `World`, `TraitStorage`, `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`
- Example: `PipelineExample`
- Since: 11.0.0

Single ECS model: `world.create()` returns the ID, each storage of `world.register(Type.TYPE)` gives a trait with `add(id)`, applied at the flush; the standard traits get their behaviors from their systems, see the rows below; game-defined traits: `TraitExample`, `PatrolExample`

## Create and remove objects by ID, and check that an ID still names an object

- Module: `ecs`
- Types: `World`, `WorldConfig`
- Example: `ObjectLifecycleExample`
- Since: 11.0.0

`new World()` holds 1,024 objects and doubles when full (`new World(new WorldConfig(n, WorldConfig.DEFAULT_TRAIT_CAPACITY))`, `reserve(n)`). `create()` returns a positive `long` ID at once, but the object is pending until `flush()`: `isAlive(id)` is `false`, `isPending(id)` `true`. `remove(id)` applies at the flush too; afterwards the ID is stale for good, even when its index is reused, and `remove` refuses it (`IllegalArgumentException`, also for `World.NO_OBJECT`). `isAlive` and `isPending` never throw: use them for any kept ID. The world flushes once per step, after the systems; call `flush()` yourself in setup and tests

## Define a game trait, and add, replace and remove traits of objects at runtime

- Module: `ecs`
- Types: `TraitType`, `TraitStorage`, `World`, `WorldConfig`
- Example: `TraitExample`, `BombDropSystem`
- Since: 11.0.0

A trait is a plain data class. Implement `TraitType<T>` once (`create()` a new instance, `reset(t)` back to that state), usually as a constant, and `world.register(type)` once per world, which returns the `TraitStorage<T>` to keep (`world.getStorage(type)` gives it again). `storage.add(id)` returns the instance at once to fill, attached at the `flush()`; adding over an existing trait replaces it; `storage.remove(id)` applies at the flush too. `has(id)` and `get(id)` read the state of the last flush and need an alive object; `storage.getStaged(id)` gives a trait added since. Trait data may change at any time; never keep a trait after its removal: the instance is reset and reused. 256 traits per type by default, doubling when full (`world.register(type, capacity)`)

## Query the objects having given traits, and process them each step

- Module: `ecs`
- Types: `Query`, `World`, `TraitStorage`
- Example: `QueryExample`
- Since: 11.0.0

Create each query once, after registering the types: `world.createQuery(a, b)` lists the objects having traits `a` and `b`, `world.createQuery(new TraitStorage<?>[] {a}, new TraitStorage<?>[] {frozen})` those having `a` and not `frozen`. `for (int i = 0; i < query.getCount(); i++) { long id = query.getId(i); ... }`; a system reads the traits by position instead (`TraitReader`, row below). Creating, removing and changing traits inside the loop is fine: it applies at the `flush()`, never called inside the loop. The order is deterministic but not the one of creation: `query.copySortedIds(buffer)` gives the IDs in ascending order

## Run systems in order and listen to object and trait changes

- Module: `ecs`
- Types: `GameSystem`, `SlottedSystem`, `World`, `ObjectListener`, `TraitListener`
- Example: `SystemExample`
- Since: 11.0.0

Implement `GameSystem.update(double stepSeconds)`, create its queries in its constructor, then `world.addSystem(system, slot)`, or `world.addSystem(system)` for a `SlottedSystem`: lower slots run first. The standard ones: `JumpSystem` 1000, `GravitySystem` 2000, `MovementSystem` 3000, `CollisionSystem` 4000, `LifetimeSystem` 5000; put input below 1000, velocity decisions between 1000 and 2000, collision reactions between 4000 and 5000. `world.update(stepSeconds)` once per step runs the enabled systems, then flushes: what a system creates or removes is visible from the next step; never call `flush()` or `update` from a system. `world.setSystemEnabled(system, false)`. `world.addObjectListener(listener)` and `world.addTraitListener(listener)` are called during the flush and may not create, remove or add: keep the ID and let a system act. An exception of a system leaves the world unusable

## Draw reproducible random numbers in the simulation

- Module: `ecs`
- Types: `World`, `WorldConfig`, `RandomSource`
- Example: `RandomSpawnExample`
- Since: 11.0.0

Give the seed in `new WorldConfig(objectCapacity, traitCapacity, randomSeed)` (default `WorldConfig.DEFAULT_RANDOM_SEED`, `0x4C494F4E`); a system keeps `world.getRandomSource()` from its constructor and draws in `update`; never `Math.random` or `java.util.Random`; `world.reseed(seed)` between two updates only, never `RandomSource.reseed` on the world's generator; rendering uses its own generator

## Create objects from an object definition file

- Module: `ecs`
- Types: `ObjectDefinition`, `TraitFactoryRegistry`, `TraitFactory`, `TraitInitializer`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

Create a `TraitFactoryRegistry` for the world and `register(id, storage, factory)` each trait type a file may name (ids `namespace:name`, a namespace of the game). A `TraitFactory` declares its parameters in a `Schema` given by `getSchema()`, reads them once from a `Configuration`, and returns a `TraitInitializer` that sets the fields of a pooled trait. Parse the file with `JsonReader`, `ObjectDefinition.read(root, registry)` once, then `create()` returns a pending object whose traits appear at the next flush. A typo, an unknown id or an invalid value is a `DefinitionException` at its place. Test a registry with `TraitSchemaContract` of the `ecs` test JAR

## Find the parameters, units, ranges and exclusive members of the standard trait ids

- Module: `traits`, `ecs`, `core`
- Types: `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`, `Depth`, `Steerer`, `TraitFactoryRegistry`, `Schema`, `Alternatives`
- Example: `HeroDefinitionExample`
- Since: 11.0.0

The `FACTORY` constant of each standard trait declares its schema: register it, then `registry.getSchema("lionengine:collidable")` lists its parameters with their type, default, range and unit (meters, seconds, m/s, m/s squared; a fraction has none), and `Schema.getAlternatives(0)` the shape of a `Collidable`, a `box` (`width`, `height`) or a `circle` (`radius`).

## Position, size and move objects with the standard traits, and interpolate their drawing

- Module: `traits`
- Types: `Transformable`, `Movable`, `TransformCaptureSystem`, `MovementSystem`
- Example: `MovementExample`
- Since: 11.0.0

Register `Transformable.TYPE` and `Movable.TYPE`, then add `new TransformCaptureSystem(world)` (before every system) and `new MovementSystem(world)` (slot 3000), created after the types; a `TraitStorage<?>[]` of excluded types as last argument skips the objects carrying them. Meters, Y up: the position is the object center, the size the full width and height; velocity and `setMaxSpeed` in m/s (no limit by default). Place or teleport with `place(x, y)`, which sets the previous position too; draw at `getX(alpha)`, `getY(alpha)`, never fed back. Set velocities from systems between 1000 and 2000

## Make objects fall under gravity and expire after a lifetime with the standard traits

- Module: `traits`
- Types: `Gravity`, `GravitySystem`, `Lifetime`, `LifetimeSystem`
- Example: `FallExample`
- Since: 11.0.0

Register `Gravity.TYPE` and `Lifetime.TYPE` (with `Movable.TYPE` and `Transformable.TYPE`), then add `new GravitySystem(world)` (slot 2000) and `new LifetimeSystem(world)` (slot 5000) beside the systems of the row above. `Gravity`: `setAcceleration` in m/s², vertical, negative pulls down; `setTerminalVelocity` in m/s, a magnitude, in the direction of the acceleration only; a new one pulls nowhere. `Lifetime`: `setDuration` in seconds, counted down by the step; at `0` the object is removed by the flush of that step; a new one never expires

## Detect overlapping objects and trigger zones, with layers and masks, with the standard traits

- Module: `traits`, `physics`
- Types: `Collidable`, `CollisionSystem`, `CollisionListener`, `Box`, `BroadPhase`
- Example: `CollisionExample`
- Since: 11.0.0

Register `Collidable.TYPE` with `Transformable.TYPE`, then add `new CollisionSystem(world)` (slot 4000; one per world; `(world, cellSize, excluded)` for another cell size than 2 m). `Collidable`: `setSize(width, height)` in meters (`0` at first), `setOffset` of its center from the position; `setLayer` and `setMask`, `int` bit sets: two objects collide only if each mask includes the other's layer (layer `1`, every layer accepted by default); `setTrigger(true)` for a zone. Boxes touching by an edge do not overlap. `collision.addCollisionListener(listener)`: `onEnter`, `onExit` (`objectA < objectB`) at the end of the step, an object removed while overlapping reporting an exit at the next one; or read `getPairCount`, `getObjectA`, `getObjectB` in a system between 4000 and 5000. The pairs move nothing (next rows). Keep the displacement per step under half the smallest box, or `setSwept(true)`

## Stand on and bump into solid tiles, and know when an object is grounded, with the standard traits

- Module: `traits`, `physics`
- Types: `CollisionSystem`, `Jumpable`, `TileShapes`, `ShapeQuery`, `Box`
- Example: `LandingExample`
- Since: 11.0.0

Register `Jumpable.TYPE` with `Transformable`, `Movable` and `Collidable`; `CollisionSystem collision = new CollisionSystem(world)`, `collision.setTiles(map)`, `world.addSystem(collision)`; `setTiles` again for a new level (`null` for none). A tile map gives its solid shapes, platforms, slopes and sided cells at once; for shapes that are no map, give a `ShapeQuery` (`int query(Box area, Box[] results)`: write the solid boxes overlapping `area`, return their count even beyond the buffer, allocate nothing). Each step, every object with a `Movable` that is not a trigger is pushed out of them, X then Y, and its velocity into them set to `0`; `Jumpable.isGrounded()` is `true` only when the step pushed it up out of a floor, so a resting object needs a gravity to stay grounded. Keep the displacement per step under half of the smallest box, of an object or a tile (a terminal velocity or `maxSpeed`)

## Find the members of an object definition file and describe them to a tool

- Module: `ecs`, `core`
- Types: `ObjectDefinition`, `Schema`, `Parameter<T>`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

`getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it). The `editor` registers it for `schema`, which writes `<format>.schema.json`: the `traits` map is a registered object, so each trait id of the registry adds its own schema to the definitions of the file

## Give a living object the trait of a definition read again, between two steps

- Module: `ecs`
- Types: `ObjectDefinition`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

read the changed file again with `ObjectDefinition.read` and call `definition.replaceTrait(objectId, registryId)` for each registry id whose parameters changed, on an alive object; at the next flush the object has a new trait of that type initialized from the new values as at creation, in place of the old one (reset and pooled), its other traits the same instances and its ID unchanged; the `TraitListener` gets `onTraitRemoved` then `onTraitAdded` (`onTraitAdded` alone if the object lacked the trait). `IllegalArgumentException` for a registry id the definition does not hold or a stale ID, `IllegalStateException` for a pending object or a call during a flush; no allocation

## Give a second world the trait ids of a registry, to create an object apart from the game's world

- Module: `ecs`
- Types: `TraitFactoryRegistry`, `ObjectDefinition`, `World`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

`registry.copy(otherWorld)` registers each trait type of the registry in `otherWorld` and returns a registry with the same ids, schemas and factories (the factories are shared, not copied); read a definition over the copy and `create()` it: the object lives in `otherWorld` only, the first registry, its world and its objects are unchanged; the other world must hold none of the types yet (`IllegalArgumentException`, nothing registered), and later registrations of the first registry are not followed. Compiled example: the object preview of the editor copies the registry of the editor into its own world (`ObjectPreview`, `ObjectPreviewExample`)

## Get the storage a trait factory registry fills for a trait type, for example in the world of a copy

- Module: `ecs`
- Types: `TraitFactoryRegistry`, `TraitStorage`, `TraitType`
- Example: `ObjectPreviewExample`
- Since: 11.0.0

`registry.getStorage(Collidable.TYPE)` returns the storage the registry fills for that type (the one of its first id of that type), `null` when no id of the registry has it; on a copy (`registry.copy(otherWorld)`) it is the storage of `otherWorld`, which the copy registered; a `null` type is an `IllegalArgumentException`; no allocation

## Read an object definition file with the values of a placed object over its own, each wrong value reported at its place in its own document

- Module: `ecs`, `core`
- Types: `ObjectDefinition`, `JsonObject`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

`ObjectDefinition.read(root, registry, values)`, `values` a `JsonObject` keyed by the trait ids of the file (the `values` of an object of a level, `{"game:health": {"points": 5}}`), merged over the parameters of the file member by member, an array replaced whole; nothing is created until `create()`. A trait the file does not name is refused, and a wrong value is located where it is written, in the level or in the file. `JsonObject.merge(base, over)` does the merge alone. Example: `ObjectDefinitionExample.readPlaced`
