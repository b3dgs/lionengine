# Projectiles, checkpoints, entries and exits of a level

Shots that fly straight or aimed at a point and end on what they hit with an effect, the entries, checkpoints and exits of a level file, and the progress of a character through them.

- State: Available
- Modules: `traits`, `level`, `composition`, `examples`
- Requirements: `REQ-STD-025`, `REQ-EDIT-014`
- Decision records (the reasons, opened by number): ADR-0011, ADR-0024, ADR-0210, ADR-0331, ADR-0333, ADR-0380, ADR-0383, ADR-0428, ADR-0436, ADR-0462, ADR-0463, ADR-0467, ADR-0485

## What it does

- Fires a shot along a direction or at a point, falling or not, that ends on an object, on a tile or at the end of its life. The end is reported with the id of the effect the game creates there.
- A level file names where a character starts or arrives (entries), where it comes back after a loss (checkpoints) and where it leaves for another level (exits).
- Follows a character through a level: the farthest checkpoint crossed, the restart point, the exit entered.

## Rules

### The projectile

- The trait `Projectile` holds data only: its speed, whether it is aimed, whether the tiles end it, and the id of its effect. The rest comes from the standard traits beside it: the gravity from `Gravity`, the life from `Lifetime` (both optional), the box, the layer and the mask from a swept `Collidable`.
- `new ProjectileSystem(world)`, or with the traits it excludes. Its slot is `4500`, between `CollisionSystem` (`4000`) and `LifetimeSystem` (`5000`).
- The game registers the system to the collision three times: `addCollisionListener` (the objects it overlaps), `addSolidContactListener` (the solid, platform and pushable objects and the rigid bodies that stop it) and `addTileContactListener` (the tiles). Without the second, a shot stopped by a solid object stays against it (ADR-0463).
- A projectile that tiles or solid objects end has a `Collidable` that is not a trigger. One that the tiles do not end is still stopped by them, as any mover.

### Firing

- `fire(id, dx, dy)` gives the speed along the direction, normalized.
- `aim(id, x, y)` shoots from the position of the projectile at the point:
  - not aimed, or without gravity: the speed straight at the point;
  - aimed under a gravity: the lower of the two arcs at its speed that pass through the point; out of reach, the arc of 45 degrees toward it; straight above and out of reach, straight up against the gravity. A gravity that points up mirrors the same rules.
- The arc is that of a constant acceleration; the steps follow it within the error of their integration. `Movable.getMaxSpeed()` must allow the speed.
- Refused: an object without `Transformable`, `Movable` or `Projectile` (`IllegalArgumentException`), a direction that is zero or not finite (`IllegalArgumentException`), a speed not set (`IllegalStateException`).

### The end

- Checked at each step after the collision, at most once per projectile, the first of:
  1. `HIT_OBJECT`: an enter pair of the step with an object, or a contact with a solid, platform or pushable object or a rigid body that stopped it; of several, the lowest ID;
  2. `HIT_TILE`: a contact with a solid tile, when `hitsTiles`;
  3. `EXPIRED`: its lifetime ends in this step.
- `ProjectileListener.onEnd(projectile, end, x, y, other, effect)` gives the position at the end, the object hit or `World.NO_OBJECT`, and the effect id or `null`. The listeners are called in ascending ID of the projectiles; the projectile is then removed, at the flush that ends the step.
- The game creates the effect and applies the damage.

### Progress through a level

- `new LevelProgress(level, entry)`, with a `LevelOffset` when the level is not at the origin of the world: the entry the character arrived by. An unknown entry is an `IllegalArgumentException`.
- `update(box)` once per step with the box of the character, in the world:
  - `getReached()`: the checkpoint reached in this update, else `null`. It is the one of the highest order among those overlapped whose order is above the kept one; it is then kept. Walking back over a lower one changes nothing.
  - `getExit()`: the first exit, in the order of the file, the box overlaps, given at each update while overlapped, else `null`. The game or the streaming of the levels ([`level-streaming.md`](level-streaming.md)) performs the transition.
- `getRestartX()`, `getRestartY()`: the restart point of the kept checkpoint, else the point of the entry, in the world.
- `getOrder()` gives the order of the kept checkpoint, `NO_ORDER` (`-1`) for none; `setOrder(order)` restores a save. An order the level does not have is an `IllegalArgumentException`.

