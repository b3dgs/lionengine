# ADR-0527 — A floor of any shape, a painter and a bank for the particles

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Check also for code duplication and maximize sharing (lionheart effect, rain...)") and agent (the shape of the API, left to the review of the pull request)
- Related requirements: `REQ-PART-012`, `REQ-PART-013`, `REQ-PART-014` (new), `REQ-PART-003`, `REQ-PART-006`, `REQ-DET-003`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0211](0211-particle-emitters-in-graphics.md), [ADR-0508](0508-a-tint-and-a-ground-for-the-particles.md) and [ADR-0512](0512-a-ground-with-a-depth-for-the-particles.md)

## Context

An emitter knows one horizontal ground and draws only its own image. A game whose rain stops on the tiles and the slopes of a level, vanishes behind a floor for a way, shows again under it, and is drawn as streaks of whole pixels finds neither in the emitter: it writes a pool of drops of its own beside that of the engine, with its motion, its births and its landings.

Beside that, eight classes of the showcase games each keep several emitters read from files, with the same code to load, place, update, draw, clear and close them.

## Decision

### The floor

1. **`ParticleEmitter.setFloor(ParticleFloor)`** gives the emitter a floor of any shape, beside its ground. `ParticleFloor.cross(x, fromY, toY)` returns the highest floor between the two heights at a place, or `NO_GROUND`; a height outside that way is no floor. `null` removes it.
2. **The floor is asked for each particle in flight that goes down**, first at the horizontal position it has at the end of the step. When nothing is met there and the particle moved sideways, it is asked at the position the step started from, between the same heights; a floor met there counts only if the floor at the end of the step is above the height the particle left, by its sideways move at most. The particle lands at the position that was asked. The floor is met from above only, and one floor by step at most. A particle passes through a floor that rises by more than its sideways move in the step (a wall, a slope over 45 degrees), a slope that rises faster than the particle falls, and any floor it meets while it goes up. A floor overhead, lower than the sideways move, may be taken for the rise of the one under the particle.
3. **The highest of the floor and the ground is met first**, the ground when they are at the same height.
4. **Without a gap, the floor is met as the ground**: the contact of the definition applies, with its bounces, counted together for both.
5. **`setFloorGap(ParticleRange)` makes the particle cross the floor instead**: the crossing is a landing of the update, the particle keeps its velocity, and it is hidden for a way in meters, along its path, drawn from the range. A range that goes under `0` is refused; `null`, the default, removes the gap.
6. **A hidden particle is alive and counted, but neither drawn nor told as a landing.** One that crosses another floor stays hidden for the longest of its two ways. It meets the ground as the others; one that comes to rest there stays hidden.
7. **The gap draws one number by crossing**, from the random source of the emitter. An emitter without floor, or without gap, draws none for it, and keeps its particles bit for bit.

### The painter

8. **`render` with a `ParticlePainter`** calls the game for each particle that is not hidden, the oldest first, with the interpolated place of its center in the frame. The painter draws what it wants: the layer, the tint and the blend mode of the emitter are not applied for it, and a particle of size or opacity `0` is given too.
9. **Five getters by index** give what a painter needs: `getParticleVelocityX` and `getParticleVelocityY` (after the last update), `getParticleSize` (the start size drawn at birth), `getParticleShare` (the age divided by the life) and `getParticleWay` (the way made since the particle was shown again, infinite if it was never hidden, negative while it is hidden).

### The bank

10. **`ParticleBank` creates and owns the emitters of a scene**, one by definition file. The index of an emitter is its rank of addition, which is the order of the updates and of the drawing. The random sources and the sheets stay to the game, and `get(index)` gives the emitter for the rest: a ground, a wind, a tint.
11. **`burst(index, count, x, y)`** moves the emitter, then bursts. **`emit(index, owed, x, y)`** throws the whole part of what is owed and returns the fraction, which the caller keeps: several things, such as two fires, share one emitter with one count each. Without a whole particle, the emitter does not move.
12. **`close()` closes every emitter** and may be called again. The getters still answer afterwards; every other call is refused.

## Options considered

### A floor asked for each particle (chosen)

The level already answers where its floor is, whatever it is made of, and the emitter keeps no copy. It costs one call for each falling particle at each step, two for one that moves sideways and meets nothing where its step ends, and a third when a floor is met where its step starts.

### A height map given at each frame

No call by particle, but one height by column: neither a ledge over a floor nor a bridge. The game would fill it again whenever the camera moves.

### The floor left to the games

It is what makes a game write a whole pool for one rule: the emitter cannot be told that a particle stopped or is hidden.

### A painter (chosen)

The game draws, and the emitter keeps its arrays, its order and its interpolation.

### The arrays of the pool given to the game

No call by particle, but the layout of the pool becomes a contract, a game could write into it, and each would write the interpolation and the test of the hidden particles again.

### Emitters kept by each game, without a bank

No new type, but every game repeats the same loops, and one that is forgotten at the close leaks a texture.

## Consequences

- Positive consequences: a rain over a level needs no pool of its own in the game; its splashes come from the landings of the emitter. The eight particle classes of the showcase keep only what makes their particles appear.
- Costs / constraints: one `double` more by place of the pool. A hidden particle takes its place in the pool. A landing gives a place only, not the size nor the index of its particle, so that a splash cannot follow the size of its drop. The number of drops does not change from one floor to the next: none is drawn again at a crossing.
- Impact on modules and APIs: `graphics`: `ParticleFloor`, `ParticlePainter`, `ParticleBank`, and in `ParticleEmitter` `setFloor`, `setFloorGap`, `render` with a painter and the five getters. `Precipitation` of `scenery` does not change. No file changes: no format, no schema.
- Impact on tests and documentation (including Android/DEX compatibility): `ParticleFloorTest`, `ParticlePainterTest`, `ParticleBankTest`, `ParticleFloorExampleTest`, `ParticleBankExampleTest`; [`features/particles.md`](../features/particles.md). No JDK API is added.

## Validation

`ParticleFloorTest`, `ParticlePainterTest` and `ParticleBankTest` of `graphics`, `ParticleFloorExampleTest` and `ParticleBankExampleTest` of the examples. Accepted on the request of the owner of 2026-12-27, the shape of the API reviewed in the pull request.
