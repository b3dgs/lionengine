# Feature: particles (emitters, pooled, data-driven)

**Status: VALIDATED** (written on 2026-12-06 from rank 3 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; owner answers of 2026-12-06 to `OQ-217`: the recommended option of each of the four points; [ADR-0211](../decisions/0211-particle-emitters-in-graphics.md) ACCEPTED, `REQ-PART-001` to `REQ-PART-004` VALIDATED).

- Owner: project owner
- Roadmap phase: before Phase 6 (every game draws sparks, smoke or dust; [`../roadmap.md`](../roadmap.md))
- Affected modules: `graphics`, `examples`; `showcase` in batch 3
- Requirements: `REQ-PART-001` to `REQ-PART-004`; keeps `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-DEF-001`, `REQ-DET-003`, `REQ-LOOP-004`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0013`](../decisions/0013-world-coordinates-and-angles.md) (meters, Y up, degrees), [`ADR-0017`](../decisions/0017-fixed-step-game-loop.md) (the step and the interpolation), [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md) (render commands), [`ADR-0029`](../decisions/0029-camera-details-view-transform-follow-shake-zoom.md) (the view transform), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (errors of definition files, batch 2), [`ADR-0194`](../decisions/0194-tweens-timers-and-easing-in-core.md) (`Easing`), [`ADR-0196`](../decisions/0196-blend-modes-of-render-command-entries.md) (blend modes); [`ADR-0211`](../decisions/0211-particle-emitters-in-graphics.md) (ACCEPTED)
- Open questions involved: none open; `OQ-217` (points 1 to 4) resolved on 2026-12-06, the recommended option of each point

## Objective

Let a game draw many short-lived images that move by themselves: the sparks of a hit, the smoke of a fire, dust under a foot, rain, embers, magic. Before this page, each showcase game wrote its own fixed pool of effects (`hollow.Effects`, `meadow.Effects`, the drops of `hollow.app.Weather`).

## Out of scope

Particles that collide with the world or with each other; particles as ECS objects or replicated over the network (client-only effects, ADR-0038); sub-emitters (a particle that emits); trails and ribbons; particles drawn on the GPU by a shader; an editor (the particle tab of the desktop editor came later, [`desktop-editor.md`](desktop-editor.md)); attractors and forces beyond one constant acceleration and a drag; a particle reading a curve of more than two keys (one `Easing` between a start and an end value).

## Expected behavior

- **Placement** (ADR-0211 decision 1). `ParticleEmitter`, `ParticleDefinition`, `ParticleDefinitionBuilder`, `ParticleRange`, `ParticleArea` and `ParticleFrames` in the root package of `graphics`. Plain objects owned, updated and drawn by the game, runtime thread only; no callback.
- **Pool** (`REQ-PART-001`, decision 3). A capacity fixed at creation, parallel arrays of primitives, no allocation after the constructor. A particle asked for while the pool is full is dropped and counted (`getDropped()`). The particles alive keep their order, the oldest first, which is the drawing order (decision 8).
- **Emission** (`REQ-PART-002`). `burst(n)` adds `n` particles at once; between `start()` and `stop()` each update adds the whole particles of the rate times its seconds and carries the fraction (`stop()` drops it). A new particle appears in the area around the emitter position (point, rectangle or ellipse of the width and height, uniform), leaves at the direction within the spread, and draws its values from the ranges of the definition with the `RandomSource` of the game, in the order of decision 6: the same seed, calls and steps give the same particles on every platform.
- **Motion** (`REQ-PART-002`, decision 7). Meters, Y up. `update(seconds)` with the seconds of the update step times the time scale: the age grows and the particle is removed once it reaches its life; otherwise the gravity is added to the velocity, the drag divides it by `1 + drag * seconds`, the position and the rotation advance. Moving the emitter moves the next particles only.
- **Appearance and drawing** (`REQ-PART-003`, decision 9). `render(commands, scale, offsetX, offsetY, alpha)` adds one entry per particle at `x * scale + offsetX`, `offsetY - y * scale` (`getScale()`, `getOffsetX()` and `getOffsetY()` of the `CameraView` of the frame, ADR-0484; `graphics` does not depend on `camera`, so it takes the numbers and not the reader), the position and the rotation interpolated with the alpha of the loop; the size (the width in meters), the color and the opacity go from their start to their end along the `Easing` of the definition over `age / life`, clamped; a particle of size or opacity `0` adds nothing; the blend mode of the definition and the layer of the emitter.
- **Image** (decision 11). A white pixel owned by the emitter (squares of their color) or the cells of a `SpriteSheet` from the first to the last frame of the definition, one drawn at random and kept (`RANDOM`) or in order over the life (`LIFE`).
- **Defaults** (decision 12): no rate, a point, every direction, `1` m/s, `1` s, no gravity or drag, `0.25` m, white and opaque, `LINEAR`, no rotation, frame `0`, `NORMAL`, layer `0`.
- **Definition files** (`REQ-PART-004`, batch 2). `"format": "lionengine.particles"`, one definition per file, every field of the builder optional with its default, each mistake reported with the file, the line and the field (`DefinitionException`, ADR-0032); the field names and the loader are those of [ADR-0214](../decisions/0214-particle-definition-files.md) (batch 2).

## Envisaged APIs / contracts

Batch 1 (delivered): `new ParticleDefinitionBuilder()` with `rate`, `area`, `direction`, `speed`, `life`, `gravity`, `drag`, `size`, `color`, `opacity`, `easing`, `rotation`, `frames`, `blend`, then `build()`; `ParticleRange(min, max)` and `ParticleRange.of(value)`; `new ParticleEmitter(definition, capacity, random, textures | sheet)` with `setPosition`, `setLayer`, `setDefinition` (since the in-game editor), `start`, `stop`, `burst`, `update`, `clear`, `render`, `getCount`, `getCapacity`, `getDropped`, `close`. Batch 2 (delivered): `new ParticleLoader(resources).load(key)`, or `new ParticleLoader(resources, reader)`, in `graphics`, returning a `ParticleDefinition` ([ADR-0214](../decisions/0214-particle-definition-files.md)).

## Batches (order)

1. **The emitter and its definition in code** (`REQ-PART-001` to `REQ-PART-003`). Depends on: nothing. Done on 2026-12-06.
2. **Definition files** (`REQ-PART-004`). A loader of `"format": "lionengine.particles"` files in `graphics`, every field of the builder, errors by file, line and field. Depends on: batch 1. Done on 2026-12-06 (ADR-0214). Read: this page; ADR-0211; ADR-0032; `SheetLoader`, `FontLoader` and their tests; `ParticleDefinitionBuilder`. Acceptance: a file with every field gives the definition built in code; a missing field gives its default; each wrong field, kind or range is reported with its line and name; an example reading a file. Model Sonnet, effort `medium`.
3. **A showcase game uses particles** (`showcase`). Star Moth (sparks of a hit, additive) or Grim Hollow (blood, bone shards and splinters in place of `hollow.Effects`), its own definition files; the game tests pass. Depends on: batch 2. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

The game owns each emitter: it creates it, moves it, updates it in its update step, draws it in its render phase and closes it with its scene (the white pixel texture is released by `close()`). A sheet stays owned by its acquirer. Runtime thread only (ADR-0018). The random source is owned by the game, which may share it between emitters: the order of their calls is then part of the sequence.

## Units and Android/DEX compatibility

Meters, seconds, degrees counter-clockwise, Y up; pixels only in the view transform values. `double` for the state, `float` at the render boundary (ADR-0014). Only arrays, `java.lang.Math` (`sqrt`, `floor`, `round`, `clamp`, `min`, `max`) and `Angles` of `core` (the sine and the cosine of an angle in degrees over `EighthTurn`, without the array of `StrictMath`, [ADR-0292](../decisions/0292-a-sine-and-a-cosine-of-an-eighth-of-a-turn-that-never-allocate.md)): nothing new to verify on Android.

## Dependencies

None: `graphics` already depends on `core` (`RandomSource`, `Easing`) and `render-api` (`CommandBuffer`, `TextureStore`, `BlendMode`).

## Tests

- Unit tests: `ParticleRangeTest`, `ParticleDefinitionBuilderTest` (defaults, each setter, each refusal), `AnglesTest` of `core` (agreement with `Math`, the octants, no allocation), `ParticleEmitterTest` (pool and dropped, bursts and rate with carry, motion, life and order, interpolation, curves and clamps, frames of a sheet, areas, the same particles for the same seed, refusals, close, no allocation).
- Contract tests: none (one implementation).
- Integration tests: `ParticleExampleTest` (the example drawn through a recording backend).
- Platform/performance tests: the allocation tests with `AllocationMeasure.steadyState`; drawing goes through the blend modes already covered by the renderer contract and the parity tests.

## State

Specified and decided on 2026-12-06 (`OQ-217`, ADR-0211); each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1 (2026-12-06), the emitter and its definition in code** (ADR-0211 decisions 6 to 12 are its details): `ParticleEmitter`, `ParticleDefinition`, `ParticleDefinitionBuilder`, `ParticleRange`, `ParticleArea`, `ParticleFrames` and the package-private `ParticleAngles` (the sines and cosines) and `ParticlePool` (the arrays of the particles) in `graphics`; the headless example `ParticleExample` (`examples.graphics`, sparks of a hit and the smoke of a fire); the tests listed above. Details left to the batch: `getDropped()` counts since the creation (a `clear()` keeps it); `clear()` keeps the emitter emitting; `stop()` drops the carried fraction; a burst refuses a negative count; `render` refuses a scale that is not positive and finite, an offset that is not finite and an alpha outside `[0, 1]`; the ellipse of a `CIRCLE` area is uniform over its surface (the square root of a fraction for the radius); a released sheet makes `render` throw `IllegalStateException` even when no particle is alive.
- **Batch 2 (2026-12-06), definition files** ([ADR-0214](../decisions/0214-particle-definition-files.md)): `ParticleLoader` (public, static `load`) and the package-private `ParticleDefinitionFile` and `ParticleFields` in `graphics`; the headless example `ParticleLoaderExample` (`examples.graphics`, the sparks of `ParticleExample` as a file, and a broken file); `ParticleLoaderTest` and `ParticleLoaderExampleTest`. Field names are those of the builder; a refusal of the builder on a group is located at the group; every member optional with its default. The use in a showcase game is batch 3.
- **Batch 3 (2026-12-07), Star Moth uses particles** (no new ADR; ADR-0211 decisions 2, 3 and 9): `nebula.app.Particles` owns one `ParticleEmitter` (256 particles, white pixel, a `RandomSource` of its own so the waves are unchanged, layer 8, advanced by the update steps so a slow motion slows it and a pause stops it) built with `ParticleLoader` from the definition file `particles/hit.json` (additive, 10 particles per hit, `QUAD_OUT`, yellow to red, fading). `Stage` reports the place of each bolt that hit a foe (`getHitCount`, `getHitX`, `getHitY`) and `View` throws and draws the sparks over the explosions. `GameTest.testSparks` checks the additive entries on their layer and their end. The folder `particles/` has its own `provenance.json`. No module list changed, so `android/showcase/build.gradle.kts` needed no edit.
- **Batch 3 (2026-12-07), Grim Hollow uses particles too** (no new ADR; ADR-0211 decisions 2, 3 and 9): `hollow.app.Particles` owns three emitters (blood, bone shards and splinters, 128 particles each, white pixel, one `RandomSource` of its own so the hunt is unchanged, the effect layer), each built with `ParticleLoader` from `particles/blood.json`, `bones.json` and `wood.json`. `Battle` tells each blow and each broken barrel to the headless list `Splashes` (emptied at each step, so `Stage` and the rules stay free of images); `PlayScene` throws the particles after each step, so a pause stops them. `hollow.Effects` keeps only the two animated sprites (the trail of a swing and the flames); the blood, bones and wood animations of `sheets/effects.json` are no longer used and stay in the sheet. `GameTest.testBlood`, `SplashesTest`, `BattleTest` and `EffectsTest` cover it.
- **Star Moth, engine glow and shards (2026-12-07, no new ADR)**: `nebula.app.Particles` owns one more emitter for the trail built from `particles/trail.json` (soft additive motes that drift back from the moth, 96 at most, 40 per second with the fraction carried from a step to the next, none once the moth is lost, drawn under the moth) and `nebula.app.Particles` owns one emitter for the debris built from `particles/debris.json` (grey and brown spinning shards, 256 at most, thrown at the place of each explosion in proportion to its size, 5 per meter and 24 at most, drawn with the explosions). Both have a `RandomSource` of their own, so the waves are unchanged, and are advanced by the update steps. `nebula.app.Particles` keeps them with the hit emitter and `View` goes through it. `GameTest.testTrail` and `GameTest.testDebris` check them. The look is untuned: it was never rendered.
- **Grim Hollow, smoke and embers of the fires (2026-12-07, no new ADR)**: `hollow.app.Particles` owns two emitters for the smoke and the embers built from `particles/smoke.json` (grey puffs that rise, swell and fade, normal blend) and `particles/embers.json` (small glowing sparks, additive). Each fire within 16 m of the soldier keeps its own fraction of a particle and emits at a fixed rate (5 puffs and 3 embers per second) from the top of its flames, so the rate holds whatever the step; a pause stops them. `GameTest.testFumes` covers it.
- **Grim Hollow, rain splashes (2026-12-07, no new ADR)**: `hollow.app.Particles` owns one emitter for the rain splashes built from `particles/rain.json` (tiny droplets that spring up and fall back, 160 at most), whose rectangle area is a little larger than the frame and is centered on the camera each step. The rain of `Weather` (`0` to `1`) sets the splashes per second (70 under the heaviest rain), the fraction of a splash being carried; no rain, no splash. A pause stops them. `GameTest.testRainSplashes` covers it.
- **Grim Hollow, dust under the feet (2026-12-07, no new ADR)**: `hollow.app.Particles` owns one emitter for the dust built from `particles/dust.json` (small tan puffs that swell and fade, 96 at most, drawn on the layer of the things so they stay under the soldier). Puffs appear at the feet in proportion to the distance walked in the step (3 puffs per meter), so a run kicks up more dust per second than a walk and a standing soldier none; the fraction is carried. A pause stops them. `GameTest.testDust` covers it.

- **In-game editor batch 2 (2026-12-11, no new ADR; [`in-game-editor.md`](in-game-editor.md), `REQ-EDIT-004`)**: `ParticleEmitter.setDefinition(ParticleDefinition)`. The next update emits at the rate of the new definition (the carried fraction, the capacity, the position, the layer, the random source, the image and the emitting state are kept); each particle alive keeps the values drawn when it appeared (position, velocity, age, life, sizes, rotation, spin, frame). Decided (owner decision of 2026-12-11, kept simple: not a problem for the editor): what the emitter reads from the definition at each update or drawing (gravity, drag, colors, opacities, easing, blend mode, the choice of frames) follows the new definition for the living particles too, since the pool keeps no copy of it; no copy is kept per particle. Refused with `IllegalArgumentException`: a `null` definition and a definition whose first or last frame differs from the emitter's (its table of frames is built once from them), the emitter left as it was; `IllegalStateException` once closed. `ParticleEmitterTest.testSetDefinitionRate`, `testSetDefinitionKeepsLiving`, `testSetDefinitionRefused`, `testSetDefinitionNoAllocation`.
- **In-game editor, basic particle parameters (2026-12-11, no new ADR; [`in-game-editor.md`](in-game-editor.md), `REQ-EDIT-004`)**: `ParticleSchema` flags five parameters `basic` ([ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md)) so the touch page of the in-game editor lists them for a particle file: `rate`, `speed`, `life`, `gravity` and `drag`, and no other. Decided (owner decision of 2026-12-11): the rule is the top-level numbers that set the feel of an emission and that a thumb can tune on a slider or a stepper; never the frames, the image, the blend mode, the easing, the colors or the opacities (a look, not a feel), and no member of a group (the `size` start and end are not flagged: a group is a page of its own, and the touch page lists top-level parameters). `ParticleSchemaTest.testBasic` asserts the list.
- 2026-12-22, review ([ADR-0461](../decisions/0461-images-texts-and-scenery-drawn-through-one-shape.md)): `new ParticleLoader(resources[, reader]).load(key)` replaces the static `load`; the sines and cosines are those of `Angles` of `core` (`ParticleAngles` before, tested by `AnglesTest`; the last bit of a cosine may differ since [ADR-0471](../decisions/0471-shared-helpers-adopted-and-the-file-header-declared-once.md)); the last argument of `render` is named `factor`, the presentation factor.

## Acceptance criteria

Per batch; batches 1 (`REQ-PART-001` to `REQ-PART-003`) and 2 (`REQ-PART-004`) are checked here.

- [x] Requirements covered (batch 1).
- [x] API reviewed in the pull request (batch 1).
- [x] Automated tests added and passing, with allocation tests (batch 1).
- [x] Complete Javadoc (batch 1).
- [x] Headless example `ParticleExample`, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` updated (batch 1).
- [x] Batch 2: definition files `lionengine.particles`, `ParticleLoaderTest`, the example `ParticleLoaderExample`, `api-index.md`, `traceability.md`, `docs/features/README.md` and `docs/engine-features.md` updated.
- [x] Batch 3: showcase games use particles (Star Moth: `nebula.app.Particles`, `particles/hit.json`, `GameTest.testSparks`; Grim Hollow: `hollow.app.Particles`, `Splashes`, `particles/blood.json`, `bones.json`, `wood.json`, `GameTest.testBlood`).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 350
phase: 5–6
modules: `graphics`, `examples`, `showcase`
requirements: REQ-PART-001 to REQ-PART-004
batches: 3
done: 1 (2026-12-06, ADR-0211), 2 (2026-12-06, ADR-0214), 3 (2026-12-07, Star Moth and Grim Hollow)
remaining: none
-->
