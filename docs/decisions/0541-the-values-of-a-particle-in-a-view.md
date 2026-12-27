# ADR-0541 — The values of a particle are read through a view of the emitter

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: agent (the shape of the API, left to the review of the pull request), in the round of changes the owner requested on 2026-12-27
- Related requirements: `REQ-PART-013`, `REQ-PERF-001`, `REQ-DOC-001`, `REQ-DOC-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0527](0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md) decision 9 (the five getters by index are methods of `ParticleEmitter`); completes [ADR-0531](0531-the-speed-the-landing-size-and-the-texture-of-the-particles.md)

## Context

ADR-0527 gave `ParticleEmitter` five getters by index for a painter, which brought the class to 50 methods, the most the analysis of the code accepts. ADR-0531 adds three methods that a feeder and a splash need, and three fields to the state of the particles, which then holds more than the 25 fields accepted. The emitter answers for two subjects: the pool as a whole (its place, its emission, its ground, its drawing) and each particle in it.

## Decision

1. **`ParticleValues`**, a public final class of `graphics`, gives the values of the particles alive of one emitter, by index, the oldest first: `getVelocityX(index)`, `getVelocityY(index)`, `getSize(index)`, `getShare(index)` and `getWay(index)`. They have the units, the meaning and the refusal (`IndexOutOfBoundsException`) that ADR-0527 decision 9 gives to the five getters.
2. **`ParticleEmitter.getParticles()`** returns this view: always the same object, which follows the emitter and allocates nothing. Once the emitter is closed, no particle is left, so that the view refuses every index.
3. **`ParticleEmitter` has none of the five getters.** `getParticleVelocityX`, `getParticleVelocityY`, `getParticleSize`, `getParticleShare` and `getParticleWay` are removed, without a deprecated copy: the engine keeps no compatibility without a requirement.
4. **The landings stay on the emitter** (`getLandingCount`, `getLandingX`, `getLandingY`, `getLandingSize`): they are the result of its last update, not the state of a particle, which may have left the pool.
5. **The state of the particles is split by subject**, inside the package: the landings of the last update and the velocity by size each have their class. The particles, the numbers drawn and the commands are the same.

## Options considered

### The rule of the analysis silenced for these classes

The limits tell that a class holds more than one subject, which is true here. A suppression would let both grow.

### A particle object given to the painter

One object by particle is an allocation by frame; one object moved from particle to particle is wrong as soon as a game keeps it. An index and a view are neither.

### The landings in a view of their own

It would remove four methods more, and change the code of every game that marks where its drops land, for a limit that is already met.

## Consequences

- Positive consequences: the emitter has room for a new capability, and a value added to a particle goes to the view.
- Costs / constraints: a game that reads the values of a particle changes its calls: `emitter.getParticleSize(i)` is `emitter.getParticles().getSize(i)`, and so for the four others.
- Impact on modules and APIs: `graphics`: the class `ParticleValues`, `ParticleEmitter.getParticles()`, five methods removed. The signature of `ParticlePainter` does not change. No file, schema or editor change.
- Impact on tests and documentation (including Android/DEX compatibility): `ParticleValuesTest`; [`features/particles.md`](../features/particles.md). No JDK API is added.

## Validation

`ParticleValuesTest` (each value at its index, the same view for the life of the emitter, the indices refused, a closed emitter); the tests of ADR-0527 and ADR-0531 read the view and keep their expected values.
