# ADR-0169 — The real `HQ2X` and `HQ3X` on the CPU and the GPU: `Hqx` in `render-api`, a lookup texture of the rules, and `Scale2x` removed

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (answers of 2026-12-03 to the question round of output-filtering batch 4: decisions 1 to 4); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-FILTER-001`, `REQ-FILTER-004`
- Open questions resolved: none (the four points ADR-0168 decision 4 left to the batch)
- Supersedes / superseded by: supersedes decisions 1 and 3 of [ADR-0063](0063-render-awt-cpu-filters-scale2x-stand-in.md) and decision 7 of [ADR-0144](0144-android-screen-modes-display-modes-and-gpu-scale2x.md) (`Scale2x` standing in for `HQ2X`), and the "until then" clause of [ADR-0025](0025-filter-implementation-shaders-and-display-settings.md) decision 1 and of [ADR-0033](0033-media-defaults-module-names-filters-graphics-data-audio.md); completes [ADR-0168](0168-hqx-license-record-and-hq3x.md) decision 4

## Context

[ADR-0168](0168-hqx-license-record-and-hq3x.md) recorded the license of the hqx rules (LGPL-2.1-or-later, ported from `src/hq2x.c` and `src/hq3x.c`) and added `HQ3X` as a standard scaling identifier. It left four points to output-filtering batch 4: the identifier and fallback of `HQ3X`, what both filters draw below their scale, the GPU form of the 256 rules, and the thresholds. Until this batch, `HQ2X` was drawn by `Scale2x` on `render-awt` (ADR-0063) and on `render-opengl` (ADR-0144).

The reference code compares each neighbour of a pixel with the pixel in YUV, builds an 8-bit pattern, and runs a `switch` of 161 case groups per scale. Some cases also test whether two side neighbours are distant (`Diff(w2, w6)`, `Diff(w6, w8)`, `Diff(w8, w4)`, `Diff(w4, w2)`), so a rule depends on the pattern, on these four "edge" bits and on the target pixel of the block. Each rule blends at most three neighbours with weights that are multiples of 1/16.

## Decision

1. **Identifier and fallback of `HQ3X` (owner).** `OutputFilter.HQ3X` has the identifier `"lionengine:hq3x"`, of the kind `SCALING`. Its fallback is `HQ2X`; the fallback order is `HQ3X` → `HQ2X` → `BILINEAR` → `NONE`.
2. **Below the scale (owner).** At a presentation scale of at least 3 on both axes, `HQ3X` triples the logical frame; between 2 and 3 it is drawn as `HQ2X`; below 2 as `NONE`. `HQ2X` doubles the frame at a scale of at least 2 and is drawn as `NONE` below (unchanged). The enlarged frame is then sampled nearest-neighbor to the presentation geometry. The effective result names the filter the game asked for, as before (ADR-0063 decision 1): no other filter is applied in its place.
3. **GPU form (owner).** The rules are a lookup texture per scale, read by one fragment shader per scale.
4. **Thresholds (owner).** The reference values: `Y` 48, `U` 7, `V` 6, fixed. A game cannot change them; `HQ2X` and `HQ3X` have no parameter.
5. **One CPU implementation, in `render-api` (agent).** The public final class `com.b3dgs.lionengine.render.Hqx` (a `CpuFilter`, `@since 11.0.0`) is the CPU scaler of both scales and the single source of the rules:
   - `new Hqx(scale)` for a scale of 2 or 3; `apply` enlarges a packed `0xAARRGGBB` frame, the neighbours beyond an edge being the nearest edge pixel;
   - `scaleOf(OutputFilter, double, double)` gives the scale a filter draws at for a presentation scale (decision 2): 3, 2, or 0 for `NONE`;
   - `getRule(pattern, edges, pixel)` gives a packed rule, which the GPU form reads (decision 7);
   - the public constants `PATTERNS`, `EDGE_STATES`, `SLOT_BASE`, `CENTER`, `MIN_SCALE` and `MAX_SCALE` describe that encoding.

   It sits in `render-api` beside `CpuFilter` so that `render-awt` draws with it and `render-opengl` builds its textures from it without depending on each other (`modules.md`), and so that a test on an Android device compares the GPU with it. The 161 case groups of each scale are held in the package-private `HqxRules`, which carries the hqx notice of ADR-0168 decision 2, as a compact text table expanded once, at class loading, into an `int` array of `16 × 256 × scale²` rules. A missing or unknown entry fails the class loading, and the unit tests check every rule.
6. **The computation (agent).** The YUV values are computed as the reference table does, in `double`, each truncated toward zero (identical to the reference `RGBtoYUV` table on all 16 777 216 colors). Two colors are distant when one of `|ΔY| > 48`, `|ΔU| > 7`, `|ΔV| > 6` holds. Bit `i` of the pattern is set when the `i`-th neighbour other than the center differs from the center and is distant from it. Edge bit 0 is `Diff(w2, w6)`, 1 `Diff(w6, w8)`, 2 `Diff(w8, w4)`, 3 `Diff(w4, w2)`; all 16 states are kept, since some pixels depend on several of them. A rule packs three slots in bits 0-7, 8-15 and 16-23, a slot being `neighbour × 17 + weight` (neighbour 0 to 8, weight in sixteenths, summing to 16; an unused slot is the center with weight 0). Each channel, alpha included, is the weighted sum divided by 16 and rounded down, which equals the shifts of the reference. The YUV values of the source are kept in a buffer of the scaler, created at the first call and again for a larger source: a frame allocates nothing in the steady state.
7. **The lookup texture (agent).** `render-opengl` makes, per scale and per context, an RGBA texture of 256 texels (one per pattern) by `16 × scale²` rows (row `edges × scale² + pixel`, the pixel counted row by row from the top-left of the block); its red, green and blue bytes are the three slots, alpha 255. It is sampled nearest-neighbor, clamped, on texture unit 2 (uniform `u_rules`). The fragment shader (`GlShaders.hqxFragment(scale)`, `#version 100` with the precision header and `#version 120`) reads the 3 × 3 neighbourhood of the source pixel, computes the pattern and the edge state, reads the rule and blends; the frame is enlarged by one pass of a scale of 2 or 3 relative to its source (a `GlPassFilter`, ADR-0135), then sampled nearest-neighbor to the geometry. Divisions add 0.5 before `floor` so that a float rounding does not change a byte. The shaders compile with `glslangValidator` for both versions and both scales.
8. **`Scale2x` removed (agent).** `Scale2x` of `render-awt`, its test and `GlShaders.SCALE2X_FRAGMENT` are removed: nothing else used them. `render-awt` and `render-opengl` report `HQ2X` and `HQ3X` supported, as every standard filter.
9. **Reference data (agent).** The reference outputs are generated from the hqx C code (`hq2x_32` and `hq3x_32` of `github.com/grom358/hqx`) on 3 × 3 neighbourhoods chosen so that each of the 256 patterns is reached with several edge states and with distinct colors: 600 cases per scale, stored as text under `render-api/src/test/resources`, with their origin in a comment header. The C code is not part of the repository.
10. **Parity (agent).** The GPU uses 32-bit floats for YUV: for about 0.02 % to 0.05 % of colors, a component lands one unit away from the `double` result, which changes the pattern only for colors at the exact edge of a threshold. The parity tests use frames whose colors are far from the thresholds. When the ratio of the enlarged frame to the geometry is not an integer (`HQ2X` at a scale of 3), the nearest-neighbor sampling of the two renderers may pick different pixels on the columns and rows that fall exactly between two pixels; `DesktopRendererParityTest` leaves those lines out and compares every other pixel.

