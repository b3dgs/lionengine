# Ecs and traits

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Create objects and attach behaviors

- Module: `ecs` / `traits`
- Types: `World`, `TraitStorage`, `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`
- Example: `PipelineExample`
- Since: 11.0.0

Single ECS model (ADR-0021): `world.create()` returns the ID, each storage of `world.register(Type.TYPE)` gives a trait with `add(id)`, applied at the flush; the standard traits get their behaviors from their systems, see the rows below; game-defined traits: `TraitExample`, `PatrolExample`

## Create and remove objects by ID, and check that an ID still names an object

- Module: `ecs`
- Types: `World`, `WorldConfig`
- Example: `ObjectLifecycleExample`
- Since: 11.0.0

`new World()` holds 1,024 objects (`new World(new WorldConfig(n, WorldConfig.DEFAULT_TRAIT_CAPACITY))` for another size, `reserve(n)` to grow ahead); `create()` returns a positive `long` ID at once, but the object is pending until `flush()`: `isAlive(id)` is `false` until then; `remove(id)` applies at the flush too, on a pending or alive object, twice is harmless; after it the ID is stale: `isAlive` stays `false` even when the index is reused (new generation), and `remove` refuses it (`IllegalArgumentException`, also for `World.NO_OBJECT`, `0`); `isAlive` never throws, use it for any kept ID; `isPending(id)` is `true` from `create()` to the flush that ends the creation (also when the removal was recorded before it), `false` for an alive, stale or never-valid ID, never throws: with `isAlive` it tells a waiting object from one that is gone; in the game loop the world flushes once per step, after the systems (batch 4), call `flush()` yourself in setup and tests; `getObjectCount()` counts alive objects; creating beyond the capacity doubles it at the flush, never shrinks; no allocation once sized for the busiest step; runtime thread only (REQ-ECS-001, REQ-ECS-002, REQ-ECS-011, ADR-0074, ADR-0299)

## Define a game trait, and add, replace and remove traits of objects at runtime

- Module: `ecs`
- Types: `TraitType`, `TraitStorage`, `World`, `WorldConfig`
- Example: `TraitExample`, `BombDropSystem`
- Since: 11.0.0

A trait is a plain data class; implement `TraitType<T>` once (`create()` a new instance, `reset(t)` back to that state), usually as a constant, and call `world.register(type)` once per world: it returns the `TraitStorage<T>` to keep in a field for every access, with `getTypeId()` (0, then consecutive); registering the same type twice in a world is an `IllegalArgumentException`; `storage.add(id)` returns the instance at once to fill, but attaches it at `flush()`, on an alive or pending object; adding over an existing trait replaces it at the flush (the last addition wins); `storage.remove(id)` also applies at the flush, an addition then a removal in one step both apply; removing the object removes all its traits; `has(id)` and `get(id)` read the state of the last flush and need an alive object (`IllegalStateException` when pending, `IllegalArgumentException` when stale; `get` without the trait is an `IllegalStateException`, check `has`); trait data may change at any time; never keep a trait after its removal, the instance is reset and reused; `storage.getStaged(id)` gives the trait added to an object since the last flush, `null` if none, to place an object created from a definition in the step that creates it (`BombDropSystem`); `world.getStorage(type)` gives the storage of a registered type again, `world.isRegistered(type)` tells (ADR-0463); 256 traits per type by default (`new WorldConfig(objects, traits)`, `world.register(type, capacity)` for one type, `storage.reserve(n)`), doubling at the flush, never shrinking; no allocation once sized for the busiest step; runtime thread only (REQ-ECS-003, REQ-ECS-004, REQ-ECS-006, REQ-ECS-012, ADR-0075)

## Query the objects having given traits, and process them each step

- Module: `ecs`
- Types: `Query`, `World`, `TraitStorage`
- Example: `QueryExample`
- Since: 11.0.0

