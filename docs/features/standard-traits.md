# Standard traits and systems

The traits and systems every 2D game needs (position, movement, gravity, jump, collision, lifetime), built on `ecs` and `physics` only, and the model of the traits a game writes itself.

- State: Available
- Modules: `traits`, `physics`
- Requirements: `REQ-STD-001` to `REQ-STD-008`, `REQ-STD-010` to `REQ-STD-013`, `REQ-PHYS-001`, `REQ-TRAIT-001`, `REQ-TRAIT-002`, `REQ-RT-007`, `REQ-DEF-002`
- Decision records (the reasons, opened by number): ADR-0011, ADR-0030, ADR-0034, ADR-0080, ADR-0081, ADR-0082, ADR-0083, ADR-0084, ADR-0085, ADR-0136, ADR-0137, ADR-0157, ADR-0463, ADR-0471, ADR-0476, ADR-0489

## What it does

- Data-only traits an object carries, and one system per behavior, run in a fixed order at each step.
- Falling, landing, walking against tiles and jumping with a coyote time, a jump buffer and a variable height.
- Pairs of overlapping objects reported as enter and exit events, filtered by layers and masks; tile contacts by side.
- Objects created from definition files, by the factory of each trait.

The circles, rays, swept, solid and pushable objects and the tracks are in [`collision.md`](collision.md), the slopes and the solid sides in [`tile-map-extensions.md`](tile-map-extensions.md) and [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md), the steering in [`game-ai.md`](game-ai.md), `Depth` in [`two-and-a-half-d.md`](two-and-a-half-d.md), `Hanger` in [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md), `Projectile` in [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md).

## Rules

Units: meters (Y up), m/s, m/s², seconds, the step constant; every value is a `double`.

### Order of a step

| Slot | System | Role |
|---|---|---|
| `Integer.MIN_VALUE` | `TransformCaptureSystem`, `DepthCaptureSystem` | keep the state of the step start |
| 1000 | `JumpSystem` | |
| 2000 | `GravitySystem` | |
| 3000 | `MovementSystem` | |
| 3100, 3200 | `TrackSystem`, `HangSystem` | |
| 4000 | `CollisionSystem` | |
| 4500 | `ProjectileSystem` | |
| 5000 | `LifetimeSystem` | |

- The flush that ends the step applies the structural changes. Game systems take the slots between: input and intent below 1000, decisions that set velocities from 1000 to 2000, reactions to collisions from 4000 to 5000, bookkeeping after 5000 (ADR-0034).
- A system is created from its world, `new MovementSystem(world)`, and added to that world only. The game registers its trait types first: a required type missing is an `IllegalStateException`, an optional one (`Movable` and `Jumpable` for `CollisionSystem`) registered later is not seen.
- Each system takes, as an option, trait types that its query excludes, none by default: the objects that carry them are skipped, the network proxies for example (`REQ-STD-011`). `getQuery()` gives the objects it processes.
- An object that lacks a trait of the query of a system is skipped by it.

### `Transformable` and the capture

- Position of the center, full width and height, previous position; all `0` in the reset state. A size that is negative or not finite is refused, and nothing is changed.
- `TransformCaptureSystem` copies the position of every `Transformable` into its previous position. `getX(alpha)` and `getY(alpha)` interpolate between the two for a frame.
- `place(x, y)` sets the position and the previous one: the way to create or teleport an object. `setPosition` moves only the position. A position that is not finite is refused.

### `Movable` and `MovementSystem`

- Velocity (reset `0`) and maximum speed (reset `Double.POSITIVE_INFINITY`, no limit). A velocity that is not finite, a maximum speed negative or not a number are refused.
- The system first clamps the magnitude of the velocity to the maximum speed, the direction kept, then adds `velocity * stepSeconds` to the position.

### `Gravity` and `GravitySystem`

- Vertical acceleration (reset `0`, negative pulls down, finite) and terminal velocity, a magnitude (reset `Double.POSITIVE_INFINITY`; negative or not a number is refused).
- The system adds `acceleration * stepSeconds` to the vertical velocity of a `Movable`, never past the terminal velocity in the direction of the acceleration. A velocity already beyond it is kept, neither cut nor increased. The horizontal velocity does not change.

