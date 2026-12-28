# ADR-0556 — Particle effects of several emitters

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: project owner (the request of 2026-12-28 for "emitters described by data, pooled, with several emitters per effect"); agent, under the delegation of the request, for the details
- Related requirements: `REQ-PART-015` (added, VALIDATED); keeps `REQ-PART-001` to `REQ-PART-014`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0211](0211-particle-emitters-in-graphics.md) and [ADR-0527](0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md)

## Context

An emitter plays one definition, read from a file and drawn from a pool of fixed size. A `ParticleBank` keeps the emitters of a scene together, but the game still writes in code which of them an explosion throws, when and how long each goes on. An effect is that list: it belongs in the data, beside the particles it uses.

## Decision

1. **A file of its own.** `lionengine.particle-effect`, version `1`, holds `parts`, each naming a `lionengine.particles` file. The format of a particle file does not change, and one particle file serves several effects.
2. **A part** has its particles, a sheet or none, a capacity, a burst, a delay, a duration or no end, an offset and a layer.
3. **One pool by part, shared by every play.** `ParticleEffect` creates one `ParticleEmitter` by part and plays the effect at a fixed number of places at once. Ten explosions are ten plays of one effect, not ten sets of emitters.
4. **A handle by play**, given once, `0` for none. A play ends by itself; its handle then does nothing. A play beyond the number is refused and throws nothing, as a particle beyond the capacity is dropped.
5. **A package of its own**, `com.b3dgs.lionengine.graphics.effect`, over the package `graphics`, which does not know it.
6. **The same particles for the same calls.** The particles move first, then the plays throw, the oldest first, part by part, from the random source of the game.

## Options considered

- **Several definitions in one particle file.** One file by effect, but a particle file could no longer be shared, and the editor, the loader and the bank would all have to take a list.
- **One set of emitters by play.** Simpler to write, but the pools are sized for the busiest play, times the number of plays, and each keeps a texture.
- **A part of the bank.** The bank addresses emitters by index and has neither time nor places; an effect needs both.

## Consequences

- An explosion is a file and one call. The desktop editor opens, checks and creates the file; it has no view that plays it.
- The sheets stay loaded by the game, which gives them by their id.
- No new JDK API: shared code runs on Android as on the desktop.

## Validation

Accepted on 2026-12-28 from the request of the owner; the details are the agent's, reviewed in its pull request.