## Options considered

- `HQ3X` fallback: `HQ2X` (chosen: the closest look) vs `BILINEAR` directly.
- Below the scale: `HQ3X` drawn as `HQ2X` between 2 and 3 (chosen: no enlarged pixel sampled down) vs `HQ3X` sampled down vs `NONE`.
- GPU form: a lookup texture (chosen: one shader of a few dozen lines, the rules shared with the CPU, no long branch chains on mobile GPUs) vs the rules as GLSL code (hundreds of branches per scale, a second copy of the table).
- Thresholds: the reference fixed values (chosen) vs parameters a game can change (a new public surface with no request).
- CPU class place: `render-api` (chosen: shared by both renderers and by the Android device test) vs a copy in each renderer (two tables to keep equal) vs a new module (no responsibility beyond these classes).
- Rule storage: a text table expanded at class loading (chosen: readable against the C, small bytecode) vs a Java `switch` (very long methods, over the checkstyle complexity limits) vs a binary resource (not reviewable).

## Consequences

- Positive consequences: `HQ2X` has the look its name promises on every renderer; `HQ3X` is new; one table serves the CPU and the GPU, so the renderers agree by construction.
- Costs / constraints:
  - `Hqx` is a new public class of `render-api`, with its constants, documented in `api-index.md`.
  - A texture of 256 × 64 (`HQ2X`) or 256 × 144 (`HQ3X`) texels per context, made at the first use.
  - The float rounding of decision 10 is a known limitation of the GPU form.
- Impact on modules and APIs: `render-api` (`OutputFilter.HQ3X`, `Hqx`, `HqxRules`), `render-awt` (`AwtPresenter`, `AwtFilters`; `Scale2x` removed), `render-opengl` (`GlShaders.hqxFragment`, `GlHqxRules`, `GlFilterProgram.hqx`, `GlFilters`, `GlChain`; `SCALE2X_FRAGMENT` removed).
- Impact on tests and documentation (including Android/DEX compatibility):
  - Tests: `HqxTest` (YUV, threshold, pattern, edges, the 600 reference cases of each scale, every rule, `scaleOf`, allocation), `OutputFilterTest` (identifier, fallback), `AwtPresenterTest` (golden images of the C output, scales, allocation), `GlRenderBackendTest` (shaders, texture made once, scales), `DesktopRendererParityTest` (`HQ2X` and `HQ3X` at scales 2, 3 and 4), `AndroidRenderParityTest` (`testHq2x`, `testHq3x` against `Hqx` on a device) and `RenderTest.testFilterFallback`.
  - Documents: `features/output-filtering.md` (batch 4 done), `dependencies.md` (the port done, in `render-api`), `architecture/contracts.md`, `engine-features.md`, `api-index.md`, `traceability.md`, `roadmap.md`.
  - Android/DEX: `Hqx` and `HqxRules` use only `String`, arrays and `Math`; the shader is `#version 100` with no extension, and the texture is a plain RGBA `GL_UNSIGNED_BYTE` texture of OpenGL ES 2.0.

## Validation

Decisions 1 to 4 approved by the project owner on 2026-12-03 (the recommended option of each point of the question round); the agent details are reviewed in the pull request of output-filtering batch 4.
