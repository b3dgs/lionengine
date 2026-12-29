# ECS: dynamic objects, traits, queries and systems

The object model of the engine: a world creates and removes objects by ID, gives them traits (data), lists the objects that have given traits, and runs systems over them at each step.

- State: Available
- Modules: `ecs`
- Requirements: `REQ-ECS-001` to `REQ-ECS-013`, `REQ-WORLD-001`, `REQ-OBJ-001`, `REQ-OBJ-002`, `REQ-DET-001`, `REQ-DET-003`, `REQ-RT-007`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-EDIT-004`, `REQ-EDIT-008`, `REQ-EDIT-012`
- Decision records (the reasons, opened by number): ADR-0011, ADR-0018, ADR-0021, ADR-0030, ADR-0032, ADR-0034, ADR-0074, ADR-0075, ADR-0076, ADR-0077, ADR-0078, ADR-0079, ADR-0117, ADR-0134, ADR-0145, ADR-0157, ADR-0299, ADR-0331, ADR-0335, ADR-0338, ADR-0372, ADR-0373, ADR-0379, ADR-0463, ADR-0587

## What it does

- Creates and removes objects at runtime, and adds, replaces and removes their traits, all applied at one flush per step.
- Extends the model with the traits and the systems of a game; the standard ones are in [`standard-traits.md`](standard-traits.md).
- Lists the objects that have some traits and not others, without allocation.
- Tells listeners what each flush changed.
- Gives reproducible random numbers from a seed.
- Creates objects from a JSON definition file, and applies a changed trait of the file to a living object.

## Rules

### World

- `new World()` uses `WorldConfig.DEFAULT`; `new World(config)` takes `WorldConfig(objectCapacity, traitCapacity, randomSeed)`: 1,024 objects, 256 instances per trait type and the seed `0x4C494F4E` by default, each capacity from `1` to 2<sup>30</sup>, any `long` a valid seed.
- Several worlds coexist and share nothing; none is a singleton. A world knows no rendering, resource, audio, camera or tile map.
- Capacities double at the flush when exceeded and never shrink. `World.reserve(n)`, `TraitStorage.reserve(n)` and `World.register(type, capacity)` size them ahead.

### Objects and IDs

- An ID is a positive packed `long`: generation in the high 32 bits, index in the low 32 bits. Generations go from 1 to 2<sup>31</sup> − 1, so `0` (`World.NO_OBJECT`) is never an object.
- `create()` returns the ID at once. The object is pending until the flush: `isAlive` is `false`, `isPending` is `true`, `has` and `get` throw an `IllegalStateException`, but commands may already be queued with the ID.
- `remove(id)` records the removal of a pending or alive object; twice is applied once. A stale or never-valid ID is an `IllegalArgumentException`.
- `isAlive` and `isPending` never throw and allocate nothing. `isPending` is true from `create()` to the flush that ends the creation, a removal recorded before it included (ADR-0299).
- A removed index takes the next generation and joins the back of a queue: the oldest free index is used first, never before the flush that frees it. An index at the last generation is retired, so no ID repeats.
- Creating beyond the capacity gives pending IDs without allocating the table; the flush grows it. `getObjectCount()` counts the alive objects.

### Traits

- A trait is a data class of the game or of the engine. Its `TraitType<T>` gives `create()`, a new instance in its reset state, and `reset(trait)`, back to that state.
- `World.register(type)` gives the next type ID (`0`, then consecutive) and returns the `TraitStorage<T>` used for every access. A type is registered once per world; the same type may serve several worlds; the number of types is not limited.
- `World.getStorage(type)` returns the storage again, an `IllegalStateException` for a type not registered; `isRegistered(type)` tells (ADR-0463).
- `TraitStorage.add(id)` returns a pooled instance at once, to fill, and attaches it at the flush, on a pending or alive object. Over an existing trait it replaces it: the last addition wins.
- `getStaged(id)` gives the trait added to an object since the last flush, `null` when there is none or when it was removed after.
- `TraitStorage.remove(id)` detaches at the flush. A command on a trait or an object already gone at that point of the flush changes nothing.
- `has(id)` and `get(id)` read the state of the last flush: an `IllegalStateException` for a pending object, an `IllegalArgumentException` for a stale or never-valid ID; `get` without the trait is an `IllegalStateException`.
- A removed or replaced instance is reset and pooled: a reference to it must not be kept. The data of a trait may change at any time.

### Flush

- Structural changes requested during an update, from a query iteration or from an inbox event, are recorded and applied in recorded order at one flush, at the end of the step, after all systems and before rendering. Objects and traits share one log.
- An addition then a removal in one step both apply and both fire their events.
- Removing an object removes its traits by ascending type ID, then the object.
- `flush()` is for the setup, the tests, and between two updates (a snapshot applied by `multiplayer`).

### Queries

- `World.createQuery(include...)` or `createQuery(include[], exclude[])` lists the objects that have every included trait and no excluded one. An empty include set, a `null`, a storage of another world and a type in both sets are an `IllegalArgumentException`. Create a query once: each call makes a new one, kept as long as the world.
- Iterate with `getCount()` and `getId(position)`. The list changes at the flush only, so changes requested inside the loop are safe; `flush()` is never called inside it.
- The flush updates the queries as each trait is attached or detached; a replacement changes no query. A query created when objects exist starts from the last flush.
- The order is the same for the same sequence of operations; it is not the creation order. `copySortedIds(buffer)` copies the IDs in ascending order at the start of the buffer and returns their count; a `null` or too short buffer is an `IllegalArgumentException`, the buffer unchanged.
- `TraitStorage.createReader(query)` checks once that the query is of the same world and includes the type, then `TraitReader.get(position)` gives the trait at a position of the query without checking the object: it is the access of a system. A position outside `[0, getCount())` is refused. A listener may read through it during a flush (ADR-0157).

### Systems

- `World.addSystem(system, slot)`: any `int`, the lowest first, equal slots in registration order, enabled at once. A `SlottedSystem`, as every standard system, gives its own slot: `addSystem(system)`.
- Slots of the standard systems, each the `SLOT` of its class: the captures of the previous state `Integer.MIN_VALUE`, `Jump` 1000, `Gravity` 2000, `Movement` 3000, `Track` 3100, `Hang` 3200, `Dynamics` 3500, `Collision` 4000, `Projectile` 4500, `Lifetime` 5000. Recommended to a game: input below 1000, decisions that set velocities between 1000 and 2000, reactions to collisions between 4000 and 5000, bookkeeping after 5000.
- `World.update(stepSeconds)` applies the requested enabled flags, runs the enabled systems with the constant step, then flushes once: a change is visible from the next step, and the state is stable between two updates. A step that is not positive and finite is an `IllegalArgumentException` and nothing runs.
- `setSystemEnabled` takes effect at the next update, also from a system or a listener.
- `setSystemListener(listener)` tells one `SystemListener` before and after each system that runs, to measure it ([`debug-overlay.md`](debug-overlay.md), "Profiler"); `null` removes it. It changes nothing in the world, and is not told of the flush nor of the end of a system that throws.
- A `null` or already registered system, and an unknown one, are an `IllegalArgumentException`.
- From a system, `flush`, `update`, `reseed`, `addSystem`, `removeSystem` and `setSystemListener` are an `IllegalStateException`.

### Events

- `ObjectListener` (`onCreated`, `onDestroyed`) and `TraitListener` (`onTraitAdded`, `onTraitRemoved`, with the type ID, for every type) are called during the flush, on the runtime thread, in registration order, once per effective change, in flush order.
- A replacement is a removal then an addition. The removal of an object reports its traits by ascending type ID, then its destruction, its ID already stale. `onTraitRemoved` comes while the trait is still readable.
- A listener added or removed during a delivery takes effect from the next event. A `null`, a duplicate and the removal of an absent listener are an `IllegalArgumentException`.
- A listener reads, changes trait data, draws random numbers, adds or removes listeners and enables systems. It must not change the world: `create`, `remove`, an addition or a removal of a trait, `flush`, `update`, `reseed`, `register`, `createQuery`, `reserve`, `addSystem` and `removeSystem` are an `IllegalStateException`. It keeps the ID for a system of the next step.
- An exception of a system or a listener propagates; the world is then failed and refuses every later structural change, flush and update (`REQ-LOOP-010`).

### Random numbers

- Each world owns its generator, `getRandomSource()`: SplitMix64 for the seed, xoshiro256\*\*, the same instance for the life of the world. Two worlds with the same seed and the same operations draw the same numbers.
- `World.reseed(seed)` restarts the sequence, at the setup and between two updates only. `RandomSource.reseed` is not called on the generator of a world.
- Systems, listeners, setup code and inbox events may draw; rendering and presentation effects use generators of their own.

### Objects from a definition file

- The game creates a `TraitFactoryRegistry` for one world and registers each trait type a file may name: `register(id, storage, factory)`, the id as `namespace:name` (`REQ-DEF-003`). Several registries may serve one world. Two ids may share a storage; a file names a trait type once.
- A `TraitFactory<T>` reads its parameters once, when the definition is read, into a `TraitInitializer<T>` that sets the fields of each pooled instance. It declares its parameters in the `Schema` of `getSchema()`, `null` by default for a factory that declares none; the registry gives `getSchema(id)` and `getIds()`.
- `ObjectDefinition.read(root, registry)` changes nothing in the world. The caller opens and parses the file.
- `read(root, registry, values)` merges values of a placed object, keyed by the trait ids of the file, over its parameters, member by member at any depth; an array or another value replaces. A trait the file does not name is refused. Each wrong value is reported in its own document (ADR-0379).
- `create()` records the creation and one addition per trait, and returns the pending ID. The flush fires the created event, then the trait events in file order.
- `replaceTrait(objectId, registryId)` gives an alive object a new instance of one trait of the definition, initialized as at creation, at the next flush; its ID and its other traits stay, and an object without that trait gets it. The new trait keeps nothing of the state of the old one. Nothing is recorded for an id the definition does not hold or a stale ID (`IllegalArgumentException`), nor for a pending object, during a flush or after a failure (`IllegalStateException`).
- `TraitFactoryRegistry.copy(world)` registers the trait types of the registry in another world and returns a registry with the same ids, schemas and factories. The world must hold none of these types, else an `IllegalArgumentException` and nothing registered. `getStorage(type)` gives the storage a registry fills, `null` when none (ADR-0372, ADR-0373).
- Every error of a file is a `DefinitionException` with the source, line, column, JSON path, id and parameter: an invalid, duplicate or unknown id, a missing, mistyped or invalid parameter, a member not read, an unknown format, a newer version, missing `traits`, a trait type named twice. A factory that returns a `null` initializer is an `IllegalStateException`; a `null` argument or a storage of another world an `IllegalArgumentException`.

### Messages

An error names the trait by its class and type ID:

| Refusal | Message |
|---|---|
| `get` without the trait | `Object has no trait Health (type 0): <id>` |
| reader over a query without the type | `Query does not include the trait Health (type 0)` |
| type in both sets of a query | `Query trait both included and excluded: Health (type 0)` |
| type registered twice | `Trait type already registered: Health (type 0)` |
| storage of a type not registered | `Trait type not registered in the world: Health` |

## API

Module `ecs`; signatures: [`lionengine-ecs.txt`](../agent-pack/api/lionengine-ecs.txt).

| Type | Role | Example |
|---|---|---|
| `World`, `WorldConfig` | objects, flush, update | `ObjectLifecycleExample` |
| `TraitType`, `TraitStorage` | trait of a game and its instances | `TraitExample`, `BombDropSystem` |
| `Query`, `TraitReader` | objects having given traits | `QueryExample`, `PatrolSystem` |
| `GameSystem`, `SlottedSystem`, `ObjectListener`, `TraitListener` | order of a step and events | `SystemExample` |
| `RandomSource` of `core` | random numbers | `RandomSpawnExample` |
| `ObjectDefinition`, `TraitFactoryRegistry`, `TraitFactory`, `TraitInitializer` | objects of a file | `ObjectDefinitionExample` |

## Files and formats

`lionengine.object`, version 1: `format`, `version` and `traits`, required and possibly empty, an object that maps each trait registry id to the parameter object of its factory, in the order the traits are added. `comment` is allowed. `ObjectDefinition.getSchema()` describes the root.

## Lifecycle and threads

- The game or its scene creates and owns a world; there is nothing to close. Every call comes from the runtime thread.
- Structural changes happen at the flush only (`REQ-LOOP-003`); rendering reads (`REQ-LOOP-006`).
- Nothing allocates per step once the capacities fit: creation, removal, traits, queries, readers, systems, events, random numbers and objects of a definition.
- A query costs 12 bytes per object index of the capacity.
- `ecs` depends on `core` only; neither `core` nor an `*-api` module depends on it.

## Platforms

Plain Java arrays and lists: no reflection, class scanning, bytecode generation nor `java.awt`, and no order that depends on a hash. The same on the desktop and on Android.

## Editor impact

The editor edits `lionengine.object` files through `ObjectDefinition.getSchema()` and the schemas of a `TraitFactoryRegistry`. Its preview lives in a world of its own over `TraitFactoryRegistry.copy`, and the in-game editor applies a changed trait with `replaceTrait` ([`object-editors.md`](object-editors.md), [`in-game-editor.md`](in-game-editor.md)).

## Tests

- `ObjectTableTest`, `WorldTest`, `WorldConfigTest`, `WorldStorageTest`, `TraitStorageTest`, `TraitStagedTest`, `QueryTest`, `TraitReaderTest`, `WorldEventTest`, `WorldSystemTest`, `SystemListenerTest`, `WorldRandomTest`: the rules above.
- `WorldFlushOrderTest`, `TraitFlushOrderTest`: the regression sets of the flush order, the same over two identical runs.
- `TraitFactoryRegistryTest`, `TraitFactoryRegistryCopyTest`, `TraitFactoryRegistrySchemaTest`, `ObjectDefinitionTest`, `ObjectDefinitionValuesTest`, `ObjectDefinitionReplaceTest`: the definition files.
- The `*AllocationTest` suites: less than 1 KiB allocated over about 1,000 steps of 1,000 objects.
- `TraitFactoryContract` and `TraitSchemaContract`, in the test JAR of `ecs`: bound by the factories and the registries of the other modules, and by those of a game. `StepHarness` and `PoolProbe` are in the same JAR.
- The budget of `REQ-ECS-009`, in the tests of `traits`, on the standard traits and systems: `BenchmarkAllocationTest` and `BenchmarkScalingTest` (every operation count ten times larger from 1,000 to 10,000 objects) in every build; `StepBenchmarkTest`, 1 ms median at 1,000 objects × 4 traits, with `mvn -B -pl lionengine-traits -am verify -Pbenchmark`. Values: [`testing.md`](../testing.md), "Measured budgets".
- On an Android device or emulator: `EcsTest` of `android/verification`.

## Not done

- The step time on the Android reference device: `AndroidStepBenchmarkTest` measures it and the owner runs it there (ADR-0145).
- No system runs on several threads, and a world is not saved to a file: a game saves what it needs.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 140
-->
