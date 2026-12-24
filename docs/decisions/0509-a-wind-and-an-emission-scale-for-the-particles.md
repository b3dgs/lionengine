# ADR-0509 — A wind and an emission scale for the particles

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (requests of 2026-12-24: "add new Engine features as needed (avoid specific in showcase if it worth the effort)", then "Add also random weather (rain, storm, snow...)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-PART-007`, `REQ-PART-008`, `REQ-PART-009` (new), `REQ-PART-002`, `REQ-PART-004`, `REQ-DET-003`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0211](0211-particle-emitters-in-graphics.md), [ADR-0214](0214-particle-definition-files.md) and [ADR-0508](0508-a-tint-and-a-ground-for-the-particles.md)

## Context

A weather changes while it lasts: the wind rises and falls, a shower thickens and thins. The only forces on a particle were the acceleration and the drag of its definition, which is immutable: a gust or a lighter rain asked for a new definition, thus an allocation, at each step. And a streak of rain that moves aside kept the angle of its birth, which shows as soon as the wind blows.

## Decision

1. **`ParticleEmitter.setWind(x, y)`** is the velocity of the air, in meters per second. The drag of the definition brings the velocity of each particle to it instead of to zero: `velocity = (velocity + (gravity + drag * wind) * seconds) / (1 + drag * seconds)`. A particle tends to `wind + gravity / drag`, and one number, the drag, says both how fast it falls and how soon it follows the wind. Without wind, the particles are to the bit those of an emitter that has none.
2. **A definition without drag ignores the wind**, since nothing links it to the air. No second force is added to the emitter: the constant acceleration is the `gravity` of the definition.
3. **`ParticleEmitter.setRateScale(scale)`** multiplies the rate, `1` by default. `0` stops the emission and keeps the fraction carried and the emitting state, so that `start` and `stop` stay to the game. A burst is not scaled: it is a number the game gives at the call.
4. **`ParticleDefinitionBuilder.aligned(boolean)`**, `false` by default, and the optional member `rotation.aligned` of the file, turn the image to the velocity of its particle, the rotation added. It belongs to the definition, because it depends on the image, which must be drawn pointing to the right. The version of the format stays `1`: a file without the member keeps its meaning.

## Options considered

### A wind as an acceleration

It works without drag, but a constant acceleration makes a particle ever faster, drops and flakes react the same, and the game must know the drag to give a wind a speed.

### The wind in the definition

A file would hold it, but the wind is that of the place and of the moment, as the ground and the light, and it changes at each step.

### The scale applied to the bursts too

One call would weaken a whole effect, but a burst of `3` at a scale of `0.5` asks for a rule of rounding, and the game can give the number it wants.

### An angle on the emitter instead of an aligned image

One angle for all the particles is enough for a rain, but the game would compute it from the wind, the gravity and the drag, and it serves neither sparks nor debris, which each go their way.

## Consequences

- Positive consequences: smoke, dust, embers, leaves, rain and snow follow the same wind with one call by emitter; sparks can be streaks.
- Costs / constraints: two products more per step, not per particle; an arc tangent per particle and per drawing, for an aligned definition only. The wind is the same everywhere for an emitter.
- Impact on modules and APIs: `graphics` only: `ParticleEmitter.setWind`, `getWindX`, `getWindY`, `setRateScale`, `getRateScale`, `ParticleDefinitionBuilder.aligned`, `ParticleDefinition.isAligned`. No dependency. The inspector of the editor shows the member by the schema.
- Impact on tests and documentation (including Android/DEX compatibility): `ParticleWindTest`, `ParticleWindExampleTest`, the tests of the builder, of the file and of the schema; [`features/particles.md`](../features/particles.md). `StrictMath.atan2` is on the verified list of Android; no other JDK API.

## Validation

Accepted on the requests of the owner of 2026-12-24, the details reviewed in the pull request.
