# ADR-0196 — Blend modes of render command entries: normal, additive and multiply

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answers of 2026-12-06 to `OQ-210`, `1ok 2ok 3ok 4ok 5ok 6ok`: the recommended option of each point); decisions 7 to 11 are the details chosen by the agent in batch 7 of [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md), reviewed in its pull request; rank 2 (first half) of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-SPRITE-014` (new, Should, VALIDATED on 2026-12-06); `REQ-SPRITE-010` amended (an entry holds its blend mode); keeps `REQ-SPRITE-008`, `REQ-PERF-001` and `REQ-FILTER-001`
- Open questions resolved: `OQ-210` (points 1 to 6)
- Supersedes / superseded by: none; extends [ADR-0026](0026-graphics-pixels-cache-transforms-animation-and-commands.md) (an entry gains a field) and [ADR-0156](0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md) (`RenderCommand` gains its getter)

## Context

`CommandBuffer` draws tinted textures, each combined with the frame under it by straight-alpha source-over blending. A glow, a light, a spark or a fire adds light to what it covers, and a shadow or a light map darkens it; neither can be drawn as source-over. Every 2D engine compared in the gap analysis offers at least these two modes, and particles (rank 3 of the analysis) need the additive one. Drawn primitives (line, rectangle, circle), the second half of rank 2, are a separate batch (batch 8 of the feature page) and are not decided here.

## Decision

1. **Modes.** An enum `BlendMode` in `render-api` with three values: `NORMAL`, `ADDITIVE` and `MULTIPLY`. No other mode (screen, subtract, minimum, maximum) is offered until a game needs one.
2. **API.** The mode is a field of each entry. `CommandBuffer.blend(BlendMode)` sets it on the last entry, as the other chained setters do; each `add` starts the entry at `NORMAL`; `getBlend(entry)` reads it, and `RenderCommand.getBlend()` gives it to a backend after `read`. The buffer keeps it as one more parallel primitive array, of `byte` ordinals, grown with the others, so steady state allocates nothing. `null` is refused with `IllegalArgumentException`, `blend` before any entry with `IllegalStateException`.
3. **Formulas.** With `d` a channel of the frame, `s` the matching channel of the texel multiplied by the tint (`texel × tint / 255`) and `a` the opacity (`texel alpha / 255 × tint alpha / 255 × alpha`):
   - `NORMAL`: `d' = s × a + d × (1 − a)`, as before;
   - `ADDITIVE`: `d' = min(255, d + s × a)`;
   - `MULTIPLY`: `d' = d × (1 − a + a × s / 255)`.

   The logical frame stays opaque: no mode changes its alpha. A CPU backend rounds each channel half up; a GPU backend agrees within 2 units per channel, the tolerance of the parity tests.
4. **Order.** Unchanged: ascending layer, then submission order (ADR-0026). The mode never reorders entries; a backend that batches draws breaks its batch where the mode changes.
5. **Capability.** Every backend draws every mode; there is no capability query and no fallback (unlike the color effects of ADR-0056). A backend that cannot draw them all does not implement the contract: a later backend in that case is refused when it is attached, a rule its batch writes. The three backends of today (`render-awt`, `render-opengl` on the desktop and on Android, the recording backend of `test-support`) draw or record every mode, so no code checks it.
6. **Requirements.** `REQ-SPRITE-014` (Should) states the modes and their formulas; `REQ-SPRITE-010` lists the blend mode among the fields of an entry.
7. **OpenGL (`render-opengl`, the desktop and Android).** The sprite fragment shader writes its color premultiplied by its alpha (`vec4(color.rgb * color.a, color.a)`), so that each mode is one blend function of OpenGL ES 2.0 (`glBlendFuncSeparate`, already used): `NORMAL` `(ONE, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA)`, the same picture as the former straight-alpha function within the tolerance; `ADDITIVE` `(ONE, ONE, ZERO, ONE)`; `MULTIPLY` `(DST_COLOR, ONE_MINUS_SRC_ALPHA, ZERO, ONE)`. The mode is part of the batch key with the texture and the viewport: the function is set to `NORMAL` at the start of the frame and again at each change. No new function of the binding, two new constants (`ZERO`, `DST_COLOR`) of OpenGL ES 2.0. The output filters run after the entries with blending disabled, as before.
8. **AWT (`render-awt`).** Java2D has no additive or multiply composite on its standard pipeline, and a custom `Composite` creates a context at each draw. A `NORMAL` entry is drawn as before. Another entry is drawn by Java2D, with the same transform, sampling and tint, onto a scratch image of the logical frame size (`TYPE_INT_ARGB_PRE`, created at the first blended entry, copied in with `AlphaComposite.Src`); the pixels inside the transformed bounds of the entry (one pixel of margin) and its viewport are then combined with the frame on the CPU by the formula of the mode, and the scratch area is cleared. The result is the formula exactly for opaque texels and within 1 unit for translucent ones (the premultiplied scratch rounds them). The cost grows with the area of the blended entries; the scratch arrays grow to the largest area once, then nothing is allocated.
9. **libretro.** `render-libretro` is unchanged: its presets filter the whole presented frame after the entries are drawn, and a mode applies to entries only.
10. **Sprites and tile maps.** `Sprite`, `BitmapFont`, `ParallaxLayer`, `ScreenFlash`, `TileMap` and `TileMapChunks` keep writing `NORMAL` entries; none gains a mode in this batch (a game sets one on the entry it adds, and the particles of rank 3 will set theirs). `TileMapChunks` ([ADR-0158](0158-cached-tile-map-chunks-baked-into-textures.md)) bakes each chunk from the pixels of the tileset through `TextureStore.create`, never from entries, and draws a chunk as one `NORMAL` entry: a blended entry is never baked.
11. **Tests.** `RenderBackendContract` checks the pixels of each mode for a white, a mid-grey and a half-transparent source and for a faded source over a known color, the order with mixed modes, and the default, through a hook `readFrame(backend)`: a binding that can read the pixels its backend draws (`render-awt`) overrides it, the others (the fake OpenGL binding, the recording backend) keep its empty default and those checks are skipped. The fake OpenGL binding records the blend factors of each draw, to check the function per mode and one batch break per change. `DesktopRendererParityTest` (AWT against OpenGL on the desktop) and `AndroidRenderParityTest` (OpenGL ES on a device against the formulas) each draw an additive and a multiplied square.

