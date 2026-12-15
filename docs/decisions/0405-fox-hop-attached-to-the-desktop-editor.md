# ADR-0405 — Fox Hop attached to the desktop editor on the desktop

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (2026-12-15: every recommended option of [`editor-attachment.md`](../features/editor-attachment.md), among them decisions 12 and 13: Fox Hop with its in-game editor, the release builds); agent for the names and the details below that the page leaves to its batch 6, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-004`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0402](0402-edit-session-module-protocol-and-pairing.md) gives the session of the game and [ADR-0404](0404-the-window-of-the-desktop-editor-attached-to-a-game.md) the window that attaches to it. Fox Hop creates its in-game editor in a development build (`--debug`, not packaged, [ADR-0392](0392-fox-hop-level-in-the-game-editor-and-in-the-window.md) and batch 6 of [`in-game-editor.md`](../features/in-game-editor.md)). The shared sources of the showcase are compiled by the Android build too, which links no `edit-session` without its development property (batch 7), and a packaged image must hold no class of the session (decision 13).

## Decision

1. **`EditorAttach`, shared.** A public interface of the package `showcase.meadow`, with no type of `edit-session`: `start(LiveEditor)` once the in-game editor is created, `update()` once per update step before the editor runs, `close()` before the editor is closed; the constants `GAME_ID` (`showcase:fox-hop`), `GAME_VERSION` (1) and `NAME` (`Fox Hop`, the server name the search shows). `LiveEditing` takes one (or `null`) and calls it with its editor; `DevelopmentBuild.createEditing` of Android passes `null` until batch 7.
2. **`DesktopAttach`, desktop only.** The implementation holding the `GameSession` over UDP on `127.0.0.1`, port 19890 (`SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT)`), the time of the network the clock of the game. A port in use or any `NetworkException` at the start is logged at `WARNING` (`The session of the desktop editor is not started: <reason>`) and the game goes on without a session. It is created by `FoxHop.create` for a development build only, so a packaged game never loads it; the Android build leaves its source out (the list of desktop sources of `android/showcase`).
3. **The code.** The session shows `Attach: <code> (port 19890)` in the notice line of the in-game editor and logs it; `Attached: <editor>` while the window is attached (ADR-0402).
4. **`showcase` gains `edit-session`** in its row of [`../architecture/modules.md`](../architecture/modules.md); `showcase-editor` needs nothing more: `FoxHopEditor` opens the window over the files of the game, from whose menu `Game` the developer attaches (ADR-0404).
5. **Gap found and settled in [ADR-0403](0403-the-workspace-attached-to-a-running-game.md) decision 2:** a game opens a document only when it is first edited, so the hello of Fox Hop just started lists none; a file of the window of a format the game follows is linked by its first change, its group sent with the base hash of the window's document.

## Options considered

- **The session in `LiveEditing`.** Rejected: the shared sources would need `edit-session` on Android and in every packaged image.
- **Reflection to load the session.** Rejected by ADR-0020 (no reflection).

## Consequences

- **Positive consequences:** a developer runs Fox Hop with `--debug`, opens `FoxHopEditor` and attaches; a change of a value in the window is followed by the game at its next step.
- **Costs / constraints:** each development run of Fox Hop binds UDP port 19890 on `127.0.0.1` while the play scene runs; a second running copy logs that its session did not start.
- **Impact on modules and APIs:** `showcase` gains `EditorAttach` (public), `DesktopAttach` (package-private, desktop only), an overload of `FoxHop.create` taking an `EditorAttach`, and the dependency on `edit-session`; `LiveEditing` takes the session.
- **Impact on tests and documentation (including Android/DEX compatibility):** `AttachTest` of `showcase` (the session over `LoopbackNetwork` started with the play scene and closed with it, the code in the notice line, the dust's drag changed by an editor link followed by the puffs, a crate changed in the game sent to the link, no editor without a development build, a port in use logged then the desktop session on UDP), `FoxHopAttachTest` of `showcase-editor` (the workspace of `FoxHopEditor` attached to a session over the files of Fox Hop, both ways); the Android build keeps compiling the shared sources without `edit-session` (batch 7 adds the development folder).

## Validation

Accepted with the page by the owner on 2026-12-15. Batch 6 of [`editor-attachment.md`](../features/editor-attachment.md).
