# ADR-0618 — Line palettes with shaders and meshes

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (line palettes work with shaders and meshes, 2026-12-29) and agent (the order and the shape, left to the review of the pull request)
- Related requirements: changed: `REQ-SPRITE-020`, `REQ-SPRITE-021`, `REQ-RASTER-001`; kept: `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes [ADR-0581](0581-shaders-of-the-game-on-single-entries.md) decision 6

## Context

An entry had either a raster, its colors replaced by those of a line palette, or a shader or a mesh, which ignored the raster. A game whose art is made of palettes per line gives a raster to nearly every entry: no shader and no mesh was of use to it, and its grounds in perspective took one entry per line.

## Decision

1. **The raster comes first**: it replaces the color of a texel as it is read, then come the shader, the colors of the vertices, the tint, the opacity and the blend mode. A flash or a dissolve is so written once, for the colors the player sees, and works the same on a sprite without raster.
2. **Every texel a shader reads takes the colors of the line being drawn**, not those of the line where this texel would be. The line of another texel depends on the scale, the turn and the mesh of the entry, which a fragment does not know; the neighbours an outline or a distortion reads are close.
3. **The second texture keeps its colors.** The index map describes the texture of the entry only.
4. **On a GPU, a shader has two programs**, without and with a raster, both compiled by `prepareShader`, which answers `true` when both run. One program with a switch would make each entry without raster pay two more texture reads.
5. **A part that cannot run removes itself only.** A dead or too large raster leaves the shader and the mesh; a refused shader leaves the raster and the mesh, and is logged once.
6. **The second texture of a material is on the fourth texture unit**, after those of a raster, in every program: no unit has two meanings. OpenGL ES 2.0 guarantees eight.
7. **A ground in perspective is a mesh of one strip per line**, not a raster on a line table: the mesh gives the zoom of each line and needs no third path.

## Options considered

### The shader first, then the line palette

The palette replaces colors by the slot of a texel; the color a shader returns has no slot.

### A pass that recolors into a texture

Each recolored sprite drawn into a texture of its own, then with the shader: no new program, but a change of target per sprite, and the line of the frame is lost.

### A raster in a texture drawn into

Its lines are not those of the frame, which a line palette describes. It stays refused.

## Consequences

- Positive consequences: effects on sprites colored by line palettes, and a ground of a hundred lines and more in one entry and one draw call.
- Costs / constraints: a shader is compiled twice; two entries with different line palettes are two draw calls.
- Impact on modules and APIs: `render-awt` and `render-opengl`; no signature changes. An entry that gave both a raster and a material or a mesh is now drawn with both.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/materials-and-meshes.md`](../features/materials-and-meshes.md), [`features/raster-effects.md`](../features/raster-effects.md); no new API of the platform; the shaders stay GLSL ES 1.00.

## Validation

`MaterialBackendContract` on `render-awt` and on desktop OpenGL: a mesh against the plain entry with the same raster, a ground of one strip per line, the texels a shader reads. `GroundExample` in the panel checked on every platform.
