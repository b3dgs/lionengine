# ADR-0603 — Cast shadows of the point lights

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (cast shadows, 2026-12-29) and agent (their shape, left to the review of the pull request)
- Related requirements: added: `REQ-SPRITE-023`; kept: `REQ-SPRITE-016`, `REQ-SPRITE-017`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; it adds to ADR-0209, which left the shadows out

## Context

A lighting multiplies the frame by an ambient color and point lights, and a normal map gives a surface its relief. A light goes through everything: a torch in a room lights the next one through the wall.

## Decision

1. **The shapes that stop the light are given by the game** (`Occluder`), apart from the pictures, and placed on the lighting stage with `CommandBuffer.occluder`. A lighting without occluder is drawn by the same code as before, so a game that gives none keeps its pixels and its speed.
2. **Three kinds of edges.** An outline is a solid: it is lit itself, its shadow starts behind it, and a light inside it is not stopped. A line is a thin wall. A face is one side of a solid too large for one outline, such as the ground of a level.
3. **The source of a light has a length** (`lightSize`), a segment across the direction of each pixel. The part of it that an edge hides is computed, not sampled: the half-shadow widens with the distance without noise and without a texture. The size is `0` by default, a sharp border.
4. **The parts hidden by the edges are added up, `1` at most.** Two edges that share an end hide together what one long edge would, with no line of light between them. The cost is that the half-shadows of two shapes one behind the other are a little darker than in reality.
5. **The hidden part multiplies the whole term of the light**, normal map included. The ambient color stays.
6. **On the GPU, the alpha of the light map holds the hidden part** of one light at a time: no other target, and OpenGL ES 2.0 is enough.
7. **The walls of a tile map are read from its collision** (`TileShadows`): the borders of the solid tiles in view, joined in line.

## Options considered

### A shadow map: the distance to the nearest wall in each direction, in a texture

Its cost does not depend on the number of edges, but it needs a target of high precision or a packing of the distances in four channels, its resolution shows on long shadows, and a soft border needs many samples.

### Shapes taken from the opacity of the pictures

Nothing to give, but the light would stop at each hair of a sprite seen from the side, and the CPU renderer would walk every pixel towards every light.

### The largest of the hidden parts instead of their sum

Right for two shapes one behind the other, but it leaves a line of light at each corner of a wall.

## Consequences

- Positive consequences: the light stops at the walls, on every renderer, and a level gets it from its collision with one call.
- Costs / constraints: a light that has a shadow is drawn alone after its shadows, two calls more on the GPU, and each shadow costs the area it covers. A phone without high precision in its fragment shaders would show rough borders.
- Impact on modules and APIs: `render-api` gets `Occluder`, `LightShadows` (for the renderers), `CommandBuffer.occluder`, `lightSize` and `lightShadows`; `tilemap` gets `TileShadows`; the records of `test-support` hold the occluders. No dependency.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/lights-and-layer-effects.md`](../features/lights-and-layer-effects.md); no new Java API.

## Validation

`ShadowBackendContract`, which compares every pixel with rays counted one by one, on every renderer; `ShadowPanel` of the examples on each platform.
