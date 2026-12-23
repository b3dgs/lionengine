# Feature: projectiles, checkpoints, entries and exits of a level

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game: shots that fly straight or aimed, fall or not, live a while and end on what they hit with an effect; checkpoints where a character comes back after a loss, the farthest one kept; exits that lead to an entry of another level with a kind of transition). The choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision). The batch records its final names and the details it fixes in its ADR.

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `traits` (the projectile trait and system), `level` (entries, checkpoints and exits in the level file), `composition` (the progress through the checkpoints and the exits of a level), `examples`
- Requirements: `REQ-STD-025` (projectiles), `REQ-EDIT-014` (entries, checkpoints and exits of a level); kept: `REQ-EDIT-008`, `REQ-STD-005`, `REQ-STD-010`, `REQ-STD-015`, `REQ-DET-001`, `REQ-RT-006`
- Applicable ADRs: [ADR-0011](../decisions/0011-ecs-dynamic-objects-traits-and-standard-traits.md) (traits and systems), [ADR-0210](../decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) (swept objects, ray casts, layers and masks), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) (parameters), [ADR-0333](../decisions/0333-engine-native-level-format.md) and [ADR-0380](../decisions/0380-level-module-and-the-level-file.md) (the level file), [ADR-0383](../decisions/0383-objects-of-a-level-in-composition.md) (the objects of a level in `composition`), [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) (determinism)
- Open questions involved: none
- Editor impact: a new trait factory with its schema (the projectile); three new lists of an object layer of `lionengine.level` (entries, checkpoints, exits) in its schema, exported by `schema`, checked by `validate`, round tripped (`REQ-EDIT-003`); the level view and the level tab show and edit them in [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md), the debug drawing in [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md); the stage map of the editor reads the exits

## Objective

A game fires a shot: straight ahead, or aimed at a point, falling under gravity or not, living a few seconds, ending on the first object of the layers it hits or on a wall, with an effect where it ends (a spark, an explosion). A level holds its entries (where a character starts or arrives from another level), its checkpoints (an area that, once crossed, is where the character comes back after a loss, the farthest one crossed kept even when it walks back) and its exits (an area that leads to an entry of another level, or of the same one, with a cut, a fade or no interruption). Today the engine has swept objects, lifetimes and gravity, but no shot that aims and ends with an effect, and the level file has points and rectangles without meaning.

## Out of scope

Homing shots that turn during their flight; shots that pierce several targets or bounce; a pool of projectiles (the world already reuses its slots); the damage (the game reads the hit); creating the effect object (the engine names it, the game creates it, decision 1); performing a transition between two levels (the fade, the loading: [`level-streaming.md`](level-streaming.md) and the game); saving the progress (the game saves the order of its checkpoint, [`save-data.md`](save-data.md)); conditions on an exit (a key, an amulet: the game decides whether an exit opens).

## Expected behavior

### Projectiles (`REQ-STD-025`)

- **The trait** (a starting point: `Projectile`), data only, its parameters read through their schema: `speed` (m/s, above `0`, required), `aimed` (boolean, default `false`), `hitsTiles` (boolean, default `true`: a solid tile ends it), `effect` (text, optional: the id of the effect the game creates at the end). The other qualities come from the standard traits it is used with: the gravity from `Gravity` (its acceleration, none without it), the life from `Lifetime` (its duration, none without it), what it hits from the layer and the mask of its `Collidable`, the box from its `Collidable` (swept, so that a fast shot crosses nothing between two steps, [ADR-0210](../decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md)).
- **Firing** (an operation of the system on an object that has the trait): with a direction (a unit vector is not required: the direction is normalized; a zero direction refused), the velocity is `speed` along it; with a target point, for an `aimed` projectile, the velocity reaches the target: without gravity, `speed` straight at it; with a gravity `g`, the lower of the two arcs at `speed` that pass through the target, and when the target is out of reach at that speed, the arc of 45 degrees toward it (the farthest). A projectile not `aimed` fired at a target is fired along the direction to it.
- **The end**, at most once, checked at each step after the collision: the first of a hit of an object (an enter pair of the collision with an object of its mask, or a contact with a solid, platform or pushable object or a rigid body that stopped it, ADR-0463; several in one step, the lowest ID), a contact with a solid tile when `hitsTiles` (a contact of the push-out or of the sweep), the end of its life (the lifetime ends in this step). The end is reported to the listeners of the system (a starting point: `ProjectileListener.onEnd(projectile, reason, x, y, other, effect)`: the reason `HIT_OBJECT`, `HIT_TILE` or `EXPIRED`, the position of the projectile at its end, the object hit or `World.NO_OBJECT`, the effect id or `null`), then the projectile is removed from the world at the end of the step.
- **Slot.** The system runs after `CollisionSystem` (4000) and before `LifetimeSystem` (5000), a starting point `4500`, so it sees the pairs of the step before the lifetime removes the object.
- **Determinism and cost.** The end depends only on the pairs, the contacts and the IDs; the listeners are called in ascending ID of the projectiles; no allocation per step.

