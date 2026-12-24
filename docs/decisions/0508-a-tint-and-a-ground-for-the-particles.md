# ADR-0508 — A tint and a ground for the particles

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (requests of 2026-12-24: "add new Engine features as needed (avoid specific in showcase if it worth the effort)", then "add the two engine candidates in this run"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-PART-005`, `REQ-PART-006` (new), `REQ-PART-001` to `REQ-PART-004`, `REQ-DET-003`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0211](0211-particle-emitters-in-graphics.md) and [ADR-0214](0214-particle-definition-files.md)

## Context

A game whose light changes with the hour gives a tint to its sprites at each frame, but the colors of a particle came from its definition only. Its particles also fell through the ground: a drop could not land and leave a mark, nor a splinter bounce and lie there. A game that needed either wrote a pool of its own beside the emitter. Both needs are generic.

## Decision

1. **`ParticleEmitter.setTint(argb)`** multiplies the color of each particle when it is drawn, as `Sprite.setTint`. The product is made by `Argb.multiply` and carried by the tint of the render command entry, which every backend already applies; its alpha stays beside the opacity of the particle, which the backend multiplies. The living particles take it at once. A tint of alpha `0` draws nothing.
2. **Every blend mode takes the tint**, `ADDITIVE` included. The emitter of what gives its own light is left without tint: one rule, and the game decides by emitter.
3. **`ParticleEmitter.setGround(metersY)`** gives one horizontal height, `NO_GROUND` (negative infinity) by default. The height is on the emitter: it is the one of the place where the effect is used. What happens there is in the definition, so that it is data.
4. **The contact is two things: a number of bounces, then an end**, `ParticleContact.DIE` or `STAY`. A bounce is not a third end: a splinter bounces once then stays, a spark bounces twice then dies. `ParticleDefinitionBuilder.ground(contact, bounces, restitution, friction)`; the defaults are `DIE`, `0`, `0.5` and `0.5`.
5. **The contact in a step.** A particle that goes down and ends the step at the ground or under it ends it where it crossed the ground, computed from the speed of the step; the rest of the step is lost. The restitution and the friction, which takes the spin too, act from the next step. No transcendental function, and no number drawn from the random source.
6. **A particle under the ground** goes up freely and is put on the ground by the first update in which it goes down. A burst from inside the ground, such as dust, is thus neither refused nor thrown upwards.
7. **A particle that landed is at rest for good**: neither gravity, spin, a new definition nor another ground moves it. Its age goes on, so that it fades at the end of its life.
8. **The landings of the last update are read by index**, `getLandingCount()` and `getLandingX(index)`: a mark on the ground needs the place of each particle that died there, which nothing else gives once it is removed. Read rather than told by a callback: no call from inside the update, and no allocation. The buffer has the capacity of the pool, since a particle lands once.
9. **The format `lionengine.particles` stays at version `1`** and gains the optional member `ground` (`contact`, `bounces`, `restitution`, `friction`), as `lionengine.background` gained `bands` ([ADR-0439](0439-themes-of-a-level-the-theme-file-and-the-fade.md)). Every file read before is read the same.

## Options considered

### A ground given by a callback, height by place

It serves slopes and platforms. It is one call per particle and per step, with the question of the walls beside the slopes, and a game that needs it has the tile collision of its level to connect. A height is enough for a flat scene; the callback can come later beside it.

### The height of the ground in the definition

The file would hold everything, but the same effect is used at several heights, and a file knows no place.

### `BOUNCE` as a third contact

It needs a rule for what follows the last bounce, which is one of the two others. The number of bounces beside the end says it without a rule.

### An endless bounce until the particle is slow

It needs a speed under which a particle rests, a value to tune against the step and the gravity. The number of bounces is exact.

### A particle that glows ignores the tint

A flash is not darkened by the night. But the additive mode is also used for a light mist or a reflection, and the exception could not be turned off. The emitter that glows is a separate one anyway, since the blend mode belongs to the definition.

## Consequences

- Positive consequences: blood, splinters, sparks, rain and shell cases need no pool of the game; the light of the scene is one call per emitter.
- Costs / constraints: one integer and one `double` more per place of the pool; one test per particle and per step. A ground seen from above, where each particle falls at its own depth, takes one emitter per depth.
- Impact on modules and APIs: `graphics` only: `ParticleContact`, `ParticleEmitter.setTint`, `getTint`, `NO_GROUND`, `setGround`, `getGround`, `getLandingCount`, `getLandingX`, `ParticleDefinitionBuilder.ground`, and four getters and two defaults of `ParticleDefinition`. No dependency. The inspector of the editor shows the new members by the schema; its particle view has no ground.
- Impact on tests and documentation (including Android/DEX compatibility): `ParticleGroundTest`, `ParticleTintTest`, `ParticleGroundExampleTest`, the tests of the builder, of the file and of the schema; [`features/particles.md`](../features/particles.md). `Math.clamp` is on the verified list of Android; no other JDK API.

## Validation

Accepted on the requests of the owner of 2026-12-24, the details reviewed in the pull request.