After registering the trait types, create each query once, at initialization: `world.createQuery(a, b)` lists the objects having traits `a` and `b` (the `TraitStorage` handles of `register`), `world.createQuery(new TraitStorage<?>[] {a}, new TraitStorage<?>[] {frozen})` those having `a` and not `frozen`; an empty include set, `null`, a storage of another world or a type in both sets is an `IllegalArgumentException`; iterate with `for (int i = 0; i < query.getCount(); i++) { long id = query.getId(i); ... }`, no allocation (a system reads the traits by position instead, next rows: `TraitReader`); removing objects or adding and removing traits inside the loop is fine: it applies at `flush()`, which then updates every query (never call `flush()` inside the loop); a query created after objects exist starts from the last flush; the order is deterministic but not creation order, do not depend on it: `query.copySortedIds(buffer)` copies the IDs in ascending order into your `long[]` (at least `getCount()` long, otherwise `IllegalArgumentException`) and returns the count; a replaced trait keeps its object in place; queries live as long as the world (12 bytes per object of capacity each); runtime thread only (REQ-ECS-005, REQ-ECS-006, REQ-ECS-012, REQ-ECS-013, ADR-0076)

## Run systems in order and listen to object and trait changes

- Module: `ecs`
- Types: `GameSystem`, `SlottedSystem`, `World`, `ObjectListener`, `TraitListener`
- Example: `SystemExample`
- Since: 11.0.0

Implement `GameSystem.update(double stepSeconds)` (a lambda works), create its queries once in its constructor, then `world.addSystem(system, slot)`, or `world.addSystem(system)` for a `SlottedSystem`, which gives its own slot, as every standard system does (ADR-0463): lower slots run first, equal slots in registration order; standard slots `JumpSystem` 1000, `GravitySystem` 2000, `MovementSystem` 3000, `CollisionSystem` 4000, `LifetimeSystem` 5000, put input below 1000, velocity decisions between 1000 and 2000, collision reactions between 4000 and 5000, bookkeeping after 5000; each step call `world.update(stepSeconds)` once with the constant loop step (positive and finite, otherwise `IllegalArgumentException`): it runs the enabled systems, then flushes once, so what a system creates or removes is visible from the next step, never call `flush()` or `update` from a system; `world.setSystemEnabled(system, false)` skips it from the next step; `removeSystem` outside `update`. Listen with `world.addObjectListener(listener)` (`onCreated`, `onDestroyed`) and `world.addTraitListener(listener)` (`onTraitAdded`, `onTraitRemoved` with the type ID of `TraitStorage.getTypeId()`), override only the methods you need; called during the flush, in registration order, once per effective change (a replacement is removed then added; an object removal reports its traits by ascending type ID, then its destruction, the ID already stale); a listener may read traits and change their data, never create, remove, add or remove traits (`IllegalStateException`): buffer the ID and let a system act next step; an exception of a system or listener propagates and the world is unusable afterwards; no allocation per step; runtime thread only (REQ-ECS-006, REQ-ECS-007, REQ-ECS-008, REQ-ECS-012, REQ-ECS-013, ADR-0077)

## Draw reproducible random numbers in the simulation

- Module: `ecs`
- Types: `World`, `WorldConfig`, `RandomSource`
- Example: `RandomSpawnExample`
- Since: 11.0.0

Give the seed in `new WorldConfig(objectCapacity, traitCapacity, randomSeed)` (default `WorldConfig.DEFAULT_RANDOM_SEED`, `0x4C494F4E`); a system keeps `world.getRandomSource()` from its constructor and draws in `update`; never `Math.random` or `java.util.Random`; `world.reseed(seed)` between two updates only, never `RandomSource.reseed` on the world's generator; rendering uses its own generator (REQ-DET-001, REQ-DET-003, ADR-0078)

## Create objects from an object definition file

- Module: `ecs`
- Types: `ObjectDefinition`, `TraitFactoryRegistry`, `TraitFactory`, `TraitInitializer`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

