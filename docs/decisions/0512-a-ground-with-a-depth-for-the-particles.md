# ADR-0512 — A ground with a depth for the particles

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (requests of 2026-12-24: "add new Engine features as needed (avoid specific in showcase if it worth the effort)", then "add the two engine candidates in this run"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-PART-011` (new), `REQ-PART-006`, `REQ-PART-010`, `REQ-DET-003`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0508](0508-a-tint-and-a-ground-for-the-particles.md) and [ADR-0510](0510-a-precipitation-that-fills-a-view.md)

## Context

The ground of an emitter has one height, so that everything that lands lies on one line. A picture seen from the side whose floor has a depth shows it as a band, the farther the higher: drops, splinters and dust should lie across it. ADR-0508 left one emitter by depth for that, and a game then writes it twice: several emitters that take turns for what it throws, and a pool of its own to move aside the splashes of a rain.

## Decision

1. **`ParticleEmitter.setGround(lowY, highY)`** gives a ground between two heights. `setGround(metersY)` is the case where they are the same. The lowest above the highest, or one that is not finite, is refused; `NO_GROUND` is accepted for both together only.
2. **Each particle has a ground of its own**, drawn uniformly at its birth by the random source of the emitter. All the rules of ADR-0508 then apply at that height: the contact in the step, the bounces, the rest, the particle under it.
3. **What is drawn is a place between the two heights**, not a height in meters: a ground that moves moves that of every particle in flight, as with one height, and none is left on a floor that is no longer there. A particle born on a ground of one height has the lowest place.
4. **The number is drawn last, and only for two different heights.** An emitter whose ground has one height, or that has none, takes the same numbers as without this decision: every existing effect keeps its particles, bit for bit, and what a particle draws does not depend on its ground, but for the shift of the numbers of the next ones.
5. **`getLandingY(index)`** gives the height of a landing beside `getLandingX(index)`, for one height too.
6. **`getGround()` returns the lowest height**, under which no particle falls, and `getGroundHigh()` the highest. A caller that knows one height only, such as one that stops an area at the ground, stays right.
7. **`ParticleEmitter.keepAboveGround()`** removes the particles in flight under their own ground. `Precipitation` stops the area it fills at the lowest height, then calls it on a ground with a depth: a drop is not born under the height it lands on. Without it, half of the drops born in the band would land at the next step, a line of splashes at each view filled at once.
8. **The order of drawing stays that of the ages.** Drawing the nearer particles over the farther ones would need a sort at each frame, and would break the one order that the pool promises, for small images of one tint whose order does not show.

## Options considered

### A height by particle given by a callback of the game

It would serve any repartition, and slopes with it. It is a call by birth, and the game would have to draw its own number from the same source in the right order. Two heights are enough for a floor.

### A height drawn from another random source, or from a hash of the index

The other particles would be the same with and without a depth. It needs a second seed to own and to document, for a property that no game asked for: the emitters that do not use a depth are unchanged anyway.

### A height drawn for every emitter, used or not

One rule for the numbers, but every existing effect of every game would change.

### The range in the definition and its file

The ground belongs to the place where the effect is used (ADR-0508), and its depth with it.

### `getGround()` that refuses to answer, or returns the middle, with two heights

A getter that throws makes its caller test first, and the middle is the ground of no particle in particular. The lowest height is the limit that a caller needs.

### Nothing born under the highest height, in a precipitation

It needs no new method, but the band would empty at once at the edge from which the wind blows, over several meters for a snow.

## Consequences

- Positive consequences: one emitter covers a floor, and a landing gives the place of its mark or of its splash. A game drops its emitters by depth and its pool of splashes.
- Costs / constraints: two `double` more by place of the pool. A particle keeps the size it is thrown with: a game that wants the far ones smaller, or a true order of depth, still makes one emitter by depth.
- Impact on modules and APIs: `graphics`: `ParticleEmitter.setGround` with two heights, `getGroundHigh`, `getLandingY`, `keepAboveGround`; `scenery`: `Precipitation` follows, without a new method. No file changes: no format, no schema.
- Impact on tests and documentation (including Android/DEX compatibility): `ParticleGroundDepthTest`, `PrecipitationTest`, `ParticleGroundExampleTest`; [`features/particles.md`](../features/particles.md). No JDK API is added.

## Validation

Accepted on the requests of the owner of 2026-12-24, the details reviewed in the pull request.
