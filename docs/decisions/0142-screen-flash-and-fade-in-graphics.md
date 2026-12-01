# ADR-0142 — Full-frame flash and fade in `graphics`

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: the owner
- Related requirements: new `REQ-SPRITE-NNN` (or `REQ-FE-NNN`) to add when accepted (ids assigned then)
- Open questions resolved: `OQ-186` (when accepted and implemented)
- Supersedes / superseded by: none

## Context

No screen effect covers the whole frame. Neon Rally (ADR-0107), Pearl Puff (ADR-0112) and Fox Hop (ADR-0133) each flash the screen by drawing a white image scaled to the logical frame with a fading opacity on a top layer: each game keeps a white image and a countdown and repeats about ten lines (`MatchScene.render`). Scene transitions (`composition`, ADR-0031: "no built-in transition") need the same effect to fade to and from a color.

Existing contracts: `CommandBuffer` entries have scale, opacity and an optional tint (`ColorEffect.TINT`, a capability a backend may lack; ADR-0026); a texture is created through `TextureStore` and released explicitly (ADR-0019); the loop gives an unscaled delta to `render` so presentation-only effects keep animating during pause (ADR-0017); `camera` owns `ZoomCurve` for world-side zoom.

## Decision

1. A class `ScreenFlash` is added to `graphics` (which depends on `render-api`), owned by the scene or game on the runtime thread. It owns a 1 by 1 white texture created through the `TextureStore` it is given, and releases it on `close` (explicit release, no finalizer).
2. State and unit: a start call sets a color (packed ARGB, alpha ignored), a duration in seconds (positive), a start opacity and an end opacity in `[0, 1]` and a curve; a flash is "peak to 0", a fade-out to a color is "0 to 1", a fade-in is "1 to 0"; a fade can hold its end opacity (`1`) until the next start call, so a scene can stay covered while it changes. Time is advanced by an `update` taking the unscaled delta of the frame, so the effect is not slowed by the game time scale or stopped by pause (presentation only, ADR-0017); it never changes simulation state or the random source (determinism, REQ-DET-003).
3. Drawing: one command entry scaled to the logical frame size, opacity from the current value, at a layer chosen by the caller, color by tint where the backend supports `ColorEffect.TINT`; where it does not, the entry is drawn white (the same degradation as other tinted entries). Nothing is allocated per frame in steady state; the check is an allocation test as for `BitmapFont`.
4. Curves: `LINEAR`, `EASE_IN` and `EASE_OUT`, a small enum of `graphics` named like the `camera` zoom curves but not shared, since `graphics` does not depend on `camera` and a shared type would need a new home (not decided here; see Consequences).
5. Queries `isActive` and the current opacity let a scene detect the end of a fade to change scene. A completion listener is not added (a scene polls; the engine adds no API without a game need).
6. The three showcase games drop their white image and their countdown and use the class in the batch that implements it, with `ScreenFlashExample` and an `api-index.md` entry. Signatures and Javadoc are proposed in the batch and reviewed in its pull request.
7. Tests: unit tests of the opacity over time for each curve and for hold, the unscaled delta, the recorded command (size, layer, tint, opacity) on the `RecordingBackend`, the no-allocation test, release of the texture.

## Options considered

### Option A — a class in `graphics` (recommended)

`graphics` already owns textures and the command entries a sprite emits, so the effect needs no change in `render-api` and works on every backend (AWT and OpenGL) through the existing contracts. Drawback: the effect is one more class in a module whose focus is sprites; it is justified because it is a sprite-like draw of a texture.

### Option B — a new backend command in `render-api`

Rejected: every backend would implement a new entry type and the contract suites would grow, for what one scaled textured quad already does.

### Option C — in `camera`

Rejected: `camera` is the world-side view (ADR-0010); a screen overlay does not depend on a view, and several views would flash several times.

### Option D — only a documented recipe in the game guide

Rejected: that is today's state, repeated three times.

## Consequences

- Positive consequences: one tested effect for hit flashes and scene transitions, no per-game white image.
- Costs / constraints: a small public API in `graphics`; the shared curve type question (`graphics` against `camera`) is left to the batch, which may move a common enum to `core` only with the owner's agreement (a public contract change).
- Impact on modules and APIs: `graphics`; the three showcase games; `composition` may use it later without a dependency change (it already depends on `graphics`).
- Impact on tests and documentation (including Android/DEX compatibility): primitives and arrays only, DEX safe; `features/sprite.md` gets a batch, `engine-features.md` a line, `contracts.md` the effect contract.

## Validation

Accepted by the owner on 2026-12-01 (answer "ADR-0139 to ADR-0142 ACCEPTED"). Implementation: one batch per ADR, signatures proposed in the batch and reviewed in its pull request.
