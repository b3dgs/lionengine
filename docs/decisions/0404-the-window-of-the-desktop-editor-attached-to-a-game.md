# ADR-0404 — The window of the desktop editor attached to a running game

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (2026-12-15: every recommended option of [`editor-attachment.md`](../features/editor-attachment.md), among them decisions 10 and 11: the simulation from the window, finding a game); agent for the names and the details below that the page leaves to its batch 5, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0403](0403-the-workspace-attached-to-a-running-game.md) attaches the `Workspace` of `editor` to a game through a `GameAttachment`. Batch 5 of the page gives it to the window of `editor-swing` ([ADR-0363](0363-editor-swing-module-and-the-shell-of-the-desktop-editor.md)): the menu `Game`, the attach dialog with the search of the games of the local network, the dialog of the different documents, the controls and the state of the session, the refusals in the problems panel.

## Decision

1. **Dependencies.** `editor-swing` gains `edit-session` (the ways and the port) and `network` (`NetAddress`, `Discovery`, `ServerInfo`) in its row of [`../architecture/modules.md`](../architecture/modules.md); it stays desktop only. No public API is added: the window's classes are package-private.
2. **The menu `Game`**, between `View` and `Help`: `Attach...` and `Search games...` (enabled with a project and no session), `Detach` (while attached, attaching or searching), `Send project version` (the document shown, while it differs from the game's), then `Pause`, `Resume` and `Step` (attached; `Resume` and `Step` while paused) and the radio items `Normal speed`, `Slowdown 1/2`, `Slowdown 1/4`, which follow the game's state.
3. **The attach dialog** holds the address (`127.0.0.1` first, then the last one used), the port (`19890`), the way (`UDP`, `TCP`), the pairing code, the games found and the line `USB: adb forward tcp:19890 tcp:19890, then TCP to 127.0.0.1`; selecting a game found fills its address and port over UDP. An address that is not an IP literal or a port out of range is shown as an error and attaches nothing.
4. **The search** opens a UDP transport of the editor, runs a `Discovery` for `Discovery.DEFAULT_DURATION` (one second), broadcast to the port of the dialog and queried on `127.0.0.1`, keeps the answers of the game id `lionengine:edit-session` (every game joins with it, ADR-0402) and opens the attach dialog with them, each shown by its server name (the game's name) and address.
5. **Updating.** A Swing timer of 15 ms updates the search and the `GameAttachment` on the event thread, never blocking; it stops when neither runs. Opening another project, or closing the window, detaches first.
6. **The different documents.** Once the journal of the run is replayed, when some documents differ or some keys of the game have no file, a dialog lists the different files, all selected, and the keys left out: `Send` sends the project's version of those selected, `Leave` sends nothing.
7. **The state.** A status bar at the bottom of the window shows `Game: not attached`, `Game: searching...`, `Game: attaching to <address>`, `Game: <game id> <version> - running` or `- paused`, followed by `, slowdown 1/<n>` when slowed, and `Game: detached, <reason>` at the end of the session.
8. **The problems.** A group of the window refused by the game is a row of the problems panel, after the problems of the project, with the message `Refused by the game: <message>` and ` (undone in the window)` when it was undone; a group of the game skipped by the window is a row `Change of the game not applied: <reason>`, on its file or, for a key with no file, on a file named by the key. The rows are kept until the next attach.

## Options considered

- **A panel of the session docked in the window.** Rejected for this batch: the window has fixed panels (ADR-0363); a menu, a dialog and a status bar need none.
- **Polling on a thread of its own.** Rejected: the workspace and the window are read and changed on the event thread only.

## Consequences

- **Positive consequences:** a developer attaches the window from its menu, sees the state of the game and the refusals where the problems of the project are.
- **Costs / constraints:** the timer runs while attached; the search waits one second.
- **Impact on modules and APIs:** `editor-swing` gains `GameControls`, `GameAddress` and `GameDialogs` (package-private), the methods `askAttach` and `chooseDifferent` of its `Dialogs`, the menu `Game` and the status bar; `ProblemsPanel` shows other problems after those of the project.
- **Impact on tests and documentation (including Android/DEX compatibility):** `GameControlsTest` (the model of the window attached over `LoopbackNetwork`: a value changed in the window followed by the game's document and the reverse, a refusal in the problems panel, the different documents sent, the menu items and the controls, the end, the attach dialog over UDP on `127.0.0.1`, the search), `GameWindowTest` (`platform`: the window attached from its menu over UDP, its status bar, a value followed by the game); `EditorMenusTest` lists the menu `Game`; desktop only (no Android impact).

## Validation

Accepted with the page by the owner on 2026-12-15. Batch 5 of [`editor-attachment.md`](../features/editor-attachment.md); the window was looked at under `xvfb-run` with a screenshot (a check, not a test).