### `Jumpable` and `JumpSystem`

- Impulse (m/s, reset `0`), coyote time and jump buffer (s, default `0.1` each), cut factor in `[0, 1]` (default `0.5`), variable height (off by default); a negative or non-finite value is refused.
- The game writes the state of its jump action at each step with `setJumpHeld`, in a system below 1000: `traits` knows no input. The system finds the press and the release itself, so holding the jump does not jump again on landing.
- A press requests a jump at once and sets the buffer time remaining to the jump buffer; without a press the buffer counts down and requests a jump while above `0`. The coyote time remaining is set to the coyote time at each step seen grounded, and counts down otherwise. Neither goes below `0`; both are readable.
- A requested jump is applied when the object is grounded or the coyote time remaining is above `0`: the vertical velocity becomes the impulse, `grounded` is cleared and both times are set to `0`, so there is no double jump. A buffered press jumps at the step after the landing.
- With the variable height, a release while the vertical velocity is above `0` multiplies it by the cut factor, once per jump. A release, or a step that sees the object no longer rising, ends the jump that can be cut.
- `grounded` is written by the push-out; a game may write it too.

### `Collidable` and the pairs

- A box (width, height, offset of its center from the position, in meters) or a circle, a layer and a mask (`int` bit sets, 32 layers), a trigger flag, a swept flag and a role. Reset state: a box of size `0`, offset `(0, 0)`, layer `Collidable.DEFAULT_LAYER` (`1`), mask `Collidable.ALL_LAYERS` (`-1`), not a trigger, not swept, role `NONE`. A size negative or not finite and an offset not finite are refused.
- `CollisionSystem` keeps the pairs of objects whose masks each include the layer of the other and whose shapes overlap. The overlap is strict: shapes that only touch do not overlap.
- After the push-out of its step, it reports to its `CollisionListener`s every pair that stopped overlapping, then every pair that started, each in ascending `(objectA, objectB)` with `objectA < objectB`. The pairs of the step are read with `getPairCount()`, `getObjectA` and `getObjectB`.
- Triggers are in the pairs and block nothing. A pair moves nothing: only the roles do.
- An object that leaves the query (removed, a trait removed, an excluded trait added) leaves its pairs at the next step of the system, its ID stale if it was removed.
- Listeners run inside the step: they may change traits and record structural changes. A listener added or removed during a delivery counts from the next event. `null` or a listener already added is refused.
- Broad phase: a uniform grid whose cell size is given per world, `BroadPhase.DEFAULT_CELL_SIZE` (2 m) by default.

### Push-out of the tiles and `grounded`

The first part of the step of `CollisionSystem`, so the pairs see the pushed positions.

- `setTiles(tiles)` gives the tiles from the next step: a `TileMap` (its solid shapes, platforms, slopes and sides at once) or any `ShapeQuery` of solid shapes; `null` for none. A game with several maps gives one query over them. Without the type `Movable` registered when the system was created, giving tiles is an `IllegalStateException`.
- Pushed: the objects that have a `Transformable`, a `Collidable` that is not a trigger, a `Movable` and no excluded type (`getTileQuery()`). The tiles have no layer.
- From the displacement since the previous position: an X pass with the box at the end X and the previous Y, then a Y pass at the X found. Moving right, the box stops at the left of the leftmost shape it overlaps; moving down, on the highest one; the same for the other two directions. An axis without displacement has no pass, but an object standing on a slope stays on it.
- A solid shape stops the box whatever side it was on: a mover that starts its step inside one is put out against its move. The two other kinds stop only a mover that was beyond them at its previous position, within `1e-6` m, and never push one that is already inside.
  - A one-way platform acts in the Y pass down only, for a bottom that was at or above its top: it is crossed from below and from the sides.
  - A sided cell ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md)) stops by its solid sides only: its left one a mover moving right, its right one a mover moving left, its bottom one a mover moving up, its top one as a platform does.
