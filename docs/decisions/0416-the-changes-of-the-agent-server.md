# ADR-0416 — The changes of the agent server: apply, undo, redo, render and save

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: decision 4 of [`editor-agents.md`](../features/editor-agents.md), option A: nothing written until `save`, the journal written when asked); agent for the names and the details below that the page leaves to its batch 3, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-010`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0415](0415-the-agent-server-of-the-editor.md) gives the agent server its protocol and its queries. Batch 3 of [`editor-agents.md`](../features/editor-agents.md) adds the tools that change the data: an agent changes a file with the checks, the undo and the journal of a person ([ADR-0337](0337-agent-surface-of-the-editor.md) decision 2), sees the result, and writes it only when it saves.

## Decision

1. **`apply`** (`path`, `operations`, `label` optional): each operation read as an RFC 6902 object by `Operation.read` of `edit`, the group applied through `Workspace.apply` (the document opened at its first use), so checked by the engine reader of the format and recorded in the undo history of the document and in the journal of the session. A wrong operation, an empty group, or a group the reader refuses answers a result marked `isError` (the file, line and field of the refusal as `validate` prints them) and changes nothing. The result: `{"path", "label", "operations", "changed"}`, `operations` the count given.
2. **`undo`, `redo`** (`path`): `Workspace.undo` and `redo`; nothing to undo or redo, or a file not opened, answers `isError`. The result has the same members, `operations` the count of the group of the journal (its tests included).
3. **`render`** (`path`, `width`, `height` and `steps` optional): the picture of the edited state drawn by the `EditorPictures` of the registry as the command `render` draws it ([ADR-0414](0414-the-command-render-of-the-editor.md)), its default size the same (the whole level, or 320 by 240), a size given in [1, 4096] and the steps 0 or more (out of range: error `-32602`); an image content (PNG, base64). A format without picture or a launcher without pictures answers `isError`.
4. **`save`** (`path` optional, `journal` optional): `Workspace.save` of the file, or of every changed document in opening order (each read again by the engine reader before it is written), then `Workspace.writeJournal` when `journal` is given (absolute, or relative to the first folder of the project). The result: `{"saved": [paths], "journal": path or null}`. Nothing else writes a file; the opened documents still changed when the input ends are listed on the standard error (ADR-0415).
5. **The disk** (decision 4): before each call of a tool, `Workspace.checkDisk()` as the window does when it regains the focus: a document not changed follows its file; a changed document whose file changed on the disk keeps its edits and is listed by `list_files` with `"conflict": true` until it is saved (the save writes over the file, as the window's choice "keep my changes").
6. **The launchers**: a game launcher on `SwingLauncher` serves its data with `serve` (the six showcase games and `BombEditor`); `FoxHopServeTest` of `showcase-editor` proves it on a copy of the meadow.

## Options considered

- **A save after each change.** Rejected by the owner (decision 4, option B): the agent's changes are reviewed as a diff after the save, as a person's.
- **A conflict refused until reloaded.** Rejected: the server has no way to ask; the agent sees the mark, reads the file and decides, and the save is the same as the window's "keep my changes".
- **A tool to reload a file.** Not needed yet: a document not changed follows its file by itself; left to a later batch if an agent needs to drop its edits.

## Consequences

- **Positive consequences:** an agent changes a level of Fox Hop through the server with the checks of a person, sees it, and saves it for review.
- **Costs / constraints:** a copy of the data of a game keeps the path of its resource root, so that the files a file names are found.
- **Impact on modules and APIs:** `editor`: the tools of `AgentChanges`, no new public type; `showcase-editor`: `FoxHopServeTest`; [`../agent-workflow.md`](../agent-workflow.md), "Editing data with the editor".
- **Impact on tests and documentation (including Android/DEX compatibility):** `AgentChangesTest` (a group applied, refused, undone, redone, drawn, saved with its journal, a file changed on the disk), `FoxHopServeTest`; desktop only, no Android impact.

## Validation

Batch 3 of [`editor-agents.md`](../features/editor-agents.md).
