# ADR-0523 — OpenGL by default on the desktop, with AWT as fallback

- Status: ACCEPTED
- Date: 2026-12-26
- Decision makers: owner (answer of 2026-12-26: "OpenGL by default everywhere, AWT as fallback only") and agent (how the fallback is found, left to the review of the pull request)
- Related requirements: `REQ-PLATFORM-002`, `REQ-PLATFORM-006`, `REQ-FILTER-001`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0138](0138-showcase-on-the-lwjgl-platform-with-gamepads-and-crt.md) decision 2 (AWT as the default platform of the showcase)

## Context

The standard CRT is a shader on the OpenGL renderer and a loop over every pixel of the window, on one thread, on the AWT renderer. The filter alone took 25 ms a frame at 1920 x 1080 and 99 ms at 3840 x 2160 on a 2.1 GHz server processor. The showcase games started on AWT, so a player who turned the CRT on got the slow one.

A missing display or missing natives fail in the constructor of `LwjglPlatform`. A driver without OpenGL 2.1 fails in `start`, when the game is already created on the platform and its renderer: it is too late to choose another one.

## Decision

1. A desktop game of the repository that offers both platforms (the showcase games, `LaunchExample`) runs on LWJGL with OpenGL by default, and on AWT only where OpenGL is not available.
2. `LwjglPlatform.isAvailable(LogSink)` answers before the game is created: it opens the window of the platform, hidden, with its context, closes it, and logs the reason of a refusal as a warning.
3. The launch argument `--awt` forces AWT. `--lwjgl` forces LWJGL and fails with the reason, without fallback.
4. A packaged showcase game has the default launcher and `<Name>-AWT`, instead of an AWT one and `<Name>-OpenGL`. On macOS the default launcher has `-XstartOnFirstThread`.

## Options considered

- **Catch the failure of `LwjglLauncher.launch` and launch on AWT.** Rejected: the failure of a game would start it a second time, and the game exists when the driver refuses.
- **A module with one launcher that chooses.** Not taken: the choice is one condition in the `main` of the game, which names its launchers (ADR-0487).

## Consequences

- **Positive consequences:** the output filters run on the graphics card without an option.
- **Costs / constraints:** the check opens a second, hidden window at each launch. A software OpenGL driver is accepted. On macOS a game started without `-XstartOnFirstThread` runs on AWT.
- **Impact on modules and APIs:** one public method in `platform-lwjgl`; no dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `LwjglProbeTest`, `LwjglPlatformWindowTest`, `DesktopLauncherTest`; the `LaunchTest`s of the showcase name their platform. Desktop only: Android is not concerned. Editor impact: none.

## Validation

Decided by the owner on 2026-12-26. Decision 2 awaits the review of the pull request. macOS, Windows and a physical graphics card were not run by the batch.
