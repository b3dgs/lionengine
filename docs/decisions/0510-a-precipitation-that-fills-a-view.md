# ADR-0510 — A precipitation that fills a view

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (requests of 2026-12-24: "add new Engine features as needed (avoid specific in showcase if it worth the effort)", then "Add also random weather (rain, storm, snow...)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-PART-010` (new), `REQ-PART-001` to `REQ-PART-009`, `REQ-DET-003`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0211](0211-particle-emitters-in-graphics.md) and [ADR-0483](0483-the-scenery-of-a-level-in-a-module-of-its-own.md), uses [ADR-0509](0509-a-wind-and-an-emission-scale-for-the-particles.md)

## Context

An emitter throws from an area the game places. A rain must fill what the camera shows: an emitter above the view leaves its bottom empty for the time of the fall, ten seconds for a snow, its sides empty when the wind blows or the camera moves, and its density depends on the zoom. Games kept drops of their own in the space of the screen, which slide with the camera and land nowhere.

## Decision

1. **`Precipitation`**, in `scenery`, feeds a `ParticleEmitter` that the game created and still owns: the game sets its wind, ground, tint and layer, draws it, reads its landings and closes it. The precipitation owns no image and repeats no method of the emitter, as `DepthObjects` feeds a layer.
2. **The strength is a density**, in particles by square meter of the world shown: it does not depend on the size of the view, nor on the speed of the fall.
3. **One velocity for the fall**: `wind + gravity / drag` at first, then advanced by the law of the particles, so that it is theirs at every step, gusts included; the mean velocity of the definition when it has no drag. The new particles are born with it, plus what their definition draws around its mean.
4. **What is empty is filled.** The area filled at a step, moved by the fall, is what the living particles cover at the next one. The rest of the new area, at most four strips, gets particles at the density, uniformly. One rule thus makes the drops come from above, from the side of the wind and from the side the camera discovers, and fills the whole view at the first step. Each strip carries its own fraction of a particle: with one for all, the strips of a steady wind would take turns in a fixed order, and one could never receive any.
5. **The area is larger than the view** by the reach of an image and the fall of a step, and holds the view of the step before, which a frame still shows in part: births and removals are out of sight. It stops at the ground.
6. **One precipitation is one depth.** The rectangle and the scale are those of the depth, given by the game.
7. **`ParticleEmitter` gains what a feeder needs**, each of use alone: `setVelocity`, `burst(count, width, height)`, `keepInside` and `getReach`.

## Options considered

### Particles in a box that repeats

A drop that leaves by one side comes back by the other. Nothing is ever born, but a zoom changes the box, a ground breaks the cycle, a shower that ends leaves holes that never move, and it needs a pool beside the emitter.

### An emitter as wide as the farthest the wind can bring from

No strip to compute, but most drops fall out of the view, the capacity depends on the strongest wind, and a snow still takes ten seconds to fill a view that moves back.

### Births everywhere in the view, at the rate of the deaths

Simple and uniform, but the flakes appear in the middle of the picture.

### A density by second and by meter of width

It is what a rain gauge measures, but the same number is a thin rain and a thick snow, and a view that moves back shows more of it at the top than at the bottom.

### The depths in the precipitation

Two or three depths by one call, but they need the projection of the game or its parallax, of which there are several; a loop of the game over its depths is as short.

## Consequences

- Positive consequences: a rain and a snow in a few lines, right at every zoom; their landings on the ground of the emitter; a storm by the wind and the density.
- Costs / constraints: the particles of the margins; the capacity to choose for the largest view; a life longer than the time to cross it. The density is exact when the particles share their velocity, near enough when the definition spreads it. The game does not update the emitter itself.
- Impact on modules and APIs: `scenery`: `Precipitation`; `graphics`: `ParticleEmitter.setVelocity`, `getVelocityX`, `getVelocityY`, `burst(int, double, double)`, `keepInside`, `getReach`. No dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `PrecipitationTest`, `ParticlePlacementTest`, `PrecipitationExampleTest`; the section "Precipitation" of [`features/particles.md`](../features/particles.md), because every rule but the feeding is that of the particles. No new JDK API.

## Validation

Accepted on the requests of the owner of 2026-12-24, the details reviewed in the pull request.