## API

Signatures: [`lionengine-traits.txt`](../agent-pack/api/lionengine-traits.txt), [`lionengine-level.txt`](../agent-pack/api/lionengine-level.txt), [`lionengine-composition.txt`](../agent-pack/api/lionengine-composition.txt).

| Type | Module | Role | Example |
|---|---|---|---|
| `Projectile`, `ProjectileSystem` | `traits` | the trait; firing and ends | `ProjectileExample` |
| `ProjectileListener`, `ProjectileEnd` | `traits` | the end of a shot and its reason | `ProjectileExample` |
| `LevelEntry`, `LevelCheckpoint`, `LevelExit`, `LevelArea`, `Transition` | `level` | the places of a level, records of an `ObjectLayer` | `CheckpointExample` |
| `Level.findEntry`, `getEntries`, `getCheckpoints`, `getExits` | `level` | the places of every object layer, in the order of the file | `CheckpointExample` |
| `LevelProgress`, `LevelOffset` | `composition`, package `composition.level` | the progress of a character | `CheckpointExample` |

## Files and formats

### The trait `lionengine:projectile`

| Parameter | Default | Meaning |
|---|---|---|
| `speed` | required | meters per second, above `0` |
| `aimed` | `false` | aimed at a point: the arc under its gravity |
| `hitsTiles` | `true` | a contact with a solid tile ends it |
| `effect` | none | id of the effect the game creates at the end, not empty |

### The places of a level

An object layer of `lionengine.level`, version `1`, has three optional lists beside its `objects` and `shapes`, in meters, Y up. An area is `[x, y, width, height]`: its bottom-left corner and its size, positive.

| List | Members |
|---|---|
| `entries` | `name` (1 to 64 characters, unique in the level), `point` `[x, y]` |
| `checkpoints` | `name`, `area`, `restart` `[x, y]`, `order` (a whole number, at least `0`, unique in the level) |
| `exits` | `name`, `area`, `level` (the resource key of the target, possibly the level itself), `entry` (an entry of the target), `transition` (`CUT`, `FADE` or `SEAMLESS`, default `FADE`) |

- `new LevelLoader(resources).load(key)` checks the links of the exits: `Target level cannot be read: <key> (<cause>)` and `Target level has no entry <name>: <key>` are refused at the place of the exit. It reads the entries of a target only, once per target, so levels that link to each other are read without a loop. `LevelReader.read` reads one level alone and checks no link (ADR-0462).
- Also refused, with the file, the line and the field: `Entry name given twice: <name>`, `Checkpoint order given twice: <order>`, `Size of an area not positive: <area>`, an unknown transition.
- The writer writes the lists in the order of the file, each only when it is not empty, without a `transition` of `FADE`.

## Lifecycle and threads

- Runtime thread for the system and the progress, which own nothing to close; a step allocates nothing in steady state.
- The ends depend only on the pairs, the contacts and the IDs, so they are deterministic.

## Platforms

The same on the desktop and on Android; the aim uses square roots only.

## Editor impact

- `lionengine:projectile` is registered in the editor with its schema.
- The entries, checkpoints and exits are in the schema of `lionengine.level`, exported by `schema` and checked by `validate`. The level tab shows and edits them ([`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md)), the stage map reads the exits, and the debug drawing shows them ([`debug-tiles-and-markers.md`](debug-tiles-and-markers.md)).

## Tests

- `ProjectileTest`, `ProjectileFactoryContractTest`, `ProjectileAimTest`, `ProjectileSystemTest`, `ProjectileSolidTest`, `ProjectileAllocationTest` (`traits`): the parameters, the aim, each end and their priority, the order of the reports, no allocation.
- `LevelPlacesTest` (`level`): the lists read, written and read again, each refusal, two levels that link to each other.
- `LevelProgressTest` (`composition`): the farthest checkpoint kept, the exits, the restart point, the order restored, an offset.
- `ProjectileExampleTest`, `CheckpointExampleTest` (`examples`).
- On an Android device or emulator: `TraitsTest` and `LevelTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- Homing shots, shots that pierce several targets or bounce.
- A condition on an exit (a key): the game decides whether an exit it entered opens.
- The save of the progress: the game saves the order of its checkpoint ([`save-data.md`](save-data.md)).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 510
-->
