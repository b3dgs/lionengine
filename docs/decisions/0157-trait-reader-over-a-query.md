# ADR-0157 — Trait reader over a query: the access of a system validated once

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (answer to the open question `OQ-197` on 2026-12-02: option A of point 3, an iteration validated once per query, the standard systems moved to it, with the benchmark numbers before and after); agent, under that decision, for the names and details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-ECS-005`, `REQ-ECS-009`, `REQ-PERF-001`, `REQ-STD-007`, `REQ-DOC-001`
- Open questions resolved: `OQ-197`, point 3
- Supersedes / superseded by: none. It completes [ADR-0076](0076-ecs-cached-queries-include-exclude-and-sorted-id-copy.md) (the queries) and [ADR-0075](0075-ecs-trait-registry-pooled-storage-deferred-trait-changes.md) (the storages)

## Context

A system iterates a query and reads the traits of each object with `TraitStorage.get(objectId)`. That method is the checked access of any caller: at each call it checks that the ID names an alive object (generation and pending state in the object table) and that the object has the trait. For the objects of a query and a trait type the query includes, both are known: a query lists only alive objects that have all its included types, and it changes only at the flush. The review of 2026-12-01 (`REVIEW_REPORT.md`, finding P7) counted one full liveness check per object and per trait in every standard system.

## Decision

1. **`TraitReader<T>`** (agent: the name), a public final class of `ecs`: `T get(int position)` returns the trait of the object at a position of its query, the same instance as `storage.get(query.getId(position))`; `getQuery()` returns the query. A position outside `[0, query.getCount())` is refused with `IllegalArgumentException`, as `Query.getId` does. Reading allocates nothing.
2. **`TraitStorage.createReader(Query query)`** creates it and makes the validation once: the query is not `null`, belongs to the world of the storage, and includes the trait type of the storage. Anything else is an `IllegalArgumentException` (an excluded type and a type the query does not name included). It allocates the reader, so it is called once, with the query, usually at initialization; it is allowed at any time.
3. **A reader is valid for the life of the world.** It follows its query and its storage across the flushes and their growth. The flush updates the storage and the queries of each change together, never with a listener called between the two, so a listener may read during a flush: an object the query lists has its trait.
4. **The checked access stays**, with its contract: `TraitStorage.get(long)` and `has(long)` are the access by ID (an object found by a collision pair, a handle kept by the game, an optional trait).
5. **The standard systems read through readers** (`traits`): `TransformCaptureSystem`, `JumpSystem`, `GravitySystem`, `MovementSystem`, `LifetimeSystem`, and `CollisionSystem` with its tile push-out for the traits their queries include (the optional `Jumpable` of a pushed object keeps the checked access). Their public constructors and behavior do not change: they still take the storages.
6. **The model of a game system uses it**: the example `PatrolSystem` and the recipe of the game development guide. The storage of traits stays a list of objects (ADR-0075); arrays of fields are a different decision, not taken here.

## Measure

`StepBenchmarkTest` (`mvn -B -pl lionengine-traits verify -Pbenchmark -Dtest=StepBenchmarkTest`), three runs before and three after on the same machine (OpenJDK 25.0.5, Linux amd64, 4 processors, a shared cloud container, so the numbers move by 10 to 20 % between runs); the median of the three medians, in microseconds per step:

| Step | Before | After | Change |
|---|---|---|---|
| Standard step, 1,000 objects × 4 traits | 31.9 | 24.3 | −24 % |
| Standard step, 10,000 objects × 4 traits | 505.2 | 389.8 | −23 % |
| Collision step, 1,000 objects | 97.4 | 97.4 | none |
| Collision step, 10,000 objects | 1,475.8 | 1,426.7 | −3 %, inside the noise |
| Tile push-out step, 1,000 objects | 205.3 | 200.0 | −3 %, inside the noise |
| Tile push-out step, 10,000 objects | 3,051.0 | 2,994.3 | −2 %, inside the noise |

The simple systems gain about a quarter; the collision steps are dominated by the broad phase and the push-out, not by the trait access. No number on Android: the owner's run of `AndroidStepBenchmarkTest` (ADR-0145) gives it.

## Options considered

- A, a reader per trait type and query, validated at creation (chosen): one small object per pair, no check left but the position, no storage detail exposed.
- B, `TraitStorage.get(Query, int)`: no new type, but the query must be checked against the type at each call, or not at all.
- C, an unchecked `TraitStorage.getUnchecked(long)`: the cheapest, and a wrong ID silently reads the trait of another object.
- D, traits as arrays of fields: a larger gain and a different object model, which the `ecs` feature page (batch 6) keeps for the case where the step budget is exceeded; it is not.

## Consequences

- Positive consequences: a standard step about a quarter shorter on the desktop reference; the iteration of a game system reads by position, one line per trait.
- Costs / constraints: one public class and one public method more in `ecs`; two ways to read a trait, the checked one by ID and the reader by position.
- Impact on modules and APIs: `ecs` (`TraitReader`, `TraitStorage.createReader`), `traits` (the systems, internally), `examples` (`PatrolSystem`); no dependency between modules changes.
- Impact on tests and documentation (including Android/DEX compatibility): `TraitReaderTest`, `QueryAllocationTest` (reads through a reader), the tests of the standard systems unchanged; `api-index.md`, `features/ecs.md`, `features/standard-traits.md`, `game-development-guide.md`, `traceability.md`, `open-questions.md`. Android: plain fields and array reads only.

## Validation

Owner decision of 2026-12-02 on `OQ-197` (option A of point 3). Tests: `TraitReaderTest`, `QueryAllocationTest`, the unchanged tests of `traits` (`BenchmarkAllocationTest`, `BenchmarkScalingTest`, the system tests), `PatrolExampleTest`; the measure above.
