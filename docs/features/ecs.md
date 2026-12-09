# Feature: ECS dynamic objects, traits, queries and systems

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 3, see `roadmap.md` (needs the Phase 0 build skeleton)
- Flow: B of [`change-process.md`](../change-process.md) (new module `ecs`); ADRs written and accepted
- Affected modules: `ecs`, `core`, `test-support`, `examples`
- Requirements: `REQ-ECS-001` to `REQ-ECS-013`, `REQ-WORLD-001`, `REQ-OBJ-001`, `REQ-OBJ-002`, `REQ-DET-001`, `REQ-DET-003`; `REQ-RT-007`, `REQ-DEF-001`, `REQ-DEF-002` (batch 7)
- Applicable ADRs: [`ADR-0011`](../decisions/0011-ecs-dynamic-objects-traits-and-standard-traits.md), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0021`](../decisions/0021-scene-world-viewport-and-object-model.md), [`ADR-0030`](../decisions/0030-ecs-details-ids-flush-scheduling-collision-and-traits.md), [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md), [`ADR-0034`](../decisions/0034-camera-and-ecs-defaults-noise-clamp-slots-capacities-events-shapes.md), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) and [`ADR-0117`](../decisions/0117-multicast-lock-holder-definition-file-batches-audio-background-pause-and-android-benchmark-device.md) (batch 7)
- Open questions involved: none (`OQ-177`, the Android reference device, and `OQ-178`, the batch of the object definition files, are resolved by ADR-0117)

## Objective

Create and remove objects at runtime by ID, add and remove traits dynamically, process the objects having given traits efficiently (at least 1,000 objects), and let games extend the model with their own traits and systems.

## Out of scope

Standard traits and systems (`features/standard-traits.md`); scenes (lifecycle contract in `runtime`); networking and replication (module `multiplayer`, [`multiplayer.md`](multiplayer.md)); multithreaded systems; serialization of objects; the camera follow adapter (`composition`).

## Expected behavior

- A `World` is created by the game with a configuration (capacities: 1,024 objects and 256 instances per trait type by default; grid cell size for collision; random seed). Several worlds coexist.
- **IDs:** `create` returns a packed `long` (generation high 32 bits, index low 32 bits; generation starts at 1, so `0` is never valid). The object is pending until the flush: `isAlive` returns false, `isPending` true ([ADR-0299](../decisions/0299-world-is-pending-and-a-depth-feed-without-a-world-listener.md)), and accessors fail fast, but commands may already be queued with the ID. `remove` removes the object and all its traits at the flush; the index is recycled with a new generation; a stale ID fails fast in accessors, while `isAlive` never throws. `isPending(id)` tells a pending object, from `create()` to the flush that ends its creation (which makes it alive, or creates and removes it when its removal was recorded before), apart from an alive or a stale one; it never throws and allocates nothing ([ADR-0299](../decisions/0299-world-is-pending-and-a-depth-feed-without-a-world-listener.md)).
- **Traits:** data only; each type registered once with an `int` type ID (duplicate registration fails); instances pooled in dense arrays and reset on removal; add, remove, replace and `has` follow the flush rules; a reference to a removed trait must not be kept.
- **Queries:** include and exclude sets; a cached dense list updated incrementally; iteration allocates nothing; the order is deterministic for the same operation sequence and is not creation order; `copySortedIds(long[])` copies ascending IDs into a caller buffer.
- **Command buffer and flush:** structural changes requested during an update (including from inside a query iteration, and from inbox events) are recorded and applied in recorded order at one flush per step, at the end, after all systems and before rendering; an add followed by a remove both apply and both fire events; explicit `flush` is allowed outside the loop (setup, tests) and between two world updates (snapshot application by `multiplayer`, ADR-0038); capacity doubles at the flush when exceeded and never shrinks.
- **Events:** listeners with primitive arguments, synchronous on the runtime thread: created and destroyed `(long id)`, trait added and removed `(long id, int traitTypeId)` during the flush.
- **Systems:** registered with an `int` slot (lower first, ties by registration order) and an enabled flag applied at the next step; `world.update(stepSeconds)` runs them with the constant step, then flushes. An exception propagates; the world is undefined afterwards and the loop fails (`REQ-LOOP-010`).
- **Random source:** the world owns a SplitMix64-seeded xoshiro256\*\* generator (REQ-DET-003).
- **Object definitions:** a `lionengine.object` JSON file maps trait registry ids to parameter objects; creating an object from it queues the create and one add per trait for the next flush (ADR-0032). Each trait type is registered with its id and a factory reading a typed configuration; unknown ids, duplicate registrations and invalid or unread parameters fail with the definition exception.

## Envisaged APIs / contracts

Responsibilities in [`../architecture/contracts.md`](../architecture/contracts.md) (Objects and traits); canonical type names in [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md); signatures written by the batch: `World`, world configuration, trait type registry, trait storage, query, command buffer, listeners, system contract.

## Batches (order)

1. IDs, world, create/remove, liveness, explicit flush (`REQ-ECS-001`, `REQ-ECS-002`, `REQ-ECS-010`, `REQ-ECS-011`).
2. Trait registry, pooled storage, deferred add/remove and flush (`REQ-ECS-003`, `REQ-ECS-004`, `REQ-ECS-006`, `REQ-ECS-012`).
3. Cached queries with include/exclude and ID copy (`REQ-ECS-005`).
4. Events and system ordering (`REQ-ECS-007`, `REQ-ECS-008`, `REQ-ECS-013`).
5. Random source (`REQ-DET-003`).
6. Benchmark and allocation check at 1,000 objects × 4 traits; primitive arrays for `Transformable` and `Movable` only if the budget is missed (`REQ-ECS-009`).
7. Object definition files (ADR-0117): a trait factory registry per world (trait registry id to a factory reading its parameter object) and an object factory reading a `lionengine.object` file through the strict JSON reader of `core`, queuing the create and one add per trait for the next flush; unknown id, duplicate registration, invalid parameter and unread field fail as `REQ-RT-007`, `REQ-DEF-001` and `REQ-DEF-002` state (ADR-0032). The signatures are proposed by the batch. The standard factories come with `standard-traits.md` batch 8. Done on 2026-12-01 (ADR-0134).
8. Trait reader over a query: the access of a system validated once (`REQ-ECS-005`, `REQ-ECS-009`, [ADR-0157](../decisions/0157-trait-reader-over-a-query.md)), done 2026-12-02.

## State (2026-12-01)

Batch 1 (2026-11-27), IDs, world, creation and removal, liveness and the explicit flush, with the example `ObjectLifecycleExample` and its API-index row. The signatures and details this page leaves to the batch follow [ADR-0074](../decisions/0074-ecs-object-ids-world-creation-removal-and-flush.md) (owner delegation):
- `World` (`new World()` with `WorldConfig.DEFAULT`, or `new World(config)`) and `WorldConfig(objectCapacity)`, 1,024 by default, at most 2<sup>30</sup>; `World.NO_OBJECT` is `0`.
- `create()` returns a positive packed `long` at once; the object is pending until `flush()`: `isAlive` is `false`, the accessors of the next batches fail fast with `IllegalStateException`. `remove(id)` records the removal of a pending or alive object, applied at the flush; a stale or never-valid ID is refused with `IllegalArgumentException`; a removal recorded twice is applied once. `isAlive` never throws.
- Generations from 1 to 2<sup>31</sup> − 1; a removed index takes the next generation and joins the back of a free queue, the oldest free index reused first, never before the flush that frees it; an index at the last generation is retired, so no ID repeats.
- Capacity: creating beyond it issues pending indices without allocating; the flush doubles the table until they fit; `reserve(n)` grows it ahead; never shrinks. The command log starts at the object capacity and doubles when a step records more commands. `getObjectCount()` and `getObjectCapacity()`.
- No allocation on the steady create, remove and flush paths: `WorldAllocationTest` measures less than 1 KiB over 1,000 steps of 1,000 removals and 1,000 creations (ADR-0074, decision 9; the benchmark is batch 6).
- Tests: `ObjectTableTest`, `WorldTest`, `WorldFlushOrderTest` (regression set of the flush order, reproducibility), `WorldConfigTest`, `WorldAllocationTest`; the device test `EcsTest`.

Batch 2 (2026-11-27), the trait registry, pooled storage and deferred trait changes, with the example `TraitExample` (game-defined trait `Fuse`) and its API-index row. The signatures and details this page leaves to the batch follow [ADR-0075](../decisions/0075-ecs-trait-registry-pooled-storage-deferred-trait-changes.md) (owner delegation):
- `TraitType<T>`, implemented by the game: `create()` a new instance in its reset state, `reset(trait)` back to it. `World.register(type)` gives the next type ID (0, then consecutive) and returns the typed `TraitStorage<T>` used for every access, without lookup; a type registered twice in a world, or `null`, is an `IllegalArgumentException`; the same type may be registered in several worlds; any number of types (mask words of 64 types).
- `TraitStorage.add(id)` hands out a pooled instance at once, to be filled, and attaches it at the flush, on an alive or pending object; an addition over an existing trait replaces it (the last wins: "replace" of this page); `remove(id)` detaches at the flush; an addition then a removal in one step both apply; commands on a trait or an object already gone at that point of the flush change nothing; removing an object removes its traits by ascending type ID, then the object. Object and trait commands share the batch 1 log, so they keep one recorded order.
- `has(id)` and `get(id)` read the state of the last flush through `checkAlive`: `IllegalStateException` for a pending object, `IllegalArgumentException` for a stale or never-valid ID; `get` without the trait is an `IllegalStateException`. Removed and replaced instances are reset and pooled.
- Capacity: `WorldConfig(objectCapacity, traitCapacity)`, 256 traits per type by default, at most 2<sup>30</sup>; each storage creates that many instances at registration; the flush doubles the dense array for the attached and staged traits; `reserve(n)` grows it ahead; never shrinks. Seams of the next batches: the per-object trait masks (queries) and the per-change hook, called for effective changes only, a replacement as a removal then an addition (events).
- No allocation on the steady add, remove, replace and flush paths: `TraitAllocationTest` measures 0 bytes over 1,000 steps of 1,000 objects removed and created with two traits and a third added and removed (about 7 million commands; ADR-0075, decision 10).
- Tests: `TraitStorageTest`, `TraitFlushOrderTest` (regression set of the mixed flush order, reproducibility), `TraitAllocationTest`, `WorldConfigTest`, `TraitExampleTest`; the device test `EcsTest` (`testTraits`, `testTraitGrowth`).

Batch 3 (2026-11-27), the cached queries with include and exclude sets and the sorted ID copy, with the example `QueryExample` (game-defined trait `Frozen`, excluded) and its API-index row. The signatures and details this page leaves to the batch follow [ADR-0076](../decisions/0076-ecs-cached-queries-include-exclude-and-sorted-id-copy.md) (owner delegation):
- `Query`, created by `World.createQuery(include...)` or `World.createQuery(include[], exclude[])` from the `TraitStorage` handles of `register`; a `null` set or element, a storage of another world, an empty include set and a type both included and excluded are an `IllegalArgumentException`; each call creates a new query; queries live as long as their world (no release); `World.getQueryCount()`.
- Iteration: `getCount()` and `getId(position)` in an index loop, no allocation; the list changes at the flush only, so creations, removals and trait changes requested inside the loop are deferred and the iteration stays valid; `flush()` inside an iteration is a misuse.
- Incremental update: at the flush, each trait attached or detached updates the queries that include or exclude its type, right after the mask change (append on match, swap-remove on mismatch); a replacement changes nothing; order deterministic for the same operation sequence, not creation order. A query created after objects exist is filled from the last flush, in the dense order of its smallest include storage.
- `copySortedIds(buffer)`: ascending IDs at the start of the buffer, in-place heapsort, the rest unchanged, returns the count; a `null` or undersized buffer is an `IllegalArgumentException`, the buffer unchanged.
- Capacity: per query a dense `long[]` and an `int[]` per object index, sized to the object capacity, growing with it, never shrinking (12 bytes per object index). Queries are maintained by the world, not through the package-private change hook, and agree with the masks during hook calls (the seam of the batch 4 listeners).
- No allocation on iteration, update and flush: `QueryAllocationTest` measures 0 bytes over 1,000 steps of 1,000 objects, three queries and about 2.5 million commands recorded from inside the iterations (ADR-0076, decision 11).
- Tests: `QueryTest` (matching across more than 64 types, update on add, remove, replace and object removal, pending objects, creation after objects exist, removals and additions inside an iteration, determinism across two runs, sorted copy with exact, larger and undersized buffers, in-place sort, growth, validation, agreement with the hook), `QueryAllocationTest`, `QueryExampleTest`; the device test `EcsTest.testQueries`.

Batch 4 (2026-11-27), the events and the system ordering, with the example `SystemExample` (game-defined systems `LaySystem` and `BurnSystem`, listener `BombTally`, trait `Fuse`) and its API-index row. The signatures and details this page leaves to the batch follow [ADR-0077](../decisions/0077-ecs-listeners-game-systems-slots-and-world-update.md) (owner delegation):
- `ObjectListener` (`onCreated(long objectId)`, `onDestroyed(long objectId)`) and `TraitListener` (`onTraitAdded(long objectId, int traitTypeId)`, `onTraitRemoved(long objectId, int traitTypeId)`, every type), with default no-op methods; `World.addObjectListener`, `removeObjectListener`, `addTraitListener`, `removeTraitListener`; called in registration order; `null`, a duplicate and the removal of an absent listener are an `IllegalArgumentException`. They replace the package-private change hook of batches 2 and 3 and receive the same calls: effective changes only, in flush order, a replacement as removed then added, an addition then a removal in one step both, an object removal as its trait removals by ascending type ID then its destruction (the ID already stale).
- Copy-on-write listener arrays: a listener added or removed during a delivery takes effect from the next event (ADR-0018); delivering allocates nothing.
- A listener must not change the world: during the flush, `create`, `remove`, trait `add` and `remove`, `flush`, `update`, `register`, `createQuery`, both `reserve` and `addSystem` and `removeSystem` are an `IllegalStateException`; reading, changing trait data, listener registration and `setSystemEnabled` are allowed. Listeners therefore record no command; one that needs a structural change buffers the ID for a system of the next step.
- `GameSystem.update(double stepSeconds)`, one abstract method; `World.addSystem(system, slot)` (any `int`, lower first, ties by registration order, enabled), `removeSystem`, `setSystemEnabled` and `isSystemEnabled` (the flag of the next update), `getSystemCount()`; `null`, a duplicate and an unknown system are an `IllegalArgumentException`; arrays of 8 doubling, never shrinking. The standard slot values are documented on `GameSystem`; their constants come with the standard systems (`features/standard-traits.md`).
- `World.update(stepSeconds)`: applies the requested flags, runs the enabled systems in order with the constant step, then flushes once; changes are visible from the next step and the state between two updates is stable (rendering reads only). A zero, negative, infinite or NaN step is an `IllegalArgumentException`, nothing runs; `flush`, `update`, `addSystem` and `removeSystem` from a system are an `IllegalStateException`; no step count. An exception of a system or a listener propagates; the world is then failed and refuses every later structural change, flush and update.
- No allocation on the update, the system dispatch, the flush and the events: `UpdateAllocationTest` measures 0 bytes over 1,000 updates of 1,000 objects, four systems and four listeners (about 1.3 million commands and 3 million listener calls; ADR-0077, decision 10).
- Tests: `WorldEventTest`, `WorldSystemTest`, `UpdateAllocationTest`, `QueryTest.testQueriesAgreeWithListeners`, `TraitFlushOrderTest` (now through the listeners), `SystemExampleTest`; the device test `EcsTest` (`testEvents`, `testSystems`).

Batch 5 (2026-11-27), the random source, with the example `RandomSpawnExample` (game-defined system `SpawnSystem`, trait `Spot`) and its API-index row. The signatures and details this page leaves to the batch follow [ADR-0078](../decisions/0078-ecs-world-random-source-seed-and-reseeding.md) (owner answers and delegation):
- `WorldConfig(objectCapacity, traitCapacity, randomSeed)`; the two-capacity constructor is kept and uses `WorldConfig.DEFAULT_RANDOM_SEED`, `0x4C494F4E` (the ASCII of "LION", the camera shake default of ADR-0034 borrowed on purpose by the owner); every `long` is a valid seed. The grid cell size stays with collision (`standard-traits.md`).
- Each world creates its own `RandomSource` (the `core` generator, SplitMix64 and xoshiro256\*\*) from the seed and never shares it; `World.getRandomSource()` returns the same instance for the life of the world. Two worlds with the same seed and the same operations draw the same numbers; drawing from one leaves the others unchanged.
- `RandomSource.reseed(seed)` (new in `core`) restarts the sequence in place, as a new generator of that seed. `World.reseed(seed)` is the checked route: at setup and between two updates, effective at once; an `IllegalStateException` during an update, a flush and after a failure. Calling `RandomSource.reseed` directly on the world's generator is a documented misuse.
- Systems, listeners (in flush order), setup code and inbox events may draw; rendering and presentation effects use their own generators.
- No allocation when drawing or reseeding: `RandomAllocationTest` measures 0 bytes over 1,000 updates of 4,000 draws each and 100 reseeds (ADR-0078, decision 7).
- Tests: `WorldRandomTest` (default and custom seed, reference vectors of `RandomSourceTest`, independent worlds, reseeding rules, listener draws, a system drawing during the update reproducible across two runs), `WorldConfigTest`, `RandomAllocationTest`, `RandomSourceTest.testReseed`, `RandomSpawnExampleTest`; the device tests `EcsTest.testRandomSource` and `CoreTest.testRandomReseed`.

Batch 6 (2026-11-27), the benchmark and allocation check at 1,000 objects × 4 traits. No public API change. The details this page leaves to the batch follow [ADR-0079](../decisions/0079-ecs-benchmark-harness-stand-in-scene-and-trend-job.md) (owner answer and delegation):
- The standard traits and systems do not exist yet: by the owner's answer, the benchmark runs on game-defined stand-ins in the `ecs` test sources (`BenchmarkWorld`), shaped like `Transformable`, `Movable`, `Gravity` and `Lifetime` (the same fields and units, `double`), three queries iterated by systems at the standard slots 2000, 3000 and 5000, and a spawner at 6000 replacing each removed object, about 1 % per step; `Jump` and `Collision` are left out (they need `physics` and tiles). Standard-traits batch 2 replaced them with the standard traits and systems ([ADR-0081](../decisions/0081-standard-traits-gravity-lifetime-and-benchmark-on-standard-traits.md)): the scene and its three tests now live in the `traits` test sources, with five systems (the previous-position capture, `Gravity`, `Movement`, `Lifetime`, the spawner).
- Harness: `StepHarness` in the `ecs` test sources, public in the `ecs` test JAR since standard-traits batch 2 with `CountingType` (no library, ADR-0030), a warm-up then the duration of each `World.update` on the monotonic clock, summarized by the median, the 90th and 99th percentiles, the maximum and the mean; `StepBenchmarkTest` measures 1,000 and 10,000 objects × 4 traits, 5,000 warm-up and 10,000 measured steps each, and the memory (bytes per stand-in instance, bytes allocated to build and populate the world). Report: the build output and `lionengine-ecs/target/benchmark-reports/ecs-step.md` (since standard-traits batch 2: `lionengine-traits/target/benchmark-reports/step.md`).
- JUnit tag `benchmark`, left out of the default build and of `platform-tests`; the profile `benchmark` runs only that tag and asserts the 1 ms median (`mvn -B -pl lionengine-ecs -am verify -Pbenchmark`, since standard-traits batch 2 `mvn -B -pl lionengine-traits -am verify -Pbenchmark`); the non-blocking trend job `benchmark` of `build.yml` runs it on the standard Linux runner, the desktop reference, and puts the report in its job summary and in the artifact `benchmark-reports` of each run.
- CI-asserted in every build: `BenchmarkAllocationTest` (the full step at 1,000 objects × 4 traits allocates less than 1 KiB over 1,000 steps, no pool creation, no growth) and `BenchmarkScalingTest` (from 1,000 to 10,000 objects every operation count of the step, query visits, creations, flush events, pool resets, is exactly ten times larger).
- Measured on the reference runner (`testing.md`, "Measured budgets"): a median step of 14.6 µs at 1,000 objects × 4 traits (99th percentile 24.4 µs) and 177.3 µs at 10,000, far under 1 ms, so the traits stay pooled instances in dense arrays and `Transformable` and `Movable` do not move to primitive arrays (ADR-0030, decision 4). Measured again on the standard traits by standard-traits batch 2: a median step of 29.1 µs at 1,000 objects × 4 traits (99th percentile 44.0 µs) and 354.1 µs at 10,000, still far under 1 ms (ADR-0081, decision 10).
- Android: the measurement is deferred: the DEX job runs on an emulator, not the reference device; ADR-0162 decision 7 names it (a physical mid-range phone of about 2017 to 2018, API 26 to 28, ARM64, 3 GB of RAM; it replaced the phone of about 2015 of ADR-0117) and the benchmark is ported to it by [`android-frontend.md`](android-frontend.md) batch 6. `ecs` main code is unchanged; the test code uses plain arrays.

Batch 7 (2026-12-01), the trait factory registry and the object definition files, with the example `ObjectDefinitionExample` (game-defined ids `example:fuse` and `example:spot`) and its API-index row. The signatures and details this page leaves to the batch follow [ADR-0134](../decisions/0134-ecs-trait-factory-registry-and-object-definition-files.md) (owner answers and delegation):
- `TraitFactoryRegistry`, created by the game for one world (`new TraitFactoryRegistry(world)`), `register(id, storage, factory)` per trait type a file may name; never a singleton, never owned by the world: several registries may serve one world, registries of different worlds are independent. It wraps the `Registry` of `core`: ids `namespace:name` (`REQ-DEF-003`), duplicates and unknown ids refused. Two ids may share a storage; a file names a trait type once.
- `TraitFactory<T>`: `TraitInitializer<T> read(Configuration parameters)`, called once when a definition is read, reading every parameter with its default and checking it; `TraitInitializer<T>`: `void initialize(T trait)`, called on the pooled instance of each created object, writing fields only.
- `ObjectDefinition.read(JsonValue root, TraitFactoryRegistry registry)` reads a `lionengine.object` file of version 1 (`FORMAT`, `VERSION`, `TRAITS`): `traits` required, possibly empty, in file order, `comment` allowed; the caller opens and parses the file. `create()` records the create and one add per trait, each instance initialized, and returns the pending object ID; the flush fires the created event then the trait added events in file order. Reading changes nothing in the world.
- Every file and id error is a `DefinitionException` with the source, line, column, JSON path, id and parameter: invalid, duplicate or unknown id, missing, mistyped or invalid parameter, parameter or root member not read, unknown format, newer version, missing `traits`, repeated trait type. `null` arguments and a storage of another world are an `IllegalArgumentException`; a factory returning `null` an `IllegalStateException`.
- Creating from a read definition allocates nothing while the capacities fit (measured by the contract suite over 1,000 objects replaced per round).
- The contract suite `TraitFactoryContract<T>` of the `ecs` test JAR, bound by every trait factory (every parameter, the defaults, an unknown parameter, a comment, each invalid parameter, a reusable definition, no allocation); `ecs` binds it with a test factory, `standard-traits` batch 8 with each standard factory (done, ADR-0137).
- Tests: `TraitFactoryRegistryTest`, `ObjectDefinitionTest`, `HealthFactoryContractTest`, `ObjectDefinitionExampleTest`; the device test `EcsTest.testObjectDefinition`.

Batch 8 (2026-12-02), the trait reader, from the owner's answer to `OQ-197` point 3 ([`ADR-0157`](../decisions/0157-trait-reader-over-a-query.md)); the example `PatrolSystem` uses it.

- `TraitStorage.createReader(Query query)` returns a `TraitReader<T>` after checking once that the query is of the same world and includes the trait type of the storage (`null`, another world, an excluded type or a type the query does not name: `IllegalArgumentException`). Created once, with the query; valid for the life of the world.
- `TraitReader.get(int position)` returns the trait of the object at a position of the query, the instance `storage.get(query.getId(position))` returns, without checking the object again; a position outside `[0, getCount())` is refused. `getQuery()` gives the query. No allocation. A listener may read during a flush.
- `TraitStorage.get(long)` and `has(long)` stay the checked access by ID.
- The standard systems read through readers (`standard-traits.md`). Measure on the desktop reference, median of three runs: the standard step goes from 31.9 to 24.3 µs at 1,000 objects × 4 traits and from 505.2 to 389.8 µs at 10,000; the collision and tile steps do not move (ADR-0157 has the table).
- Follow-up (2026-12-03): the snapshot capture of `multiplayer` (`SnapshotEncoder`, package-private) reads the `Replicated` mark of each object through a reader too, sorting the positions in the query instead of the IDs; the optional replicated traits keep the checked access, the query not including them. The snapshots are unchanged (`SnapshotPartsTest`, `ReplicationAllocationTest`, `HostAllocationTest`).
- Tests: `TraitReaderTest` (the same instances as the checked access across flushes, the refusals, a position outside, a listener reading during a flush), `QueryAllocationTest` (reads through a reader), `PatrolExampleTest`.

Batches 1 to 8 are done. Remaining from this page: the contract tests of trait and system conventions (`ecs` test JAR), which come with `traits`; the factories of the standard trait ids were done by `standard-traits.md` batch 8 (2026-12-01, ADR-0137).

## Lifecycle and concurrency

A world is created and owned by the game or its scene; no singleton. All calls come from the runtime thread. Structural changes happen only at the flush (`REQ-LOOP-003`); rendering only reads state (`REQ-LOOP-006`).

## Units and Android/DEX compatibility

No unit of its own (systems receive the step in seconds). Plain Java arrays only; no `HashMap` iteration where order is observable, no reflection, class scanning, bytecode generation or `java.awt`; checked with `android-compatibility.md` in each batch.

## Dependencies

`core` only. Forbidden: a platform or frontend type, a dependency from `core` or an `*-api` module on `ecs`.

## Tests

- Unit tests: ID packing, pending and stale IDs, recycling over many cycles, create/remove, trait add/remove/replace, include/exclude queries, deferred changes inside iteration, add-then-remove events, event order, system order and enabled flag, capacity growth, random generator reference vectors.
- Contract tests (`ecs` test JAR, ADR-0045): trait and system conventions, run by `traits`, `multiplayer` and games.
- Integration tests: a headless world driven by a controllable clock; two identical runs give the same order and state.
- Performance tests: 1,000 objects × 4 traits and 10,000 objects scaling; zero steady-state allocation asserted in CI; wall-clock in the non-blocking trend job.

## Acceptance criteria

- [ ] Requirements `REQ-ECS-001` to `REQ-ECS-013` verified (all covered by tests; `REQ-ECS-009` on the standard traits and systems since standard-traits batch 2, ADR-0079, ADR-0081).
- [x] Automated tests added and passing; complete Javadoc.
- [x] Headless example (game-defined trait and system) and `api-index.md` entry.
- [ ] No forbidden coupling; Android/DEX compatibility verified (verified for batches 1 to 5 and 7 by the DEX job and `EcsTest`; the Android benchmark waits for the Android frontend, ADR-0117).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 140
phase: 3
modules: `ecs`
requirements: REQ-ECS-*, REQ-WORLD-001
batches: 8
done: 1 (2026-11-27, ADR-0074), 2 (2026-11-27, ADR-0075), 3 (2026-11-27, ADR-0076), 4 (2026-11-27, ADR-0077), 5 (2026-11-27, ADR-0078), 6 (2026-11-27, ADR-0079), 7 (2026-12-01, ADR-0134), 8 (2026-12-02, ADR-0157)
remaining: none (the Android benchmark, ADR-0145, is run by the owner on the reference device)
-->
