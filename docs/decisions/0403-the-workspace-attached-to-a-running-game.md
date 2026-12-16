# ADR-0403 — The workspace of the desktop editor attached to a running game

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (2026-12-15: every recommended option of [`editor-attachment.md`](../features/editor-attachment.md), among them decisions 8 to 10: the documents on attach, the changes during the session, the simulation from the window); agent for the names and the details below that the page leaves to its batch 4, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-007`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0402](0402-edit-session-module-protocol-and-pairing.md) gives the session of the desktop editor attached to a game: `GameSession` in the game, `EditorLink` in the editor. The page asks batch 4 to attach the `Workspace` of the editor to it: the documents of the game linked to the files of the project, the journal of the run replayed, the different documents listed with the project's version sent on demand, the groups both ways, a refused group undone, the controls of the simulation. The window (batch 5) shows what this layer tells.

## Decision

1. **`GameAttachment` in `editor`, package `com.b3dgs.lionengine.editor.session`.** Over a `Workspace`, an `AttachmentListener` and a `NetworkTime`, it owns an `EditorLink`: `connect(way, address, code, name)` or `connect(transport, address, code, name)`, `update()` (the editor's thread, never blocking), `isAttached()`, `getHello()`, `getLinked()`, `getDifferent()`, `getLeftOut()`, `sendProjectVersion(file)` returning the number of the group, `pause()`, `resume()`, `step()`, `setSlowdown(int)`, `close()`. `editor` gains the dependencies `edit-session` and `network` (its row of [`../architecture/modules.md`](../architecture/modules.md)); `editor` stays out of the Android build.
2. **Linking by key.** Each document of the hello is linked to the file of the workspace whose path ends with `/<key>` and whose opened document has that key (the path below its resource folder, as `Workspace.open` keys it); a key with no such file is left out (`getLeftOut()`, `AttachmentListener.linked`), and a group of it is skipped with `No file of the project has this key`. A file is opened in the workspace when it is first linked. Gap found by batch 6 (a game opens a document only when it is first edited, so the hello of a game just started lists none): a file of a format the game follows (the formats of the hello) that the game has not opened is linked by its first change in the window, its group sent with the base hash of the window's document, so the game opens the same file and applies it by the replay rule.
3. **The journal of the run.** The groups of the `journal` message are applied to the linked documents of the window in order through `Workspace.apply`, so they are unsaved changes of the window, undone there like any other, by the replay rule of [ADR-0345](0345-edit-journal-and-its-replay.md): applied when the base hash equals the hash of the window's document, otherwise only when the group holds a `test` operation and its operations pass; else skipped and told (`AttachmentListener.skipped`, `The base differs and the group has no test`, or the reason of the refusal). Gap found: the window cannot know the game's base file, only its hash, so **a document is different when, after the replay, the hash of the window's document differs from the hash of the game's document given by the hello**; `AttachmentListener.linked(different, leftOut)` tells both lists once the journal is replayed.
4. **The project's version.** `sendProjectVersion(file)` sends one group on the game's hash: an `add` of every member of the root of the window's document but `format` (an `add` of a member that exists replaces it, [ADR-0344](0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), labeled `Project version`. Gap found: the page's group also removes the members the game has and the project lacks; the window does not hold the game's content, so those members stay in the game until the developer removes them in either side. Applied, the game's hash becomes the window's and the document is no longer different.
5. **Groups both ways.** A group the workspace applies to a linked document (`WorkspaceChange.CHANGED`: an edit, an undo or a redo, the last group of its journal) is sent to the game while attached, with its base hash; an answer `applied` records the new hash of the game's document. A group of the game is applied to the window by the replay rule of decision 3 and never sent back (the attachment ignores the workspace while it applies one). A `refused` group is undone in the window when the document's revision is still the one after it (`AttachmentListener.refused(file, message, true)`); when the window changed the document since, it is kept and told with `false`, and the document becomes different.
6. **Controls and the end.** `pause`, `resume`, `step` and `setSlowdown` go to the game; its `state` is told (`AttachmentListener.state(paused, slowdown)`). The end of the session (a refusal of the join, a wrong code, the game closed, a lost connection) stops the listening of the workspace, forgets the links and is told with its reason (`AttachmentListener.ended`); the documents of the window and their changes are kept.

## Options considered

- **Option A, the replay of the journal and the project's version on demand (chosen, decision 8 of the page).** Nothing made in the game before the attach is lost, and nothing in the game is overwritten without the developer's choice.
- **The project's version as a diff of the game's base.** Rejected for this batch: the session does not carry the game's base text; a later protocol version may carry it to remove the members the project lacks.
- **Undo a refused group even when changed since.** Rejected: it would undo the developer's later change.

## Consequences

- **Positive consequences:** the window and the game show the same values while attached; a different document is listed before anything is sent.
- **Costs / constraints:** the project's version adds members, never removes them; a group made on a base the game changed since is refused when it holds no passing `test`.
- **Impact on modules and APIs:** `editor` gains `GameAttachment`, `AttachmentListener` and the dependencies `edit-session` and `network`; `examples` gains `GameAttachmentExample`, and its `SessionGame` becomes public to serve both examples.
- **Impact on tests and documentation (including Android/DEX compatibility):** `GameAttachmentTest` (the journal replayed, a change of the window reaching the game's reloader, a change of the game in the window, a different document and its project version, a group skipped, a key left out, a refusal undone and one kept, the controls, the end, a wrong code); [`../architecture/modules.md`](../architecture/modules.md), [`../architecture/interfaces.md`](../architecture/interfaces.md); `editor` is a desktop module (no Android impact).

## Validation

Accepted with the page by the owner on 2026-12-15. Batch 4 of [`editor-attachment.md`](../features/editor-attachment.md).