- The box ends exactly touching the shape. The velocity component into the shape is set to `0`; one that points away is kept.
- A `Jumpable` is grounded when the Y pass put the object on something, and not grounded otherwise. An object at rest without displacement is therefore not grounded: give it a `Gravity`.
- The X pass at the previous Y keeps a walker from catching on the seams between floor tiles. A shape that enters the rows of the mover by at most `1e-6` m at its top or bottom is no wall, one that enters its columns by at most `1e-6` m at its left or right neither holds nor stops it (ADR-0476, ADR-0489).
- Speed: an object that is not swept must move less than half of the smallest box, its own or a tile, per step. With 1 m tiles and a box of 0.5 m, that is 0.25 m per step, 15 m/s at 60 steps per second; bound it with the maximum speed or a terminal velocity.

### Contacts

- `addTileContactListener`: each side of a mover that a tile stopped is reported with `MoverSide` (`LEFT`, `RIGHT`, `FLOOR`, `CEILING`) and the shape at that bound, the nearest to the center of the mover when several share it. A platform is a `FLOOR` contact. The box given is valid during the call only.
- `ContactSide.of(first, firstBox, second, secondBox, tolerance)` tells from which side an object met another one, from their boxes at the previous step: `ABOVE` and `BELOW` are tested first, then `LEFT`, `RIGHT`, else `INSIDE`. A corner counts as a landing. The tolerance is in meters, zero or positive. The collision keeps no side per pair.

### `Lifetime` and `LifetimeSystem`

- The duration (s) is the time left, counted down in place; reset `Double.POSITIVE_INFINITY`, which never expires; negative or not a number is refused.
- At or under `0`, the system requests `World.remove`, applied by the flush of the step: the systems after 5000 still see the object. An object of duration `d` lives about `ceil(d / step)` steps, one more when the subtraction leaves a remainder.

### `physics`

- `Box`: center, full width and height, finite, a size zero or positive. The overlap test is `minA < maxB && minB < maxA` on both axes.
- `ShapeQuery.query(area, results)` writes the shapes that overlap the area strictly into the boxes of the caller and returns their count, even beyond the buffer. It allocates and keeps nothing.
- `BroadPhase(cellSize, capacity)`: an unbounded hashed grid over boxes without any ECS type. `clear`, `add`, `findPairs`, then `getFirst(pair) < getSecond(pair)`, each pair once. The tables double when needed and never shrink; at most `BroadPhase.MAX_ENTRIES` (`2^30`) cell entries.

### A trait of a game

A game writes its traits the same way: a data-only class with a `TYPE` constant and a documented reset state, a system created from the world with optional excluded types, its query exposed, no allocation per step, a slot of the game ranges. The recipe is "Recipe: a game-defined trait and system" in [`../game-development-guide.md`](../game-development-guide.md), the example `PatrolExample`.

## API

Modules `traits` and `physics`; signatures: [`lionengine-traits.txt`](../agent-pack/api/lionengine-traits.txt), [`lionengine-physics.txt`](../agent-pack/api/lionengine-physics.txt).

| Type | Example |
|---|---|
| `Transformable`, `TransformCaptureSystem`, `Movable`, `MovementSystem` | `MovementExample` |
| `Gravity`, `GravitySystem`, `Lifetime`, `LifetimeSystem` | `FallExample` |
| `Collidable`, `CollisionSystem`, `CollisionListener` | `CollisionExample` |
| push-out: `ShapeQuery`, `setTiles` | `LandingExample` |
| `Jumpable`, `JumpSystem` | `JumpExample` |
| `TileContactListener`, `MoverSide` | `BlockHitExample` |
| `ContactSide` | `StompExample` |
| the whole pipeline | `PipelineExample` |
| `StandardTraits`, the factories | `HeroDefinitionExample` |

Each trait has the constants `TYPE` (registered in a world), `ID` and `FACTORY`.

## Files and formats

