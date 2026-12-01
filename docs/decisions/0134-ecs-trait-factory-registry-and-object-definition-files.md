# ADR-0134 — ECS batch 7: the trait factory registry and object definition files

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: project owner (answers of 2026-12-01 to the question round of the batch: a registry instance per world created by the game, a factory reading its parameters once into an initializer of the pooled instances, `DefinitionException` for every file error, a definition read once whose `create()` returns the pending object ID); agent, under the delegation of the batch, for the details listed as such
- Related requirements: `REQ-RT-007`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-DEF-003`, `REQ-RT-006`, `REQ-ECS-011`, `REQ-ECS-012`, `REQ-DOC-001`, `REQ-DOC-002`
- Open questions resolved: none (`OQ-178` was resolved by ADR-0117)
- Supersedes / superseded by: none; implements [ADR-0117](0117-multicast-lock-holder-definition-file-batches-audio-background-pause-and-android-benchmark-device.md) decision 2 for `ecs`, over the registry, typed configuration and object definition file of [ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md) decision 1 and the explicit registry of [ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md) (all unchanged)

## Context

ADR-0032 fixed the object definition file (`"format": "lionengine.object"`, `"version": 1`, `traits` mapping trait registry ids to parameter objects, one create and one add per trait at the next flush) and put the registry, the typed configuration and the strict JSON reader in `core`, where `Registry<T>`, `RegistryFactory<T>`, `Configuration`, `JsonReader` and `DefinitionException` exist since the core foundation. ADR-0117 decision 2 gave `ecs` batch 7 the trait factory registry per world and the object factory, and left the standard factories to `standard-traits` batch 8, so that `ecs` keeps depending on `core` only. The signatures were left to the batch. Traits are pooled: `TraitStorage.add(id)` hands out an instance in its reset state, to be filled before the flush (ADR-0075), so a factory of the `core` kind, returning a new instance, does not fit.

## Decision

1. **Registry (owner answer).** `TraitFactoryRegistry`, a public final class of `ecs`, created by the game for one world: `new TraitFactoryRegistry(world)`, then `register(String id, TraitStorage<T> storage, TraitFactory<T> factory)` per trait type a file may name, at startup. An explicit instance, never owned by the world: `World` is unchanged; several registries may serve one world (a mod with its own ids), registries of different worlds are independent. A `null` world, storage or factory, and a storage of another world, are an `IllegalArgumentException`.
2. **Factory (owner answer).** Two callbacks. `TraitFactory<T>`: `TraitInitializer<T> read(Configuration parameters)`, called once when a definition is read, with the parameter object of its trait; it reads every parameter by name and type with the defaults of its trait, checks their ranges with `Configuration.createError`, and returns an initializer holding the values. `TraitInitializer<T>`: `void initialize(T trait)`, called on the pooled instance `TraitStorage.add` handed out, at each object creation; it only writes fields, allocates nothing and keeps no reference. A factory returning `null` is an `IllegalStateException`.
3. **Errors (owner answer).** Every error of a file or an id is the `DefinitionException` of `core`, with the source, line, column and JSON path, and the registry id and parameter when a trait is at fault: an invalid id (registration or file), a duplicate registration in one registry, an unknown id, a missing, mistyped or invalid parameter, a parameter not read (`"comment"` excepted), an unknown format, a version out of `[1, 1]`, a missing or mistyped `traits`, a root member not read, and a trait type named twice. Programming errors stay `IllegalArgumentException`; creating during a flush or after a failure stays the `IllegalStateException` of the world.
4. **Definition (owner answer).** `ObjectDefinition`, a public final class: `read(JsonValue root, TraitFactoryRegistry registry)` reads a file once, through the strict reader of `core` (the caller opens the file through `resources` and parses it, as `Bindings` of `input-api`); `create()` records one create and one add per trait, in file order, each instance initialized, and returns the pending object ID (`long`), valid at once for more commands; `getTraitCount()`. Constants `FORMAT` (`lionengine.object`), `VERSION` (`1`) and `TRAITS` (`traits`). The file layout is the one of ADR-0032: `traits` required, possibly empty (an object without trait), `"comment"` allowed at the root and in each parameter object.
5. **Over the `core` registry (agent).** `TraitFactoryRegistry` wraps a `Registry` of `core`, its entries pairing the storage with the initializer: the id rules of `REQ-DEF-003`, the duplicate and unknown checks, the binding of the configuration to the id and the check of the unread parameters are those of `core`, unchanged. `core` is not changed.
6. **Shared storages and repeated types (agent).** Two ids may share a storage, for two parameter sets of one trait type (a "tough" health), each with its own factory. A file names a trait type once: a second id of the same storage in one file is refused at that id, the message naming the first one, since the second addition would silently replace the first at the flush.
7. **Order and events (agent).** The definition keeps the traits in file order; `create()` records the create then the adds in that order, so the flush fires the created event then one trait added event per trait in file order (ADR-0077). Reading changes nothing in the world. A definition keeps the entries it read: a factory registered later changes no definition already read. Each call of `create()` behaves as `World.create()` then `TraitStorage.add` per trait: if one fails (too many objects or commands, a listener calling it, a failed world), the commands recorded before stay recorded, as with the direct calls.
8. **Thread and allocation (agent).** The registry and the definitions are used on the runtime thread with their world (ADR-0018). Reading allocates (the JSON values, the configuration, the entries, the initializers); `create()` allocates nothing while the capacities fit (`REQ-RT-006`), measured by the contract suite over 1,000 objects replaced per round from a read definition.
9. **Contract suite (agent).** `TraitFactoryContract<T>`, public and abstract in the `ecs` test JAR (ADR-0045), bound by every trait factory: the trait type, the id, a factory, a parameter object setting every parameter with the check of the trait it gives, one with the required parameters only with the check of the defaults, and invalid parameter objects each with the parameter the error must name (`InvalidParameters`). Its tests: every parameter set, the defaults, an unknown parameter refused naming the id and the member, a comment allowed, each invalid parameter refused naming the id and the parameter, reading changing nothing and one definition initializing several pending objects, no allocation when creating. Its static `file(id, parameters)` builds a file of one trait. `ecs` binds it with the test factory of `Health` (`HealthFactoryContractTest`); `standard-traits` batch 8 binds it for each standard factory.
10. **Tests (agent).** `TraitFactoryRegistryTest` (registration, arguments, invalid ids, duplicate, shared storage, independent registries in two worlds and two registries of one world, a factory returning `null`), `ObjectDefinitionTest` (pending until the flush, events in file order, commands on the pending ID, creation from a system and refusal from a listener, an empty trait object, every refusal of decision 3 with its id, parameter and path), `HealthFactoryContractTest`, `ObjectDefinitionExampleTest`; the device test `EcsTest.testObjectDefinition`, its logic checked on the JVM by a temporary copy since the container has no emulator.
11. **Example (agent).** `ObjectDefinitionExample` (`examples.ecs`): bombs from a `lionengine.object` file with the fuse of `TraitExample` (`example:fuse`, `steps` required, from 1) and a spot (`example:spot`, `x` and `y` in meters, 0 by default), three objects created from one definition, then the file with the typo `"setps"` refused.

## Options considered

### Registry (decision 1)

- **A (taken): an instance per world created by the game.** Explicit (ADR-0020), no change to `World`, several registries possible.
- B: owned by the world (`world.getTraitFactories()`). Grows the `World` API; one registry per world only.
- C: an id on the storage (`world.register(type, id, factory)`). Changes an existing public API.

### Factory (decision 2)

- **A (taken): read once into an initializer, initialize per object.** Creating from a loaded definition allocates nothing.
- B: one callback `read(parameters, trait)` per object. Simpler, but each creation re-reads the JSON and allocates a configuration.

### Errors (decision 3)

- **A (taken): `DefinitionException` for every file and id error**, as the `core` registry already does for duplicates.
- B: a duplicate registration as `IllegalArgumentException`, as `World.register` of a type twice. Two exception types for registry errors.

### Definition (decision 4)

- **A (taken): a definition read once, `create()` returning the pending ID.**
- B: one call reading the file and creating the object each time. Parses on every creation.

## Consequences

- Positive consequences: objects are created from data files naming ids, never classes, with every typo or invalid value reported with its file position, id and parameter; creating from a read definition is allocation-free; `ecs` still depends on `core` only.
- Costs / constraints: two small callbacks per trait type instead of one; a game registers its trait factories per world.
- Impact on modules and APIs: `ecs` gains `TraitFactoryRegistry`, `TraitFactory<T>`, `TraitInitializer<T>` and `ObjectDefinition`; no existing signature changes; `core` unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): the contract suite `TraitFactoryContract` in the `ecs` test JAR; `EcsTest.testObjectDefinition` on API 21 (plain arrays, lambdas desugared by D8, no new Java API); `ecs.md`, `standard-traits.md` (batch 8 registers in this registry and binds the suite), `interfaces.md`, `api-index.md`, `traceability.md`, `engine-features.md`, `roadmap.md`.

## Validation

Owner answers of 2026-12-01 for decisions 1 to 4; the rest decided by the agent under the delegation of the batch, reversible by a superseding ADR.
