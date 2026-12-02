# ADR-0150 — Composition batch 3: the world follow lookup

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (question round of 2026-12-02 of composition batch 3, the recommended option taken); agent, under the delegation of the batch, for the details marked "agent", reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-CAM-004`, `REQ-RT-006`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It applies [ADR-0029](0029-camera-details-view-transform-follow-shake-zoom.md) decision 3 and [ADR-0092](0092-camera-follow-and-smoothing.md) decision 7, which left the adapter over a world to `composition`; [ADR-0146](0146-composition-feature-page-lifecycle-listener-android-background-order-and-batches.md) put it in batch 3

## Context

`camera` does not depend on `ecs`: its `FollowLookup` is keyed by the primitive ECS object ID. ADR-0092 decision 7 gave the examples a `WorldFollowLookup` and left the `composition` adapter to the composition paging. The feature page ([`features/composition.md`](../features/composition.md), "Camera follow adapter") moves it with the same behavior. It leaves open the name and the construction of the adapter.

## Decision

1. **Name and construction (owner: the recommended option).** `com.b3dgs.lionengine.composition.WorldFollowLookup`, a public final class implementing `FollowLookup`, with the public constructor `WorldFollowLookup(World world, TraitStorage<Transformable> transformables)`: the same name, constructor and behavior as the class of `examples.camera`, which is removed. The caller passes the storage it got from `world.register(Transformable.TYPE)`.
2. **Behavior (unchanged, ADR-0092 decision 7).** `locate(key, position)` returns `world.isAlive(key) && transformables.has(key)` and, when found, writes the `Transformable` center, in meters, Y up, at index `0` and `1`. An object that is absent, pending, removed, a stale ID, an unknown key, `0`, or without `Transformable` returns `false` and writes nothing; it never throws for a key. The camera then stops following and keeps its last position (ADR-0092 decision 6). It allocates nothing.
3. **Details of the code (agent).** No argument check in the constructor: the adapter is a thin join and a `null` world or storage fails at the first call, as it did in the examples; no new refusal is added, since the page leaves none (no unstated behavior). `CameraFollowExample` uses the adapter of `composition` and `examples` already depends on it (ADR-0149 decision 4). `SplitScreenExample` keeps its small lambda lookup over its walkers, which are not a world.

## Options considered

- **A (taken): the moved class, public constructor** over a world and a storage: no behavior change, no new API to decide.
- B: a static factory `of(World, TraitStorage)`: room for a later overload, but a second way to build for no present need.
- C: a constructor of the world only, the adapter finding the storage: needs a world API to get a registered storage that this batch does not add.

## Consequences

- Positive consequences: a game follows an ECS object with the engine's own adapter instead of copying the examples'.
- Costs / constraints: `composition` depends on `ecs` and `traits` already (its POM); nothing added.
- Impact on modules and APIs: `composition` gains `WorldFollowLookup`; `examples.camera` loses it.
- Impact on tests and documentation: `WorldFollowLookupTest` (live, removed, stale, unknown, without `Transformable`, no allocation with `AllocationMeasure.steadyState`) in `composition`; `CameraFollowExampleTest` runs on the adapter; `features/composition.md`, `features/camera.md`, `features/README.md`, `api-index.md`, `interfaces.md`, `contracts.md`, `traceability.md`, `roadmap.md`.

## Validation

Owner answer of 2026-12-02 (decision 1, the recommended option). Tests: `WorldFollowLookupTest`, `CameraFollowExampleTest`.