### Entries, checkpoints and exits in the level file (`REQ-EDIT-014`)

An object layer of `lionengine.level` gains three optional lists, beside its `objects` and `shapes`, in meters, Y up, as the shapes ([ADR-0380](../decisions/0380-level-module-and-the-level-file.md)); the format keeps version `1` (nothing released, no older reader to keep):

- **`entries`**: each a `name` (unique among the entries of the level, `1` to `64` characters) and a `point` `[x, y]`: where a character starts or arrives.
- **`checkpoints`**: each a `name`, an `area` `[x, y, width, height]` (its bottom-left corner and its size, positive), a `restart` point `[x, y]` and an `order`, a whole number at least `0`, unique among the checkpoints of the level.
- **`exits`**: each a `name`, an `area`, a `level` (the resource key of the target level, possibly the level itself), an `entry` (the name of an entry of the target level) and a `transition`, one of `CUT`, `FADE` and `SEAMLESS` (default `FADE`).
- **Reading checks the links.** The reader refuses, at the place of the exit, with the file, the line and the path: a target level that cannot be read (its key missing: the `ResourceException` of its key, named), and a target that has no entry of that name. The reader reads the entries of a target only (not its tilesets, objects or links), once per target and per read, so two levels that link to each other read without a loop. A level read with its links checked and a level read alone (for its own tests, or by a tool that has no other file) are two calls: `LevelLoader.load(key)` checks them, `LevelReader.read` does not (ADR-0462).
- **The model** keeps them as records of the object layer, in the order of the file; the writer writes them in that order, only when a list is not empty. The editor operations of a level document ([ADR-0382](../decisions/0382-operations-of-a-level-document-in-edit-live.md)) handle them as the shapes, in [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md).

### The progress through a level (`composition`)

- **A tracker** (a starting point: `LevelProgress`), built from a level model and the entry the character arrived by, and from the offset of the level when it is not at the origin (ADR-0467): at each step the game gives it the box of its character; it reports:
  - **a checkpoint reached** when the box overlaps its area and its `order` is greater than the order kept (none kept at the start): that checkpoint is kept; a checkpoint of a lower or equal order crossed later changes nothing, so walking back keeps the farthest;
  - **an exit entered** when the box overlaps its area (the first in the order of the file when two do): the exit, its target level, its entry and its transition; the tracker does nothing else (the game or [`level-streaming.md`](level-streaming.md) performs it).
- **The restart point** is the `restart` of the kept checkpoint, else the point of the entry the character arrived by. The order kept can be set (a game restoring its save) and read.
- **Errors.** An entry the level does not have, a box not finite: `IllegalArgumentException`. Runtime thread, no allocation per step.

## Envisaged APIs / contracts

Starting points: in `traits`, `Projectile`, `ProjectileFactory`, `ProjectileSystem` (`SLOT`, `fire(id, dx, dy)`, `aim(id, x, y)`), `ProjectileListener`, `ProjectileEnd` (the reasons); in `level`, `LevelEntry`, `LevelCheckpoint`, `LevelExit` and `Transition` records of the object layer, the reader's check of the links; in `composition`, `LevelProgress`. No frontend type.

## Batches (order)

1. **Projectiles, entries, checkpoints and exits** (`REQ-STD-025`, `REQ-EDIT-014`). Depends on [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md) batch 1 (the order of the dispatch; no code dependency). Files to read: this page; `traits` `CollisionSystem` (pairs, tile contacts), `Lifetime`, `LifetimeSystem`, `Gravity`, `Movable` and their tests; `level` `ObjectLayer`, `LevelShape`, `LevelReader`, `LevelWriter`, `LevelSchema`, `LevelChecks`; `composition` `LevelObjects`; the examples `BulletExample` and `LevelSceneExample` (the closest of each). Acceptance: the tests below; the examples `ProjectileExample` and `CheckpointExample`. Model: Opus, effort high.

## Lifecycle and concurrency

Runtime thread. The system and the tracker own nothing to close. The reader runs on the thread of its caller, as today.

## Units and Android/DEX compatibility

