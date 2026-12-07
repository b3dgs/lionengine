# ADR-0223 — Normal maps batch 3: the normal map of an entry, the light height and the details of the backends

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (answers of 2026-12-07 in the batch session to the two questions of decisions 1 and 2: the recommended option of each); the other points by the agent, under the delegation of lights-and-layer-effects batch 3 (new signatures implementing the VALIDATED [`features/lights-and-layer-effects.md`](../features/lights-and-layer-effects.md), `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-SPRITE-017`; keeps `REQ-SPRITE-016`, `REQ-SPRITE-014` and `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It applies decision 4 of [ADR-0209](0209-lights-normal-maps-and-effects-after-a-layer.md) and completes its decisions 7 and 8 (the normal image of the OpenGL and AWT backends)

## Context

The feature page ("Normal maps") states the normal map of an entry, set by a chained setter, the file convention, the normal image with its coverage rule, the rotation and flip of the normals, the diffuse factor `D = max(0, n · normalize(l))` and the height of a light, half its radius by default. It leaves to the pull request of batch 3 the signatures of the normal map and of the light height (a chained setter on the last light, or a parameter of `light`), how a backend and the recording backend read them, and does not say what `D` is when `l` is the zero vector, which entries a backend draws into the normal image, what a normal-map handle that is not alive reads as, what a texel of the source rectangle outside the normal map reads as, and whether the draws of the normal image count as draw calls.

## Decision

1. **Normal map (owner answer).** `CommandBuffer normalMap(int texture)` sets the normal map of the last entry and returns the buffer, as the other chained setters; `CommandBuffer.NO_NORMAL_MAP`, `0`, means none and is the value of each `add`. A texture handle of a `TextureStore` is positive, so `0` is never a handle (`TextureStore.create`, checked by `RenderBackendContract.testTextures`); `normalMap` checks no handle, as `add` does not. A backend reads it with `getNormalMap(entry)` or `RenderCommand.getNormalMap()`; `RecordedCommand.getNormalMap()` records it.
2. **Light height (owner answer).** `light(x, y, radius, color, intensity)` returns the buffer instead of nothing, and `CommandBuffer lightHeight(float height)` sets the height of the last light added since the last `clear()`, in pixels above the frame plane: finite and not negative, else `IllegalArgumentException`; without a light since the last clear, `IllegalStateException`; nothing is changed then. A light is `radius / 2` high until set. A backend reads it with `RenderStage.getLightHeight(light)`; `RecordedLight` gains a `height` component.
3. **Zero light vector.** When `l = (x_k − p_x, p_y − y_k, h_k)` is the zero vector (a light of height `0` at the center of the pixel), `D_k = 1`: the light is in the plane of the pixel, which has no direction toward it.
4. **Entries drawn.** The normal image is drawn only in a frame with a lighting stage and an entry with a normal map at a layer lower than or equal to the layer of the last lighting stage; only the `NORMAL` entries of those layers write it, in the presentation order, up to each lighting stage before it runs. An entry of a higher layer is read by no lighting and writes nothing.
5. **Missing normal.** A normal-map handle that is not alive (released, never created) reads as no normal map; a texel of the source rectangle outside the normal map (a normal map smaller than the texture) reads as no normal, as does a texel decoding to the zero vector. The normal map is read with the texel coordinates of the entry's texture, so a normal map of the size of its texture is read texel for texel.
6. **Encoding.** The normal image keeps the normal after rotation and flip, encoded `round((n + 1) × 127.5)` per component, the rounding half up; a lighting decodes it `normalize(2 × c / 255 − 1)`. `render-awt` keeps *no normal* as `0` and a normal as an opaque pixel; `render-opengl` keeps *no normal* as an alpha of `0` and a normal as an alpha of `1` in a target of the logical size. The coverage rule is `texel alpha × tint alpha × alpha ≥ 0.5`, the alphas in `[0, 1]`: an entry drawn with an opacity of exactly one half writes its normal.
7. **OpenGL.** The normal image is drawn by its own program (the entry's texture on unit 0, its normal map on unit 1, a uniform telling whether the batch has a normal map), blending off, the scissor test giving the viewport of each entry, in batches of 256 quads; a light-map program reading the normal image is used only in a frame that draws it, a frame without normal maps drawing no normal image and using the program of batch 2. The draws of the normal image are not counted by `getDrawCalls`, as the draws of the stages are not. A light vertex carries the height in radius units, so that the precision of OpenGL ES 2.0 is enough far from the origin.
8. **AWT.** The normals of an entry are drawn by the inverse of the transform of its colors at each pixel center (nearest texel), and the rotation and flip applied on the CPU in `double`; the normal image is one `int` array of the logical size, made at the first frame that needs it and filled with *no normal* at the start of each frame that draws it.

## Options considered

- **Taken**: decisions 1 and 2 as answered by the owner (the recommended option of each); the others as stated.
- Decision 1: `-1` for none (a handle `0` would then be allowed and `normalMap(0)` could not be told from a mistake); an `OptionalInt` getter (an allocation per read).
- Decision 2: a sixth parameter of `light` (every call writes the default; a breaking change for each game call of batch 2); a height relative to the radius (a light of a fixed height that grows would then move up).
- Decision 3: `D = 0` (a light in the plane of the pixel would darken the pixel under it).
- Decision 4: drawing every entry into the normal image (a second draw of entries no lighting reads).
- Decision 7: one program with a uniform switching the normal image off (a texture read and a branch per fragment in every lit frame).

## Consequences

- Positive: sprites and tiles with relief under a moving light, with the same pixels on the CPU and the GPU within 2 units; a frame without normal maps costs nothing more; a steady frame with normal maps allocates nothing on `render-awt` and over the fake OpenGL binding.
- Costs: `light` returns the buffer (a source-compatible change; a call compiled against batch 2 must be compiled again); two methods and one constant on `CommandBuffer`, which reaches 50 methods; one getter on `RenderStage`, `RenderCommand` and `RecordedCommand`; a component of `RecordedLight`.
- Modules and APIs: `render-api` (`CommandBuffer`, `RenderCommand`, `RenderStage`, the `TextureStore` Javadoc), `render-awt` (`AwtNormals`, `AwtSampler`, `AwtLighting`), `render-opengl` (`GlNormals`, `GlNormalQuads`, `GlLights`, `GlShaders`, `GlStages`), `test-support` (`RecordedCommand`, `RecordedLight`, `RecordedStage`). No new dependency; GLSL ES 1.00 and two texture units, already used. Android/DEX: `Math.sqrt`, `Math.cos`, `Math.sin`, `Math.toRadians`, `Arrays.fill`, API 1.
- Tests and documentation: `CommandBufferTest`, `RenderBackendContract` (a flat normal map, one facing a light and one facing away, a rotated and a flipped entry, an entry without a normal map over a normal-mapped one, an `ADDITIVE` entry writing no normal), `GlRenderBackendTest`, `AwtFrameAllocationTest`, `RecordingBackendTest`, `DesktopRendererParityTest`, `AndroidRenderParityTest.testNormalMapParity`; the feature page, `engine-features.md`, the API index, the traceability matrix.

## Validation

ACCEPTED on 2026-12-07: decisions 1 and 2 from the owner's answers in the batch session; the others under the delegation stated above, reviewed in the pull request of the batch.
