# ADR-0479 — Tint and alpha required of every backend, a filter prepared before its request

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-SPRITE-004`, `REQ-FILTER-003`; kept: `REQ-SPRITE-010`, `REQ-RASTER-001`, `REQ-FILTER-007`, `REQ-FILTER-008`
- Open questions resolved: `OQ-293` (option A), `OQ-317` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0056](0056-sprite-color-transforms-mask-grading-capability-and-bake.md) decisions 4 and 5 (the types `ColorEffect` and `ColorCapability`, the split by what a backend applies, the CPU path of a tint or an alpha the backend lacks); completes [ADR-0460](0460-viewport-clip-computed-once-and-the-shared-filter-registry.md) decision 7 (`prepare` refuses a texture too large) with the index maps and the line palettes, without changing it

## Context

- Every `RenderBackend` was a `ColorCapability` which a game asked whether the tint and the alpha of an entry are applied. Every backend of the engine answered yes; only the recording backend of the tests could say no (`OQ-293`, finding PLAT-19).
- A GPU backend compiles the shaders of a custom filter at its first use. A shader the driver refuses, such as one of an imported libretro preset, ended the loop at the next present, after a player chose it in a menu (`OQ-317`, finding PLAT-15).
- Since [ADR-0460](0460-viewport-clip-computed-once-and-the-shared-filter-registry.md), `TextureStore.prepare` refuses a texture the graphics card cannot hold, but it still accepted an index map or a line palette the card cannot hold: the entry was drawn without its raster, and nothing said why. This was a to-do of the review report.

## Decision

1. **Every backend applies the tint and the alpha of an entry.** `ColorCapability`, `ColorEffect` and `RenderBackend.isSupported(ColorEffect)` are removed; `RenderBackendContract.testTintAndAlpha` checks the pixels in place of the query.
2. **The split of a `ColorTransform` takes no argument**: `getFramePart()` keeps the tint and the alpha, `getBakedPart()` the mapping, the grading and the mask. A game that wants the tint and the alpha in the pixels bakes the whole transform, `cache.bake(image, transform)`.
3. **`boolean RenderBackend.prepare(OutputFilter)` tells whether a filter can run on the current context.** A settings menu calls it before it requests the filter, and keeps the filters of the player when the answer is `false`. A GPU backend compiles and links every shader of the filter, which stay ready for the first frame. `false` means that the backend does not implement the filter or that the driver refuses one of its shaders; `null` is an `IllegalArgumentException`.
4. **`TextureStore.prepare` refuses an index map or a line palette the current GPU context cannot hold** with an `IllegalArgumentException`; the resource stays alive. A CPU backend and a backend without a current context refuse nothing, as for a texture.

## Details chosen by the batch

- `prepare(OutputFilter)` is abstract, not a default method that answers as `isSupported`: a GPU backend that forgot it would give a wrong answer. Every `RenderBackend` written outside the engine must add it; a CPU backend returns `isSupported(filter)`.
- Without a current context nothing is compiled and the answer is the one of `isSupported`.
- A filter that is not implemented or not registered gives `false`, not an exception.
- After `false`, the filter stays registered, `isSupported` still answers `true` for it, and `prepare` tries again at each call. Requesting it anyway still ends the next present with the exception and the log of the driver ([ADR-0017](0017-fixed-step-game-loop.md) kept).
- The standard filters are tried too: `HQ3X` also prepares `HQ2X`, which it is drawn as below a scale of 3. `NONE` and `BILINEAR` have no program of their own.
- `prepare` does not give the log of the driver: the question asked for an answer, not a reason. Whether a game should get it is `OQ-329`.
- An index map is refused when its rectangle starts at or beyond the maximum size, exactly when the entry loses its raster. One that starts below and passes the maximum is still accepted and cut, as before.
- A line palette is refused when a side of its texture, a power of two, passes the maximum.
- Messages: `Index map beyond the maximum texture size of the context, 4: 3x2 at 4,0` and `Line palette larger than the maximum texture size of the context, 4: 3 colors, 5 lines`.
- `RecordingBackend.refuse(filter)` (`test-support`) makes `prepare` answer `false`, as a driver does. It has no way back: no test needs one. `RecordingBackend.setSupported(ColorEffect, boolean)` is removed.
- `LibretroExample.choose(backend, platform)` shows the call of a settings menu.

## Options considered

- **Keep the capability for a backend to come** (`OQ-293`, B). Rejected: a query that is always true is a branch no game can test, and a backend that lacks the tint would draw a wrong game.
- **The refused filter dropped from the chain with a reason in the effective result** (`OQ-317`, B). Not chosen: the driver is known at the first present only, after the result was given.
- **The fail-fast rule alone** (`OQ-317`, C). Not chosen: it is right for the shaders of the engine, harsh for a file the player chose.

## Consequences

- **Positive consequences:** a preset the driver refuses is an option shown as not available; a raster the card cannot hold fails at the loading, not silently in the level; two types fewer in `render-api`.
- **Costs / constraints:** `prepare` may take as long as a loading. Its answer covers the shaders only: the render targets of the passes follow the size of the window and are made with the frame, so a preset with a very large pass can still fail at `present`.
- **Impact on modules and APIs:** `render-api`, `render-awt`, `render-opengl`, `graphics`, `test-support`. A game that asked for `ColorEffect` deletes the question: the answer was always yes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `GlRasterTest.testPrepareTooLarge` failed before the correction. New: `RenderBackendContract.testPrepareFilter` and `testTintAndAlpha`, `GlRenderBackendTest.testPrepareRefused` and `testPrepareStandard`, `GlPassFilterTest.testPrepare`, `RecordingBackendTest.testRefuse`, `LibretroExampleTest.testChoose`, and the platform test `LibretroLwjglTest.testPrepare`, where a real driver refuses a broken shader. Removed with the CPU fallback: `testColorEffects`, `ColorTransformExampleTest.testCpuFallback`. No JDK API is added.

## Validation

The two options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. Open: `OQ-329` (the text of the driver). The platform tests of the desktop ran on software OpenGL (Mesa). Not checked in this batch: the Android build; `PlatformTest` and `GraphicsTest` of `android/verification` were changed without being compiled.