Create a `TraitFactoryRegistry` for the world and `register(id, storage, factory)` each trait type a file may name (ids `namespace:name`, a game uses its own namespace); a `TraitFactory` reads its parameters once from a `Configuration` and returns a `TraitInitializer` that sets the fields of a pooled trait; it declares its parameters in a `Schema` given by `getSchema()` (`null` by default, for a factory not migrated yet) and reads each through its `Parameter`, and the registry gives `getSchema(id)` and `getIds()` to an editor (the suite `TraitSchemaContract` of the `ecs` test JAR checks a registry, ADR-0331). Parse the file with `JsonReader` (the caller opens it through `resources`), `ObjectDefinition.read(root, registry)` once (its `traits` are a map keyed by registry ids, each value read by the factory of its id, ADR-0338), then `create()` returns a pending object ID whose traits appear at the next flush, without allocation. Every typo, unknown id, invalid value or newer version is a `DefinitionException` with file, line, path, id and parameter (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002, ADR-0134)

## Find the parameters, units, ranges and exclusive members of the standard trait ids

- Module: `traits`, `ecs`, `core`
- Types: `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`, `Depth`, `Steerer`, `TraitFactoryRegistry`, `Schema`, `Alternatives`
- Example: `HeroDefinitionExample`
- Since: 11.0.0

The `FACTORY` constant of each standard trait declares its schema (parameter-schemas batch 2, ADR-0331, ADR-0338): register it as before, then `registry.getSchema("lionengine:collidable")` lists its parameters with their type, default, range and unit (meters, seconds, m/s, m/s squared; a fraction has none), and `Schema.getAlternatives(0)` the shape of a `Collidable`, a `box` (`width`, `height`) or a `circle` (`radius`). A value valid before is valid now, with the same refusals; nothing changes in a definition file.

## Position, size and move objects with the standard traits, and interpolate their drawing

- Module: `traits`
- Types: `Transformable`, `Movable`, `TransformCaptureSystem`, `MovementSystem`
- Example: `MovementExample`
- Since: 11.0.0

Register `world.register(Transformable.TYPE)` and `world.register(Movable.TYPE)`, then create the systems, always after the types: `world.addSystem(new TransformCaptureSystem(world))` (runs before every system) and `world.addSystem(new MovementSystem(world))` (slot 3000); a system reads its storages from the world (a required type not registered is an `IllegalStateException`) and knows its slot (ADR-0463); pass a `TraitStorage<?>[]` of excluded types as last argument to skip objects carrying them. Meters, Y up: the position is the object center, the size the full width and height; velocity and maximum speed in m/s, a new `Movable` has no limit (`Double.POSITIVE_INFINITY`), `setMaxSpeed` refuses a negative value; `Movement` clamps the speed (magnitude, direction kept), then adds `velocity * step`. Place or teleport an object with `place(x, y)`, which sets the previous position too; draw at `getX(alpha)`, `getY(alpha)`, never fed back. Set velocities from systems between 1000 and 2000; no allocation per step; runtime thread only (REQ-STD-001, REQ-STD-002, REQ-STD-011, ADR-0080)

## Make objects fall under gravity and expire after a lifetime with the standard traits

- Module: `traits`
- Types: `Gravity`, `GravitySystem`, `Lifetime`, `LifetimeSystem`
- Example: `FallExample`
- Since: 11.0.0

Register `world.register(Gravity.TYPE)` and `world.register(Lifetime.TYPE)` (with `Movable.TYPE` and `Transformable.TYPE` for the motion), then `world.addSystem(new GravitySystem(world))` (slot 2000) and `world.addSystem(new LifetimeSystem(world))` (slot 5000), with the capture and `MovementSystem` of the row above; pass a `TraitStorage<?>[]` of excluded types as last argument to skip objects carrying them. `Gravity`: `setAcceleration` in m/s², vertical only, negative pulls down (Y up); `setTerminalVelocity` in m/s, a magnitude, limits the vertical velocity in the direction of the acceleration only, a velocity already beyond it is kept; a new `Gravity` pulls nowhere and has no limit; only objects with a `Movable` are accelerated. `Lifetime`: `setDuration` in seconds, the remaining time, counted down by the step; at or under `0` the object is removed by the flush of that step (later systems still see it that step), once; a new `Lifetime` never expires (`Double.POSITIVE_INFINITY`); negative or `NaN` limits and durations are refused. No allocation per step; runtime thread only (REQ-STD-003, REQ-STD-006, REQ-STD-011, ADR-0081)

