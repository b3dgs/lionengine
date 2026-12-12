# ADR-0372 — A trait factory registry over another world: `TraitFactoryRegistry.copy(World)`

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (2026-12-12: every recommended option of [`object-editors.md`](../features/object-editors.md), decisions 1 to 14, decision 2 here); agent for the names and the details below, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decision 2 of [`object-editors.md`](../features/object-editors.md) and the engine change request 1 of that page; extends [ADR-0134](0134-ecs-trait-factory-registry-and-object-definition-files.md) without changing it

## Context

The object preview of the desktop editor (phase E4) creates one object from a definition file in a world of its own, so that the debug drawing of that world draws only that object. A `TraitFactoryRegistry` is bound to one world: its storages come from `World.register(TraitType)` of that world, and an object created from a definition read over it lives there. The registry of the editor (`EditorRegistry.getTraits()`) is over a world that never creates an object. Nothing let a caller build a second registry with the same ids, factories and trait types over another world without running the registration code of the game again.

## Decision

1. **`TraitFactoryRegistry.copy(World target)`.** A public instance method returns a new registry over `target` with the same ids, in registration order, the same factories and the same trait types. Each trait type of the registry is registered in `target` with `World.register(TraitType)`, once, at the first id naming it, so two ids that share a storage share one in the copy. The ids are then registered in the copy with `register`, so the copy answers `getIds()`, `getSchema(id)` and `ObjectDefinition.read` as the source does.
2. **Shared, not copied.** The `TraitFactory` instances and the `TraitType` instances are shared by the two registries (`World.register` already allows one type in several worlds, each with its own storage and type ID). A factory that keeps state keeps it for both; the Javadoc says so. The schema of an id is the one its factory declares, the same instance.
3. **The source is not touched.** The source registry, its world and its objects are unchanged; an object created from a definition read over the copy lives in `target` only. The copy is a snapshot: ids registered in the source later are not in the copy.
4. **Check first, change after.** `target` must hold none of the trait types of the registry (the world of the source included): the types are checked before the first registration, so a refusal (`IllegalArgumentException`: `null` world, a type already registered; `IllegalStateException`: `target` flushing or failed) leaves `target` unchanged. This uses a package-private `World.checkRegistrable(TraitType)`, the check `World.register` already made, now shared.
5. **No other API.** `TraitFactoryRegistry` keeps its public methods; a registration is kept in a private list for the copy (one record per `register` call).

## Options considered

- `TraitFactoryRegistry.copy(World)` registering the types itself (chosen): the caller has nothing to know about the types.
- `copy(World, TraitStorage...)` with storages the caller registered: the caller would repeat the types and their order, and could pass a wrong storage; rejected.
- A copy that tolerates a type already registered in `target` by finding its storage: `World` offers no lookup of a storage by type, and a public one would widen the API for no caller; rejected, the preview gives a fresh world.
- Run the extensions again into a new registry (decision 2, option B of the page): runs game code more than once; rejected by the owner.

## Consequences

- Positive consequences: a second world with the registry of the first, in one call, for the object preview of the editor and for a game that needs a preview world (a menu).
- Costs / constraints: a factory with state is shared, not isolated; the registry holds one record per registration (a few references).
- Impact on modules and APIs: `ecs` gains `TraitFactoryRegistry.copy(World)` (public) and the package-private `World.checkRegistrable(TraitType)`; the other modules are unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): `TraitFactoryRegistryCopyTest`; the completeness suites of the schemas unchanged; the api-index row, the traceability lines, the page of the phase and the "Objects and behaviors" area of `engine-features.md`. Plain Java 21 with a record and a generic helper, nothing beyond what `ecs` uses now: the Android build is unchanged.

## Validation

Decision 2 of the page taken by the owner on 2026-12-12 (the recommended option); the name, the check order and the shared factories by the agent under that delegation, reviewed in the pull request; reversible by a superseding ADR.
