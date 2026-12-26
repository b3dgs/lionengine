# ADR-0525 — Vertical synchronization of the display request

- Status: ACCEPTED
- Date: 2026-12-26
- Decision makers: owner (request of 2026-12-26: "add also a native support to vsync option, accessible to any game") and agent (the shape of the API, left to the review of the pull request)
- Related requirements: `REQ-DISPLAY-013` (new), `REQ-DISPLAY-005`, `REQ-DISPLAY-008`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0459](0459-the-display-state-owns-the-request.md) (the request and its state) and [ADR-0524](0524-lwjgl-frames-on-a-schedule-that-follows-the-screen.md) (the pacing without synchronization)

## Context

`platform-lwjgl` always waited for the screen, except under a frame rate cap below the refresh rate. A player who prefers a shorter delay to a frame without tearing had no choice, and a game no way to offer one. Java2D gives `platform-awt` no portable control of the synchronization, and the surface of Android always waits for the display.

## Decision

1. `DisplayRequest` has a sixth value, `VerticalSync`: `DEFAULT` (the choice of the platform), `ON` or `OFF`, changed with `withVerticalSync`. It applies at the frame boundary, like the others. `DisplayRequest.of` and the constructor of five values use `DEFAULT`.
2. The effective result holds `ON` or `OFF`, never `DEFAULT`. A request the platform cannot follow is degraded, with the reason `Vertical synchronization ON not supported, OFF used`. `DEFAULT` never degrades.
3. `Platform.isVerticalSyncSupported(sync)` tells a menu whether to offer the choice.
4. `platform-lwjgl` supports both and starts with `ON`. `platform-awt` has `OFF` only, `platform-android` `ON` only. The headless platform supports both, or the one a test fixes.
5. `OFF` does not change the frame rate: the frames keep the slower of the refresh rate and the cap of the loop, on the schedule of ADR-0524.

## Options considered

- **A `boolean`.** Rejected: with `true` by default every request would be degraded on AWT, with `false` LWJGL would lose its synchronization.
- **A setting of the loop, beside the frame rate cap.** Rejected: ADR-0448 puts there the rate a game wants; how a frame reaches the screen belongs to the display, and a player changes it at runtime.
- **A capability type.** Rejected: a setting of the display outside the request would be lost by a menu that changes the request, and absent from the result.
- **An unlimited frame rate with `OFF`.** Not taken: it was not asked, and it would keep a processor busy.

## Consequences

- **Positive consequences:** one setting for every game and platform, saved and shown like the screen mode.
- **Costs / constraints:** the graphics driver of the player can force the synchronization on or off, which the engine cannot read. A frame rate cap below the refresh rate still paces LWJGL without synchronization (ADR-0448), the effective value staying `ON`.
- **Impact on modules and APIs:** `platform-api`: `VerticalSync`, `DisplayRequest.verticalSync` and `withVerticalSync`, `Platform.isVerticalSyncSupported`, `DisplayState.setFixedVerticalSync`, `getVerticalSync` and `isVerticalSyncSupported`; `test-support`: `HeadlessPlatform.setFixedVerticalSync`; `platform-awt`, `platform-lwjgl`, `platform-android` follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `DisplayRequestTest`, `DisplayStateTest`, `PlatformContract`, `LwjglPlatformTest`, `VerticalSyncExampleTest`; an enum and a record component, already used on the Android minimum. Editor impact: none.

## Validation

Asked by the owner on 2026-12-26. The shape of the API awaits the review of the pull request.
