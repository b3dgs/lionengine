# ADR-0463 — Storages read from the world, tiles given whole, one "no object"

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-STD-011`, `REQ-STD-018`, `REQ-STD-025`, `REQ-ECS-008`; kept: `REQ-STD-005`, `REQ-STD-010`, `REQ-STD-012`, `REQ-STD-016`, `REQ-STD-024`, `REQ-MAP-008`, `REQ-MAP-009`, `REQ-MAP-021`, `REQ-DEF-002`, `REQ-DYN-005`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0077](0077-ecs-listeners-game-systems-slots-and-world-update.md) decision 7 (the slot given at `addSystem`), [ADR-0082](0082-standard-traits-collision-box-broad-phase-collidable-and-events.md) decisions 1, 3 and 9 and [ADR-0083](0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) decision 2 (the constructors of `CollisionSystem`, its listeners, its query), [ADR-0132](0132-one-way-platform-tiles.md) decision 3, [ADR-0263](0263-tile-map-extensions-batch-4-collision-on-slopes.md) decision 1 and [ADR-0424](0424-tile-sides-steep-slopes-cell-marks-and-the-ground-probe.md) decisions 4 and 6 (one setter per kind of tile, the refusal without the tile storages), [ADR-0136](0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) decision 1 (the name of `TileSide`), [ADR-0137](0137-standard-traits-factories-of-the-standard-trait-ids.md) decision 1 (ids that are not constants, no registration of them all), [ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) decision 3 (the value of a ray that hits nothing), [ADR-0227](0227-rigid-bodies-batch-2-dynamic-bodies-and-solver-details.md) decision 5 and [ADR-0257](0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md) decision 1 (the setters and `attach` of `DynamicsSystem`), [ADR-0383](0383-objects-of-a-level-in-composition.md) decision 5 (the second flush), [ADR-0426](0426-ropes-and-climbing-edges-the-hanger-and-the-hang-system.md) decisions 2 and 4 (the kinds, the constructor and the query of `HangSystem`), and [ADR-0428](0428-projectiles-entries-checkpoints-and-exits-of-a-level.md) decision 3 (two registrations of `ProjectileSystem`)

## Context

The review of 2026-12-22 found that running the standard systems was mostly ceremony, with silent traps:

- every system took its storages by position and its own slot as an `int` (OBJ-5, USE-22); `CollisionSystem` was two systems behind one type, by its constructor (OBJ-7);
- a map was given by four setters, and `WorldScene` called two of them: its movers fell through the slopes and crossed the sided cells of the map (MAP-1, KIT-2);
- `NO_OBJECT` was `0` in `ecs` and `-1` in `traits` (OBJ-1);
- `HangSystem`, `ProjectileSystem` and `DynamicsSystem` took no excluded traits, although `REQ-STD-011` says each standard system does (OBJ-4);
- a climb onto some ledges was refused for ever by a rounding (OBJ-2), and a shot stopped by a solid object or a rigid body could stay against it (OBJ-3);
- an object created from a definition could not be placed in the same step (OBJ-6, USE-23), and every renderer wrote the interpolation of a position itself (USE-3, KIT-12).

## Decision

### Systems created from the world

1. **`World.getStorage(type)`** gives the storage of a registered trait type and refuses another with an `IllegalStateException` naming the trait; `isRegistered(type)` tells. The key is the `TYPE` constant itself.
2. **A standard system takes the world**, then its own settings, then the excluded storages: `new MovementSystem(world)`, `new CollisionSystem(world, cellSize, excluded)`, `new HangSystem(world, kinds)`, `new DynamicsSystem(world)`. No constructor takes the storages it reads. **The game registers its trait types before it creates the systems**: a required type not registered is an `IllegalStateException`, an optional one registered later is not seen.
3. **`SlottedSystem`** is a `GameSystem` with `getSlot()`; `World.addSystem(system)` places it there. The standard systems and `DynamicsSystem` implement it. `addSystem(system, slot)` stays, for a lambda or a chosen slot.
4. **The excluded trait types hold for every standard system and for `DynamicsSystem`**, as `REQ-STD-011` says.
5. **`World.register(type, capacity)`** sizes the pool of one trait type.

### Collision

6. **`TileShapes`** (`physics`) extends `ShapeQuery` with `queryPlatforms`, `querySlopes` and `querySides`, each empty by default. `TileMap` implements it.
7. **`CollisionSystem.setTiles(tiles)` gives every kind of tile in one call**, `null` for none; solid shapes alone are given as a `ShapeQuery`. `getTiles()` replaces the four getters. `HangSystem` and `DynamicsSystem` have `setTiles(ShapeQuery)`, since they read the solid shapes only. The marks stay apart (`setMarkQuery`): they change no collision.
8. **`CollisionSystem` has one behavior.** Its push-out is always there when the world has `Movable`: a system formerly created for detection only now applies the roles `SOLID`, `PLATFORM` and `PUSHABLE` and the swept objects. Without `Movable`, nothing is pushed and `setTiles` refuses tiles with an `IllegalStateException`.
9. **`World.NO_OBJECT` (`0`) is the one "no object"**, returned by `CollisionSystem.castRay` and given by `ProjectileListener.onEnd` too.
10. **`TileSide` is renamed `MoverSide`**: it names the side of the mover, for a tile and for an object.
11. **`ProjectileSystem` is a `SolidContactListener` too.** A game registers it three times: `addCollisionListener`, `addSolidContactListener`, `addTileContactListener`. A shot ends on the solid, platform or pushable object or on the body that stopped it.
12. **`HangSystem` compares with a tolerance of 1e-6 m**, and a finished climb leaves the box out of the side and exactly on the top it touches.
13. **Listeners**: `addCollisionListener`, `addHangListener` and `addProjectileListener`, with their `remove`; an unknown one is refused, and one may be removed during a delivery.

### Objects

14. **`TraitStorage.getStaged(id)`** gives the trait added to an object since the last flush, so a spawner places it in the step that creates it. `LevelObjects.build` flushes once, and the listeners of the world see each object at its place.
15. **`Transformable.place(x, y)` and `Depth.place(z)`** set the position and the previous one: a creation or a teleport. `getX(alpha)`, `getY(alpha)` and `getZ(alpha)` give the position to draw. `setPosition`, `Movable.setVelocity` and `Gravity.setAcceleration` refuse a value that is not finite.
16. **Each standard trait has its `ID`**, `RigidBody` too, and `StandardTraits.register(registry)` registers the traits of `traits` with their factories. `TraitFactoryRegistry.getWorld()` is public for it.
17. **`HangKind.rope(marks)` and `HangKind.ledge(marks)`** name the two usual kinds.
18. **`DynamicsSystem.attach(collision)`** reads the storages from the world.
19. **An error names the trait**: `Jumpable (type 3)`.

### Internals

20. `ListenerArrays` (package-private, `traits`) holds the array work of the listener lists.

## Options considered

- **`getSlot()` on `GameSystem`, throwing by default.** Rejected: a lambda would compile and fail at its registration.
- **Keep the single setters beside `setTiles`.** Rejected: a game that composes its own shapes implements `TileShapes` with the kinds it has; two ways would bring back the forgotten one.
- **`ProjectileSystem.attach(collision)` in place of three registrations.** Rejected: a standard system names no other system ([ADR-0428](0428-projectiles-entries-checkpoints-and-exits-of-a-level.md) decision 3).
- **Let `TraitStorage.get` answer for a pending object.** Rejected: it would hide the difference between an object alive and one that is not, which the refusal exists for.

## Consequences

- **Positive consequences:** `world.addSystem(new MovementSystem(world));` is the whole call; a map is given whole; the ready-made scene collides with slopes and sides.
- **Costs / constraints:** the order "types, then systems" is a rule of the game. A scene that relied on a detection-only system with solid roles in it changes its behavior. A trait type wrapped by a test is another key. The collision of 1,000 objects formerly detection-only measured a few percent slower.
- **Impact on modules and APIs:** `ecs`, `physics`, `tilemap`, `traits`, `dynamics`, `composition`, `editor` (the traits registered in the order of `StandardTraits`, then the rigid body), `debug`, `multiplayer`, the examples and the showcase follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `HangRoundingTest`, `ProjectileSolidTest` and `WorldSceneTilesTest` failed before the corrections; new: `TraitStagedTest`, `WorldStorageTest`, `TileShapesTest`, `StandardTraitsTest`, `CollisionTilesTest`, `SystemOptionsTest`. No expected position of an existing collision test changed. No JDK API is added.

## Validation

Decided under the review request of the owner of 2026-12-22 and reviewed in its pull request. `Transformable.setPreviousPosition` still accepts a value that is not finite. Open questions: `OQ-291` (rays and tiles of the rigid bodies), `OQ-292` (portable trigonometry in `dynamics`) and `OQ-295` (the words of `RigidBody`). Not checked in this batch: the Android build and a device.