## Detect overlapping objects and trigger zones, with layers and masks, with the standard traits

- Module: `traits`, `physics`
- Types: `Collidable`, `CollisionSystem`, `CollisionListener`, `Box`, `BroadPhase`
- Example: `CollisionExample`
- Since: 11.0.0

Register `world.register(Collidable.TYPE)` with `Transformable.TYPE`, then `world.addSystem(new CollisionSystem(world))` (slot 4000, after `MovementSystem`); pass a `TraitStorage<?>[]` of excluded types as last argument, and a cell size in meters before it to change the default `BroadPhase.DEFAULT_CELL_SIZE` (2 m), one system per world. `Collidable`: `setSize(width, height)` of the box in meters (a new box has size `0`), `setOffset` of its center from the position (default `(0, 0)`); negative or non-finite sizes and non-finite offsets are refused; `setLayer` and `setMask` are `int` bit sets (32 layers), a new one is on `Collidable.DEFAULT_LAYER` (`1`) and collides with `Collidable.ALL_LAYERS` (`-1`); two objects collide only if each mask includes the other's layer; `setTrigger(true)` for a zone (detection is the same, triggers never block). Boxes touching by an edge do not overlap. Implement `CollisionListener` (`onEnter`, `onExit`, `objectA < objectB`) and `collision.addCollisionListener(listener)`: called at the end of the collision step, exits then enters, each in ascending pair order; an object removed while overlapping reports an exit at the next step, its ID stale; a listener may change traits and record structural changes, applied at the flush; read the current pairs with `getPairCount`, `getObjectA`, `getObjectB`. The pairs move nothing: only tiles and the roles of the `Collidable`s stop a mover (next rows); react between 4000 and 5000. Keep the displacement per step under half the smallest box (no swept detection). `Box` and `BroadPhase` (`clear`, `add`, `findPairs`) work on plain boxes without a world. No allocation per step; runtime thread only (REQ-PHYS-001, REQ-STD-005, REQ-STD-010, REQ-STD-011, ADR-0082)

## Stand on and bump into solid tiles, and know when an object is grounded, with the standard traits

- Module: `traits`, `physics`
- Types: `CollisionSystem`, `Jumpable`, `TileShapes`, `ShapeQuery`, `Box`
- Example: `LandingExample`
- Since: 11.0.0

Register `world.register(Jumpable.TYPE)` with `Transformable.TYPE`, `Movable.TYPE` and `Collidable.TYPE`, then create `new CollisionSystem(world)` (or `(world, cellSize, excluded)`), `collision.setTiles(tiles)` and `world.addSystem(collision)`; `setTiles` again replaces the ground for a new level (`null` for none); it refuses tiles with an `IllegalStateException` when the world has no `Movable`. A tile map is given whole, `setTiles(map)`: it is a `TileShapes`, its solid shapes, platforms, slopes and sided cells at once (ADR-0463). For shapes that are no map, `tiles` is any `ShapeQuery` (`int query(Box area, Box[] results)`: write the solid boxes overlapping `area` into `results`, return their count even beyond the buffer, allocate nothing). Each step, first, every non-trigger object with `Transformable`, `Collidable` and `Movable` is pushed out of the solid boxes, X at its previous Y then Y, against its displacement since the step start, its box left exactly touching; a velocity pointing into the box is set to `0`; `Jumpable.isGrounded()` is `true` if and only if the step pushed it up out of a floor (a gravity keeps a resting object grounded; one resting without displacement is not); then the object detection runs. Triggers and objects without `Movable` are never pushed; no tile layer, no tile event. Keep the displacement per step under half of the smallest box, the object's and the tile's (a terminal velocity or `maxSpeed`). `Jumpable` also holds `impulse`, `coyoteTime`, `jumpBuffer` (0.1 s), `cutFactor` (0.5) and `variableHeight` for `JumpSystem` (next row); a game system between 1000 and 2000 may set velocities from `grounded`. No allocation per step; runtime thread only (REQ-STD-004, REQ-STD-010, REQ-STD-011, REQ-MAP-008, ADR-0083)

