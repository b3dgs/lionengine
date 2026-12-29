# ADR-0583 — Commands drawn into a texture

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (drawing into a texture, 2026-12-29) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-SPRITE-022`; kept: `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Everything was drawn again at each frame, on the screen only. A minimap, a mirror or marks left on the ground needed one entry for each of their parts, for ever.

## Decision

1. **A command buffer is drawn into a texture at once**, by `RenderBackend.draw`, outside the frame. The code that draws a scene draws a texture without change.
2. **The handle is the one of a texture**: whatever takes a texture takes it.
3. **The texture holds straight alpha**, as every texture of the engine. The entries are laid on a work picture with premultiplied alpha, the only one in which they add up exactly, then converted.
4. **`draw` replaces and `drawOver` adds.** The texture may be among its own entries, since the work picture is another one.
5. **The pixels are lost with the graphics context, and the game is told** (`isDrawn`). Reading each texture back to the memory would stall the graphics card for a loss that a desktop never has.
6. **Refused rather than ignored**: a stage, a guard band, a raster or a line table is an error, since they depend on the lines of the screen.

## Options considered

### A stage of the frame that copies it into a texture

It gives a mirror, but no picture larger than the screen, and nothing before the first frame.

### Commands kept with the texture and drawn again after a loss

The game would not see the loss, but the marks drawn over the texture for an hour would all have to be kept.

## Consequences

- Positive consequences: a background of thousands of tiles becomes one entry; the base of cast shadows.
- Costs / constraints: `render-opengl` keeps the work pictures of the last four sizes. A drawing leaves the batch and changes the framebuffer: it is made for pictures that rarely change, and for a few that change at each frame.
- Impact on modules and APIs: `render-api` gets `TextureStore.createTarget`, `TargetCommands` and three methods of `RenderBackend`, all with a default. No dependency.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/materials-and-meshes.md`](../features/materials-and-meshes.md); a context of OpenGL ES 2.0 is enough.

## Validation

`MaterialBackendContract`, `GlShapesTest` for the loss of the context, and the minimap of the examples on every platform, on Android after the activity was stopped too.
