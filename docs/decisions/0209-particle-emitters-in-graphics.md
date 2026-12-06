# ADR-0209 — Particle emitters in `graphics`: pooled, seeded, in meters, data-driven

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answers of 2026-12-06 to `OQ-215`, the recommended option of each of the four points, given in the session of the batch); decisions 6 to 12 are the details chosen by the agent in batch 1 of [`../features/particles.md`](../features/particles.md), reviewed in its pull request; rank 3 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-PART-001` to `REQ-PART-004` (new, Should, VALIDATED on 2026-12-06); keeps `REQ-DET-003`, `REQ-PERF-001`, `REQ-LOOP-004` and `REQ-SPRITE-014`
- Open questions resolved: `OQ-215` (points 1 to 4)
- Supersedes / superseded by: none

## Context

Sparks, smoke, dust, rain and fire are drawn by every 2D game, and every engine of the gap analysis offers an emitter of particles. Each showcase game writes its own fixed pool of effects (`hollow.Effects`, `meadow.Effects`, the drops and leaves of `hollow.Weather`). The blend modes of [ADR-0196](0196-blend-modes-of-render-command-entries.md) (rank 2, done) give the additive glow a spark needs. The proposal is [`../features/particles.md`](../features/particles.md); the options are those of `OQ-215`.

## Decision

1. **Placement and shape.** `ParticleEmitter`, `ParticleDefinition`, `ParticleDefinitionBuilder`, `ParticleRange`, `ParticleArea` and `ParticleFrames` in the root package of `graphics`, beside `ScreenFlash` and `ParallaxLayer`. Plain objects owned, updated and drawn by the game; no new module, no ECS trait or system, no callback. A game moves an emitter with its object itself.
2. **Space and time.** Positions in meters, the Y axis up (ADR-0013), drawn through the view transform values the caller gives (`scale`, `offsetX`, `offsetY` of `camera.ViewTransform`; `graphics` does not depend on `camera`), so the scroll and the zoom apply. Advanced by the seconds of the update step, scaled by the time scale (a pause stops the particles, a slow motion slows them, ADR-0017). Drawn interpolated between the last two updates with the alpha of the loop.
3. **Pool and randomness.** A capacity fixed per emitter at creation, the particles in parallel arrays of primitives, nothing allocated after the constructor (`REQ-PERF-001`). A particle asked for while the pool is full is dropped and counted (`getDropped()`). Each ranged value of the definition is drawn from a `RandomSource` the game gives: the same seed, calls and steps give the same particles on every platform (`REQ-DET-003`).
4. **Definition and batches.** Content: a rate per second and bursts; a point, rectangle or circle area; a direction and a spread in degrees; a speed; a gravity; a drag; a life; a start and end size, color and opacity along an `Easing`; a rotation and a spin; an image, a white pixel or a cell of a `SpriteSheet` (one drawn at random, or the frames in order over the life); one blend mode per definition and one layer per emitter. Batch 1: the definition built in code, the emitter and a headless example. Batch 2: definition files `"format": "lionengine.particles"` read with errors by file, line and field. Batch 3: a showcase game uses them.
5. **Requirements.** Four rows of a new family `REQ-PART-*`: the pool (001), emission and motion (002), appearance and drawing (003), the definition files (004).
6. **Order of the draws.** A new particle draws, in this order: its place in the area (no number for a point, two otherwise: the two fractions of a rectangle, or the square root of a fraction for the radius and a fraction of a turn for a circle), its angle (`direction + spread * (u - 0.5)`), its speed, its life, its start size, its end size, its rotation, its spin, then its frame for `RANDOM` with more than one frame (`nextInt`). A range draws one number even when it holds one value.
7. **Motion of a step of `s` seconds.** The age grows by `s`; a particle whose age reaches its life is removed by that update, before it moves. Otherwise the gravity times `s` is added to the velocity, the velocity is divided by `1 + drag * s`, then the velocity times `s` is added to the position and the spin times `s` to the rotation (semi-implicit Euler, no transcendental function). The emission at the rate follows the motion: the whole particles of `carry + rate * s` appear at age `0`, the fraction is carried; `stop()` drops the fraction. A burst adds its particles at once, at age `0`.
8. **Order of the pool.** The particles alive keep their order, the oldest first (a removal compacts the arrays in order); it is also the drawing order.
9. **Drawing.** One entry per particle: the texture region of its frame, at `x * scale + offsetX`, `offsetY - y * scale` (the interpolated position), about the center of the frame, scaled by `size * scale / frameWidth` on both axes (the size is the width in meters, the height follows the frame), the interpolated rotation, the tint `0xFF` and the color, the opacity, the layer and the blend mode. The size, the color (each channel rounded half up) and the opacity are those of the eased fraction `age / life`; an overshooting curve is clamped: the size and the opacity at `0` from below, the opacity at `1` from above, each channel to `[0, 255]`. A particle of size or opacity `0` adds no entry.
10. **Angles.** The sines and cosines of the angles in degrees are computed with `StrictMath` after an exact reduction to `[0, 45]` degrees in their octant (`ParticleAngles`): the same bits everywhere, and no allocation, `StrictMath` allocating when it reduces a larger argument (the rule found by `Easing.SINE_IN_OUT`).
11. **Image.** `new ParticleEmitter(definition, capacity, random, textures)` creates and owns a texture of one white pixel, released by `close()`; `new ParticleEmitter(definition, capacity, random, sheet)` draws the cells of the sheet and owns nothing, its sheet stays owned by its acquirer and a released one refuses `render` with `IllegalStateException`. The last frame of the definition must be a cell of the image (`0` for the white pixel), else `IllegalArgumentException` at the creation.
12. **Defaults** of `ParticleDefinition`: rate `0` (bursts only), a point of `0` by `0`, direction `0` degrees and spread `360` (every direction), speed `1` m/s, life `1` s, no gravity, drag `0`, size `0.25` m at the start and at the end, white (`0xFFFFFF`) and opacity `1` at both ends, `Easing.LINEAR`, rotation and spin `0`, frames `0` to `0` `RANDOM`, `BlendMode.NORMAL`; layer `0` on the emitter. Every refused argument throws `IllegalArgumentException` and changes nothing; every call on a closed emitter but `close()` throws `IllegalStateException`.

## Options considered

- Point 1: (A, taken) plain objects in `graphics`; (B) an optional module `particles` on `graphics`: one more module for a few classes; (C) each particle an ECS object with traits: an object, a storage slot and a flush per spark, and client-only effects stay outside the replicated world anyway (ADR-0038).
- Point 2: (A, taken) meters, step time, interpolated; (B) pixels of the logical frame, Y down, like `Sprite`: the game offsets them for the scroll, and the zoom does not apply; (C) meters without interpolation: less memory and work, a stutter above 60 Hz.
- Point 3: (A, taken) fixed capacity, a new particle dropped and counted, seeded; (B) a new particle replaces the oldest alive (the showcase pools): the oldest sparks vanish in the middle of their life; (C) a growable pool: an allocation during play, against `REQ-PERF-001`.
- Point 4: (A, taken) code, then JSON files, then a showcase game; (B) no showcase batch; (C) code only.

## Consequences

- Positive: one allocation-free, deterministic way to draw sparks, smoke, dust and fire, in the world, zoomed with the camera, smooth at any display rate; the base for the debug overlay (rank 11) and the lights (rank 19).
- Costs: a game sizes each pool and its command buffer; one entry per particle (batched by the OpenGL backend when the texture and the blend mode stay the same, ADR-0196); fourteen arrays per emitter.
- Modules and APIs: `graphics` gains six public types; no dependency changes; `camera` is not depended on (the view transform travels as three `double` values).
- Tests and documentation: unit tests per type with an allocation test, the headless example `ParticleExample`, `api-index.md`; nothing new to verify for Android (`java.lang.Math`, `StrictMath` and arrays only).

## Validation

Accepted by the owner on 2026-12-06 (answers to `OQ-215` in the session of batch 1). `ParticleEmitterTest`, `ParticleDefinitionBuilderTest`, `ParticleRangeTest`, `ParticleAnglesTest` (with their allocation tests) and `ParticleExampleTest`.