## Find the members of an object definition file and describe them to a tool

- Module: `ecs`, `core`
- Types: `ObjectDefinition`, `Schema`, `Parameter<T>`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

Added by editor-command-line batch 2 (REQ-EDIT-010, REQ-EDIT-002, ADR-0341 decision 7): `getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it); the files read and their errors do not change. The `editor` registers it for `schema`, which writes `<format>.schema.json`: the `traits` map is a registered object, so each trait id of the registry adds its own schema to the definitions of the file.

## Give a living object the trait of a definition read again, between two steps

- Module: `ecs`
- Types: `ObjectDefinition`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

Added by in-game-editor batch 3 (REQ-EDIT-004, ADR-0335 decision 2): read the changed file again with `ObjectDefinition.read` and call `definition.replaceTrait(objectId, registryId)` for each registry id whose parameters changed, on an alive object; at the next flush the object has a new trait of that type initialized from the new values as at creation, in place of the old one (reset and pooled), its other traits the same instances and its ID unchanged; the `TraitListener` gets `onTraitRemoved` then `onTraitAdded` (`onTraitAdded` alone if the object lacked the trait). `IllegalArgumentException` for a registry id the definition does not hold or a stale ID, `IllegalStateException` for a pending object or a call during a flush; no allocation.

## Give a second world the trait ids of a registry, to create an object apart from the game's world

- Module: `ecs`
- Types: `TraitFactoryRegistry`, `ObjectDefinition`, `World`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

Added by object-editors batch 1 (REQ-EDIT-012, ADR-0372): `registry.copy(otherWorld)` registers each trait type of the registry in `otherWorld` and returns a registry with the same ids, schemas and factories (the factories are shared, not copied); read a definition over the copy and `create()` it: the object lives in `otherWorld` only, the first registry, its world and its objects are unchanged; the other world must hold none of the types yet (`IllegalArgumentException`, nothing registered), and later registrations of the first registry are not followed. Compiled example: the object preview of the editor copies the registry of the editor into its own world (`ObjectPreview`, `ObjectPreviewExample`, ADR-0373)

## Get the storage a trait factory registry fills for a trait type, for example in the world of a copy

- Module: `ecs`
- Types: `TraitFactoryRegistry`, `TraitStorage`, `TraitType`
- Example: `ObjectPreviewExample`
- Since: 11.0.0

Added by object-editors batch 5 (REQ-EDIT-012, ADR-0373): `registry.getStorage(Collidable.TYPE)` returns the storage the registry fills for that type (the one of its first id of that type), `null` when no id of the registry has it; on a copy (`registry.copy(otherWorld)`) it is the storage of `otherWorld`, which the copy registered; a `null` type is an `IllegalArgumentException`; no allocation

## Read an object definition file with the values of a placed object over its own, each wrong value reported at its place in its own document

- Module: `ecs`, `core`
- Types: `ObjectDefinition`, `JsonObject`
- Example: `ObjectDefinitionExample`
- Since: 11.0.0

Added by level-format batch 2 (REQ-EDIT-008, ADR-0379): `ObjectDefinition.read(root, registry, values)`, `values` a `JsonObject` keyed by the trait registry ids of the file (the `values` of an object of a level, `{"game:health": {"points": 5}}`), each value the parameters that differ from the file; they are merged over the parameters of the trait member by member, at any depth (`JsonObject.merge(base, over)`: an object over an object merged, any other value, an array included, replacing; `JsonObject.with(key, value)` gives an object a member of another document), the other parameters as the file gives them or at their defaults, and the factory reads the merged parameters once through its schema; nothing created until `create()`, the file and the values unchanged, empty values the definition of the file alone. A trait the file does not name is refused (`DefinitionException` at its value, naming the id); a value of the wrong type, out of range or no factory reads is located at its line and path in the level, a value of the file in the file. Compiled example: `ObjectDefinitionExample.readPlaced`
