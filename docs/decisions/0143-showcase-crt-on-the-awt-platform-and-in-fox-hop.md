# ADR-0143 — The showcase CRT setting on the AWT platform too, and in Fox Hop

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: project owner (the request of 2026-12-01 after the merge of ADR-0138: the CRT, which `render-awt` implements on the CPU, is to be available on the AWT platform, and every showcase game is to be updated); agent, for the details listed as such, reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-FILTER-001`, `REQ-FILTER-005`
- Open questions resolved: none; none opened
- Supersedes / superseded by: supersedes the part of decision 3 of [ADR-0138](0138-showcase-on-the-lwjgl-platform-with-gamepads-and-crt.md) that offers the CRT on the LWJGL platform only (and its option "on the LWJGL platform only"); the rest of ADR-0138 is unchanged; the text of ADR-0138 is not edited

## Context

ADR-0138 offered the CRT setting only where the renderer draws it on the GPU, on the assumption that the CPU version of `render-awt` costs a frame. `render-awt` has implemented the standard CRT with its four parameters on the CPU since [ADR-0127](0127-lwjgl-full-screen-display-modes-and-crt-filter.md) and [ADR-0131](0131-shader-filter-parameters-vertex-stage-frame-count-and-tunable-crt.md), with the same pixels as the GPU within 2 units. The owner asked to offer it on the AWT platform too. Fox Hop, the third game, has the same display options as the other two and no CRT setting.

## Decision

1. **Both platforms (owner request).** `DesktopLauncher.play` calls `Showcase.enableCrt()` for every launch, so the AWT platform offers the CRT as the LWJGL one does (on the CPU, ADR-0127); `LwjglDesktop` no longer calls it. Gamepads stay on the LWJGL platform (`input-sdl` works beside AWT too, but the request did not ask for it).
2. **Fox Hop (owner request).** Its menu gets the CRT as the other games do: a `CRT` row in the options page, before the keys, opens a `CRT` page (`ENABLED`, `SCANLINES`, `MASK`, `CURVATURE`, `VIGNETTE`, `BACK`, the four parameter rows dimmed while the CRT is off); `back` returns to the `CRT` row. The row and the page exist only once `enableCrt` was called; the menu lists them again when it is entered after the call (the game and its menu are created before the launcher offers the CRT). Fox Hop still has no gamepads (assumption, left to a later batch).
3. **Tests (agent).** `LaunchTest` of Neon Rally and Pearl Puff: the AWT launch now checks the CRT rows (and still no gamepad seat); `CrtMenuTest` of Fox Hop: no row without the CRT, the page and its request and parameter value with it, a menu offered the CRT late. The CRT on the AWT window was also checked by eye under Xvfb.

## Options considered

- AWT platform: the CRT offered (chosen by the owner); left to LWJGL (ADR-0138, rejected by the owner's request).
- Fox Hop: a CRT page as in Pearl Puff (chosen: its options page has the same shape); the rows in the options page as in Neon Rally (the page has room for none: eight rows at 22 pixels).

## Consequences

- Positive consequences: the three games offer the same display settings on both platforms; `render-awt`'s CPU CRT is used in real games.
- Costs / constraints: the CRT is a CPU pass on the AWT platform, slower than on the GPU; Fox Hop still has no gamepads.
- Impact on modules and APIs: `showcase` only: `DesktopLauncher`, `AwtDesktop`, `LwjglDesktop`, `Showcase` and `DisplayOptions` documentation, `meadow.MenuScene`. No engine change.
- Impact on tests and documentation (including Android/DEX compatibility): `features/platform-lwjgl.md`, `features/README.md`, `engine-features.md`, `README.md`, `architecture/modules.md`, `decisions/README.md`. Android: none, the module is outside the Android build.

## Validation

Owner request of 2026-12-01 (decisions 1 and 2); the details by the agent, reviewed in its pull request. Tests listed in decision 3, run on Linux under Xvfb.