## Options considered

- **Taken for each point**, see `OQ-210`: three modes; a field per entry with a chained setter, `NORMAL` by default; the formulas above with an opaque frame; the order unchanged; every backend draws every mode; a new requirement plus the amended `REQ-SPRITE-010`.
- Point 1: more modes (screen, subtract, minimum, maximum). More formulas to keep equal on the CPU and the GPU, for no game that asks for them; one enum value each can come later.
- Point 2: a blend state on the buffer applying to the following entries, as the viewport does. Fewer calls for a run of glows, but a mode left set leaks into the next entries of another owner (a sprite after a particle system); a mode per layer ties the drawing order to the mode.
- Point 3: a multiply ignoring the opacity (`d' = d × s / 255`). A shadow could not fade out.
- Point 4: grouping the entries of a layer by mode to save draw calls. It changes the picture where they overlap.
- Point 5: a capability query with a fallback to `NORMAL`, as for the color effects. A game would need two ways to draw its lights, and every backend can draw the three modes.
- Point 6: `REQ-SPRITE-010` amended only. The formulas and the parity rule are a requirement of their own, tested by their own tests.

## Consequences

- Positive: glows, lights, fire and sparks (additive), shadows, tinted glass and light maps (multiply) drawn by every backend with the same pixels; the base for particles (rank 3) and lights (rank 19).
- Costs: on AWT, a blended entry costs a CPU pass over its area; on OpenGL, one more draw call at each change of mode in the drawing order. `CommandBuffer` holds one more byte per entry of capacity.
- Modules and APIs: `render-api` (`BlendMode`, `CommandBuffer.blend` and `getBlend`, `RenderCommand.getBlend`), `render-awt`, `render-opengl` (shared with Android), `test-support` (`RecordedCommand.getBlend`); no new dependency, no new module.
- Tests and documentation: the contract, unit, allocation and parity tests of decision 11; `GlowExample` (an additive glow over a background) and its test; `api-index.md`. Android/DEX: no new Android API, only constants of OpenGL ES 2.0 and an enum of `render-api`; the shader stays GLSL ES 1.00.

## Validation

Owner answers of 2026-12-06 to `OQ-210` (`1ok 2ok 3ok 4ok 5ok 6ok`). Tests: `CommandBufferTest` (`testBlend`, the default, the read path, growth, steady state with mixed modes), `RenderBackendContract` (`testBlendModes`, `testBlendOrder`, `testBlendDefault`), `AwtFrameAllocationTest.testBlendedAllocatesNothing`, `GlRenderBackendContractTest.testBlendFunctions`, `RecordingBackendTest`, `GlowExampleTest`, `DesktopRendererParityTest` (platform test) and `AndroidRenderParityTest.testBlendParity` (device test).
