# ADR-0266 — Rigid bodies batch 6: the toppling stretch of Fox Hop

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: owner (the two points of the batch prompt, answered with the recommended option of each: decisions 1 and 2) and agent, under the delegation of rigid-bodies batch 6 (a showcase change over APIs already merged, no engine signature, `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-DYN-005`, `REQ-DOC-001`; keeps `REQ-DET-001` (on one machine)
- Open questions resolved: none; opened: none (no engine capability was missing)
- Supersedes / superseded by: none; uses the coexistence of [ADR-0257](0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md) and the props of [ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) as they are

## Context

Batch 6 of [`features/rigid-bodies.md`](../features/rigid-bodies.md), optional, shows the rigid bodies in a showcase game: a physics puzzle or crates that topple, the bodies created from the level data through `RigidBody.FACTORY`, the dynamics wired as in `PushCratesExample` (the dynamics at `3500` before the collision at `4000`, then `attach`), the solid tiles of the map as the `ShapeQuery` of the dynamics, and no engine change. The feature page leaves to the batch the game and the place, the fate of the pushable crate Fox Hop already has, how the level names its bodies, and how they are drawn and leave the level.

## Decision

1. **An optional toppling stretch of Fox Hop** (owner's answer, recommended option). Two places of the meadow level hold rigid bodies, neither needed to finish it: the fox can still jump every pit, so the design rules of the level and the bot of `LevelTest` are unchanged.
   - A column of three light crates (one meter, one kilogram each, x `131.5 m`), three meters before the pit in front of the pillars (columns 136 to 138): the fox running into it makes the bottom crate give way and the column fall, and pushes the crates into the pit, where they fall out of the level.
   - A new bottomless pit of three tiles (columns 165 to 167, its edges the open grass and dirt tiles of the other pits), and at its near edge a wooden post of `0.4 × 4.5 m`, density `40` (`72 kg`), friction `1`, leaning 6 degrees over the pit (angle `354`): the fox pushing its foot wakes it, it topples across the pit and lies on both edges, a bridge the fox crosses on; too heavy to be pushed into the pit once it lies.
2. **The pushable crate stays kinematic** (owner's answer, recommended option): the crate of role `PUSHABLE` at x `97` keeps the collision of ADR-0210; `PropTest` is unchanged.
3. **The bodies in the level data.** An object of type `body` of the object layer of `meadow.tmj` is a point, the center of a body (meters, Y up), whose string property `definition` names an object definition file `levels/<definition>.json` (format `lionengine.object`, the trait `lionengine:rigid-body` only). `Level` reads each file once when the level is read, through the resources of the game (at most 64 KiB; a missing file a `ResourceException`, an invalid one a `DefinitionException`), and keeps the placements in the order of the map. The two files are `post.json` and `light-crate.json`, made by hand, recorded in the `provenance.json` of the folder.
4. **The dynamics of each life.** The package-private `Physics` of the game, created by `Actors` with the world of each life through a static factory (the class data abstraction coupling of `Actors` being at its limit), registers `RigidBody`, adds a `DynamicsSystem` in its slot (`3500`) with the gravity of the game (`Tuning.GRAVITY`, `-42 m/s²`, the bodies falling as the fox does) and the solid tiles of the map as its `ShapeQuery`, attaches it to the collision system of the world (`attach`), and registers `RigidBody.FACTORY` under `lionengine:rigid-body` in a `TraitFactoryRegistry` of the world. Each definition is bound to that registry (`ObjectDefinition.read`) on its first use in the world, then creates the bodies; the stage adds them with the props at the start of each life, so a life lost resets them.
5. **Layers.** The bodies are in the layer of the props (`8`) with the mask of the fox, the monsters and the props (`11`): the fox and the walking monsters stand on them and push them, and the bodies meet each other; the coins and the hearts do not meet them, and the props of ADR-0210 neither (their mask leaves out their own layer).
6. **Asleep until touched.** Both definitions start asleep (`sleeping`), so the column and the leaning post stay still until a mover pushes them (the impulse of ADR-0257 wakes a body).
7. **Leaving the level.** A body whose center is below the depth of the pits (`Tuning.PIT_DEPTH`, `-1.5 m`) is removed by a system of the game right after the dynamics (slot `3501`); the removal is applied at the flush of the step.
8. **Drawing.** `View` draws each body after the props, at its position interpolated between the last two steps and turned at its angle of the last step, on the layer of the items: a square box as the crate tile scaled to its side, any other box as a beam, the board of the plank tile in pieces of one meter at most along its long side, as thick as its short side. A body of another shape is not drawn (the level has none).
9. **No player text.** The stretch adds no text: the strings files are unchanged.

## Options considered

### A new small puzzle level

Not chosen (owner's answer): one stretch of the existing level shows the bodies among the movers, monsters and props of a real game, with no new menu entry nor level selection.

### The pushable crate of Fox Hop as a rigid body

Not chosen (owner's answer): the kinematic crate shows the role `PUSHABLE` of ADR-0210, and a body is a box for the movers (`OQ-241`), so the game would lose nothing visible but the tests of that role.

### The bodies as Tiled shapes

The rectangle of a Tiled object would give the size of a box. Not chosen: a definition file holds every field of a body (density, friction, angle, sleep, layer, mask) through the factory the feature page names, and one file serves several placements.

### The default gravity of the dynamics

Not chosen: the bodies would fall four times slower than the fox and the monsters.

## Consequences

- Positive: a showcase game uses the rigid bodies with the kinematic movers of ADR-0257 in one world, read from definition files placed by the level. Measured once in the 4-processor cloud container of the batch (OpenJDK 25, 2026-12-08), the monsters removed: from x `128 m` the fox knocks the column over, the three crates end in the pit and are removed, and the fox jumps the pit and reaches x `141 m` in about 130 steps; from any start between x `149.5` and `160.6 m` the post lies at `270` degrees from about x `164.9` to `169.4 m`, its bottom on the ground at `2 m`, and the fox crosses the pit standing on it.
- Costs / constraints: the limits of `OQ-241` show in the game: the fox stands on the bounding box of a body (on the leaning post, on its highest corner), has no weight for the bodies, and pushes them along X only; a body pushed by a monster moves like one pushed by the fox. The determinism holds on one machine (`REQ-DET-001`).
- Impact on modules and APIs: no engine change. `lionengine-showcase` depends on `lionengine-dynamics`, and the Android showcase compiles it (`gameModules`). In the game: `Physics` (new), `Level.getBodies`, `getDefinition` and the record `BodyPlacement`, `Actors.getPhysics`, the drawing of `View`.
- Impact on tests and documentation (including Android/DEX compatibility): a type pattern in `instanceof` (verified on API 26, ADR-0044), `HashMap` (API 1); no new JDK API.

## Validation

`PhysicsTest` of the meadow (the bodies read from the level and created asleep at their places, a missing definition refused, the column knocked over and the crates removed in the pit, the post lying across its pit with the fox crossing on it, the same bits on two runs of both drives, a fallen body removed and the bodies created again for the next life), with `LevelTest`, `GameTest`, `StageTest` and `PropTest` unchanged and passing; reviewed in the pull request of rigid-bodies batch 6.
