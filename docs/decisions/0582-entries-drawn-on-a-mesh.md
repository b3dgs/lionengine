# ADR-0582 — Entries drawn on a mesh

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (textured meshes, 2026-12-29) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-SPRITE-021`; kept: `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

An entry was a rectangle, turned and scaled as a whole. A flag, a cape or a surface of water needed many thin entries, with visible steps.

## Decision

1. **A mesh is a property of an entry, not another kind of command.** It takes the place of the rectangle: the order, the layers, the viewport, the tint, the blend mode and the material need no second set of rules.
2. **Its vertices are in the space of the picture**, pixels from the corner of the source rectangle: a mesh that is not deformed draws what the entry drew.
3. **Indexed triangles with a color per vertex**, moved by the game on the CPU. No vertex shader: a two-dimensional game moves some hundreds of vertices, and the CPU renderer needs them anyway.
4. **The buffer refers to the mesh, without a copy**, as to a line table: copying each mesh at each frame would cost more than the drawing.
5. **What a vertex shows beyond the rectangle is repeated or clamped by the engine**, never by the texture unit, so that a picture inside an atlas repeats too.
6. **A pixel belongs to the triangle that holds its center, one edge in**, as the fill rule of OpenGL, so that the two renderers draw the same pixels and a translucent mesh has no seam.
7. **No normal map.** A bent picture would need its normals turned triangle by triangle; the mesh is lit evenly until a game needs more.

## Options considered

### A mesh kept in the memory of the graphics card

Faster for a large mesh that never moves. The meshes of a two-dimensional game move at each frame, and a second path would double the tests.

### Strips and grids only

Enough for water and flags, not for a figure or a shape cut by the game.

## Consequences

- Positive consequences: soft shapes with one entry, and the base of deformable figures.
- Costs / constraints: an entry with a mesh breaks the batch of the sprites around it; a mesh of more than 512 triangles takes several draw calls.
- Impact on modules and APIs: `render-api` gets `Mesh` and `CommandBuffer.mesh`. No dependency.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/materials-and-meshes.md`](../features/materials-and-meshes.md); APIs of Android 26 only.

## Validation

`MaterialBackendContract`, `MeshTest`, `EntryTrianglesTest`, and the flag of the examples on every platform.