Meters, seconds, meters per second, m/s². No new Java API or dependency (`Math.sqrt`, `Math.atan2`); `level` and `composition` are already built by the Android verification job.

## Dependencies

`traits` on `ecs` and `physics`; `level` on `core`, `resources` and `tilemap`; `composition` on `level`, as today.

## Tests

- Unit tests: the parameters of the projectile and their refusals; the velocity of an aimed shot without gravity, with gravity in reach (the lower arc), out of reach (45 degrees), at a target straight above and below; each list of the level file read, written and read again; each refusal (a duplicate entry name or checkpoint order, a size not positive, an unknown transition, a target level missing, a target without the entry); two levels linking to each other read; the tracker (the farthest checkpoint kept when walking back, an exit entered, the restart point before and after a checkpoint, the order restored).
- Integration tests: an aimed shot under gravity reaches a fixed target box (its end `HIT_OBJECT` at the target); a shot ends on a wall (`HIT_TILE`) and at its life (`EXPIRED`) with its effect id; a shot of a mask that excludes a layer passes its objects; two shots ending in the same step reported in ID order; the same results with the IDs reversed.
- Allocation tests: a step with shots flying and ending, and the tracker, allocate nothing in steady state.

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **The projectile and its effect (decision 1).** A: a trait and a system of `traits` composed with `Movable`, `Gravity`, `Lifetime` and a swept `Collidable`; the end reported with its reason and the id of its effect, the game creating the effect. B: the system creates the effect from an object definition file itself. **Recommended: A** (`traits` creates no object of a game; a game makes its effects as it makes its other objects).
2. **An aimed shot under gravity (decision 2).** Taken by the agent to keep the round of the owner within fifteen questions, reversible, reviewed in the pull request of the batch; A: the lower arc at the given speed through the target, 45 degrees when out of reach. B: a fixed time of flight, the speed computed. **Recommended: A** (the speed of a shot is a quality of the weapon).

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done on 2026-12-17 ([ADR-0428](../decisions/0428-projectiles-entries-checkpoints-and-exits-of-a-level.md)): `Projectile`, `ProjectileSystem`, `ProjectileListener`, `ProjectileEnd` in `traits`; `LevelArea`, `LevelEntry`, `LevelCheckpoint`, `LevelExit`, `Transition` and the `entries`, `checkpoints` and `exits` of an object layer in `level`, their links checked by `LevelReader.load`; `LevelProgress` in `composition`; `lionengine:projectile` and `lionengine:hanger` registered in the editor; the examples `ProjectileExample` and `CheckpointExample`. The details the batch fixed (the system a listener of the collision, a speed not set refused at the fire, the aim by `sqrt` only, the links checked by `load` and not by the read of a document, an exit reported at each update while overlapped) are in its ADR. Remaining outside this page's batch: the edit operations of `edit-live` and the level tab of the editor ([`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md)), the device test of `android/verification`; all done since (ADR-0436, and the device tests of 2026-12-18 below).

2026-12-22, review ([ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md) and [ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): `new ProjectileSystem(world[, excluded])`, `Gravity` and `Lifetime` optional. The system is registered to the collision **three times**, `addCollisionListener`, `addSolidContactListener` and `addTileContactListener`: a shot stopped by a solid, platform or pushable object or by a rigid body ends on it (`HIT_OBJECT`), where it could stay against it before. `addProjectileListener` replaces `addListener`, and no object is `World.NO_OBJECT`. `Level.findEntry(name)`, `getCheckpoints()` and `getExits()` give the places of a level, and `new LevelLoader(resources).load(key)` replaces `LevelReader.load`.

2026-12-22, review ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)): `new LevelProgress(level, entry, offset)` follows a level placed by `LevelChange`, its restart point in the world.

2026-12-23, follow-up of the review ([ADR-0485](../decisions/0485-one-clock-one-read-of-an-entry-and-the-levels-in-a-package-of-composition.md)): `LevelProgress` and `LevelOffset` are in the package `composition.level`. Editor impact: none.

## Acceptance criteria

- [x] Requirements covered (`REQ-STD-025`, `REQ-EDIT-014`).
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless examples, their rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Objects and behaviors" and "Editor" areas of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (the device tests `TraitsTest.testProjectiles`, `LevelTest.testPlaces` and `testProgress` on the API 26 emulator, 2026-12-18).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 510
phase: 6
modules: `traits`, `level`, `composition`, `examples`
requirements: REQ-STD-025, REQ-EDIT-014
batches: 1
done: 1 (2026-12-17, ADR-0428)
remaining: none
-->
