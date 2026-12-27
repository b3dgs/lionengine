# ADR-0531 — The fall speeds of a precipitation, the size of a landing, and a texture made on demand

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened") and agent (the shape of the API, left to the review of the pull request)
- Related requirements: `REQ-PART-001`, `REQ-PART-003`, `REQ-PART-006`, `REQ-PART-010`, `REQ-DET-003`, `REQ-PERF-001`
- Open questions resolved: none; answers the engine change requests #1445, #1446 and #1447
- Supersedes / superseded by: supersedes in part [ADR-0510](0510-a-precipitation-that-fills-a-view.md) decision 3 (one velocity for the fall) and [ADR-0211](0211-particle-emitters-in-graphics.md) decision 11 (when the texture is created); completes [ADR-0527](0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md)

## Context

Lionheart Remake draws its rain with a `Precipitation` and a `ParticlePainter`. Its drops fall at speeds that follow their size, so it keeps five emitters, each at one speed. It draws a large splash for a large drop, but a landing tells its place only. And each emitter creates a texture of one white pixel that no painter uses, which a game that gives its renderer one piece by step must spread over several steps.

## Decision

1. **`Precipitation.setFallSpread(share)`**, in `[0, 1]`, `0` by default: the particles of the largest start size of the definition fall faster by this share, those of the smallest slower by it, the others in proportion to their start size. The share is one of `gravity / drag`, or of the mean velocity of the definition without drag. The wind is not spread: it carries every particle alike, so that the slow ones lean more.
2. **The density is the same for every size.** Each size has an area of its own, carried by its own velocity: what is born where its size already is, is removed at once. The margins follow the fastest particle; the life of the definition covers the time the slowest one takes to cross the view.
3. **The spread draws no number.** Without one, or for a definition of one start size, a precipitation gives the same particles, bit for bit.
4. **`ParticleEmitter` gains two members for a feeder**, public because `Precipitation` is in another module, as those of ADR-0510 decision 7:
   - `setSizeVelocity(x, y)`, the velocity the largest particles have in addition, the smallest having its opposite and the others the part of their place in the range. A particle is born with it, and the drag keeps it;
   - `keepOutside(first, left, bottom, right, top, seconds)`, which removes the particles from an index on that are inside a rectangle carried for some seconds by the velocity of their size. They are neither dropped nor landed.
5. **`ParticleEmitter.getLandingSize(index)`** gives the size a particle had when it landed: its start size taken to its end size along the curve, at the age it had. It has the index, the lifetime and the refusal of `getLandingX` and `getLandingY`.
6. **The texture of the white pixel is made by the first render without a painter**, also when no particle shows, and released by `close()` if it was made. An emitter that a painter always draws gives nothing to the renderer.

## Options considered

### A spread in the definition of the particles

It would be read from a file and shown by the editor, but the fall belongs to the precipitation: the same definition thrown by a burst has no fall to spread. It would change the schema and the format.

### A speed drawn by particle

One number more for each particle changes every sequence, and a speed that does not follow the size is not what a rain does.

### The index of the particle that landed

A particle that dies on the ground has left its place in the pool when the game reads the landings: its index names another one. The size is what the splash needs.

### A constructor of an emitter without texture

The game would choose at the creation what the first render tells by itself, and an emitter without texture could not be rendered without a painter.

## Consequences

- Positive consequences: one emitter by depth for a rain of several speeds; a splash follows the size of its drop; no texture that is never used.
- Costs / constraints: the first render without a painter creates a texture, the one allocation of an emitter after its constructor. The handles of a `TextureStore` may come in another order. A landing gives neither the speed, the frame nor the index of its particle.
- Impact on modules and APIs: `graphics`: three methods of `ParticleEmitter`; `scenery`: `setFallSpread` and `getFallSpread` of `Precipitation`. No file, schema or editor change.
- Impact on tests and documentation (including Android/DEX compatibility): `ParticleSizeVelocityTest`, `ParticlePainterTest`, `PrecipitationTest`, `PrecipitationSpreadTest`, `PrecipitationExampleTest`; [`features/particles.md`](../features/particles.md). No JDK API is added.

## Validation

The test classes above; `PrecipitationTest.testWithoutSpread` compares the particles with a sum recorded before the change. Accepted on the request of the owner of 2026-12-27.