In an object definition file ([`ecs.md`](ecs.md)), the traits are named `lionengine:transformable`, `lionengine:movable`, `lionengine:gravity`, `lionengine:jumpable`, `lionengine:collidable` and `lionengine:lifetime`. `StandardTraits.register(registry)` registers their factories, those of `lionengine:steerer`, `lionengine:depth`, `lionengine:track-rider`, `lionengine:hanger` and `lionengine:projectile`, and the trait types the world does not have.

| Trait | Parameters (default) |
|---|---|
| `lionengine:transformable` | `x`, `y`, `width`, `height` (`0`; sizes zero or positive) |
| `lionengine:movable` | `velocityX`, `velocityY` (`0`), `maxSpeed` (no limit) |
| `lionengine:gravity` | `acceleration` (required), `terminalVelocity` (no limit) |
| `lionengine:jumpable` | `impulse` (required), `coyoteTime` (`0.1`), `jumpBuffer` (`0.1`), `cutFactor` (`0.5`), `variableHeight` (`false`) |
| `lionengine:collidable` | `width` and `height`, or `radius` (one of the two shapes required), `offsetX`, `offsetY` (`0`), `layer` (`1`), `mask` (`-1`), `trigger` (`false`), `swept` (`false`), `role` (`none`, `solid`, `platform`, `pushable`; `none`) |
| `lionengine:lifetime` | `duration` (required) |

- A parameter is configuration only: the previous position, `grounded`, the jump held flag and the times remaining are not parameters, and an unread parameter is refused. A created `Transformable` starts with its previous position equal to its position.
- The ranges are those of the setters, checked when the file is read: a `DefinitionException` names the trait and the parameter.

## Lifecycle and threads

- Runtime thread only, no singleton. The traits are pooled by the world and reset to the states above.
- No system allocates per step once its buffers fit the busiest step; `CollisionSystem` starts at the trait capacity of the world and doubles when a step needs more.
- Memory per instance on the desktop JVM: `Transformable` 64 bytes, `Movable` 40, `Gravity` 32, `Lifetime` 24, `Collidable` 72, `Jumpable` 72.
- `traits` depends on `ecs`, `physics` and `core`, `physics` on `core`: no rendering, input or tile map; the tiles come through the contracts of `physics`. No trait names a system, no system names another one.
- The results depend only on the traits, the shapes and the IDs, never on the order of a query, the rendering or the platform.

## Platforms

Pure arithmetic, no reflection, no `java.awt`: the same on the desktop and on Android.

## Editor impact

Each factory declares its parameters in a schema, so the editor shows and checks them in the panels of an object ([`object-editors.md`](object-editors.md), [`parameter-schemas.md`](parameter-schemas.md)). A new parameter of a trait is declared there.

## Tests

- One suite per trait, per system and per factory (`TraitFactoryContract`), at 30, 60 and 120 steps per second; `TileCollisionTest`, `PushOutRoundingTest`, `TileContactTest` and `ContactSideTest` for the push-out and the contacts; `CollisionSystemTest` and `BroadPhaseTest` against a brute-force reference.
- `ShapeQueryContract`, in the test JAR of `physics`: bound by every implementation, the tile map included.
- `PipelineExampleTest`: the whole pipeline driven by the game loop with a controllable clock, the same state at display rates of 30, 60 and 144 Hz.
- `TraitDependencyTest`: the dependency rules above, on the declared signatures. `TraitsSchemaContractTest`: the schemas against what the factories read.
- `MovementAllocationTest`, `GravityLifetimeAllocationTest`, `CollisionAllocationTest`, `TileCollisionAllocationTest`, `JumpAllocationTest`, `BroadPhaseAllocationTest`: under 1 KiB over 1,000 steps of 1,000 objects. `TraitMemoryTest`: the bytes per instance.
- `StepBenchmarkTest` (tag `benchmark`, `mvn -B -pl lionengine-traits -am verify -Pbenchmark`): the scenes of [`../testing.md`](../testing.md), "Measured budgets".
- On an Android device or emulator: `TraitsTest` and `PhysicsTest` of `android/verification`.

## Not done

- The further standard traits of `REQ-STD-009`: controller intent, render link, tag, friction, health, parent link.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 150
-->
