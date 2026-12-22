# ADR-0460 — The viewport clip computed once, the shared filter registry

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-FILTER-003`; kept: `REQ-RT-005`, `REQ-SPRITE-010`, `REQ-SPRITE-017`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0064](0064-custom-filter-registration-and-cpu-chain-of-render-awt.md) decisions 1 and 2 (a filter without any implementation is refused at its registration) and [ADR-0047](0047-render-api-texture-pixel-data-and-shader-resource-keys.md) decision 1 (an explicit prepare refuses a texture the context cannot hold)

## Context

The review of 2026-12-22 found in the render contracts and the two renderers that:

- twelve classes computed the clip of a viewport by hand, half of them adding in `int`, so a viewport that ends beyond the `int` range was drawn by some and not by others (PLAT-8); on AWT an effect under such a viewport ended the present with an `ArrayIndexOutOfBoundsException`;
- the registry of the custom filters was written in `render-awt`, in `render-opengl` and in the recording backend, and the search of the last lit layer, the pixel formulas and the scissor several times (PLAT-9);
- a texture larger than the context can hold was drawn as nothing, without a message (PLAT-15);
- `CustomFilter` made each filter write a method that returns `null`, and a filter without any implementation was accepted (PLAT-16);
- a renderer without shaders of the game still asked for `new Resources()` (USE-24).

## Decision

1. **`Viewport` refuses a rectangle that ends beyond `Integer.MAX_VALUE`** (`x + width` or `y + height`), with an `IllegalArgumentException`. "Up to the end" is `Integer.MAX_VALUE - x`.
2. **The clip is computed once, in `render-api`.** `RenderCommand` and `RenderStage` give `getClipLeft(targetWidth)`, `getClipTop(targetHeight)`, `getClipRight(targetWidth)` and `getClipBottom(targetHeight)`: bounds in `[0, target]`, left at most right and top at most bottom, equal when nothing is visible, the guard band included in the width. They take the size of the target drawn on, not that of the buffer: a backend draws at the logical size of the platform, which differs from the size of a buffer the game has not resized yet.
3. **`FilterRegistry`** holds the rules of `RenderBackend.register` and the parameter values for every backend: `check(filter)` refuses an invalid filter and gives its values, then `add(filter, values)` registers it once its implementation is ready. The backend keeps its implementations and says which filters it supports.
4. **`LitEntries`** tells which entries of a frame a lighting stage reads. It is a type of its own because `CommandBuffer` is at the method limit of Sonar.
5. **`CustomFilter.getFragmentShader()` and `getCpuFilter()` return `null` by default**: a filter names only what it implements. `register` refuses a filter with neither a fragment shader, nor passes, nor a `CpuFilter`; a vertex shader alone counts as none.
6. **`FilterPass.engine(shader, scale)`** makes the usual pass of a shader written for the engine.
7. **`TextureStore.prepare` throws** an `IllegalArgumentException` for a texture larger than the current GPU context can hold; the texture stays alive. A CPU backend and a backend without a current context refuse nothing. `create` checks no limit, and a texture drawn without having been prepared is still drawn as nothing.
8. **`GlRenderBackend(Platform)`** is the constructor of a game without shaders of its own.

### Internals

9. In `render-awt`, `AwtPixels` holds the formulas of the general loops; `AwtScaled` and the raster fast loops keep theirs, whose rounding matches Java2D on purpose. In `render-opengl`, `GlScissor` holds the box and the call, `GlQuads.createIndices` the indices of the quads.

## Options considered

- **Clip bounds without a parameter, filled from the frame of the buffer.** Rejected: with a buffer of another size than the platform, AWT would index outside its arrays.
- **Log a texture too large and go on.** Rejected: the player would see a scene without its background; a fault is reported at the call that causes it ([ADR-0017](0017-fixed-step-game-loop.md)). A game that prepares its images fails at its loading, not in the middle of a level.
- **`CommandBuffer.getLastLitLayer()`.** Rejected: one method more than the limit.
- **Merge the pixel loops of `AwtScaled`, `AwtRaster` and `AwtLines`.** Rejected: they look alike and round differently on purpose.

## Consequences

- **Positive consequences:** the renderers agree on every viewport; a new backend gets the registration rules and the clip from `render-api`.
- **Costs / constraints:** a game that prepares an image too large for a phone now fails there at its loading. The loops of `render-awt` that use `AwtPixels.combine` were measured 3 to 7 % slower on a loaded machine; the budgets hold.
- **Impact on modules and APIs:** `render-api` gains `FilterRegistry`, `LitEntries`, the clip getters and `FilterPass.engine`; `render-awt`, `render-opengl`, `test-support` follow. `RecordedStage.viewport()` gives the x set on the buffer under a guard band, as `RecordedCommand` did. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `RenderBackendContract` gains `testViewportToTheLargestEdge` and `testRegisterWithoutImplementation`; `FilterRegistryTest`, `LitEntriesTest`, `AwtPixelsTest`, new cases in `ViewportTest`, `CommandBufferTest`, `GlTexturesTest`. No JDK API is added.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. The batch asked whether to keep the size parameter of the clip getters and `FilterPass.engine`, which no main class calls yet: both are kept. Still open: the second read API of `CommandBuffer` (`OQ-294`) and `ColorCapability` (`OQ-293`). Not checked in this batch: a physical Android device.
