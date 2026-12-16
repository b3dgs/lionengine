# ADR-0411 — The player profile of the in-game editor

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: [`player-editor.md`](../features/player-editor.md) validated, with decisions 5 and 6 taken by the agent from the accepted ADRs, option A each: one interface limited for a player, the labels read in the game's strings); agent for the names and the details below that the page leaves to its batch 3, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-004`, `REQ-EDIT-007`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0335](0335-in-game-editor-for-developers-and-players.md) gives the in-game editor two profiles over one interface. [ADR-0409](0409-the-scope-of-a-player.md) gives the scope of a player and [ADR-0410](0410-the-patches-of-a-player.md) the patches that keep their changes. Batch 3 of [`player-editor.md`](../features/player-editor.md) lets `LiveEditor` run with `EditProfile.PLAYER`.

## Decision

1. **Constructor**: `LiveEditor(Inbox, Resources, List<EditFormat>, PlayerPatches, StringTable, Log)` creates the editor of a player (`IllegalArgumentException` for a `null` argument). The development constructor refuses `EditProfile.PLAYER`, and a `null` store as before. The resources are those the game reads its data with, the provider of the patches first, so that a document opens patched; the patches are replayed when the editor opens a document, and the groups they kept are the start of what the editor writes back.
2. **Changes**: every group posted, undone or redone is checked at its delivery: a posted group by the scope (`PlayerScope.check`) before the document applies it; a refusal is reported as any refused group (`getLastRefusal`, the log, the status of the controls bar). A remote group is never posted (`postRemote` answers `false`).
3. **Save**: `save()`, `closeInterface()` and `close()` write, for each document changed since it was opened, its patch rewritten with the groups kept at its opening followed by the groups of the session that are not undone (`PlayerPatches.getKept` and `write`, package-private). An undo drops the last group of the document instead of adding its inverse, which may be out of the scope (the undo of a placing is a removal); a redo puts it back. No journal of the run is written (`edit/journal.json`), and no session is attached.
4. **Interface**: the inspector shows only the `player-editable` parameters of the file shown, each labelled by the string of its label key in the given `StringTable`; a file with none shows nothing, and its selection is ignored. The level mode shows its remove button only when the scope allows `REMOVE` on the level, its place list only with `PLACE` (the listed definitions the game offers), moves objects only with `MOVE`; an object is labelled by the string `edit.object.<name>` of its definition, `<name>` being the name of the definition, else the base name of its file (`objects/crate.json` gives `edit.object.crate`), else its registry id; an object of values is of the definition of the same name or text values first, so that a monster is labelled by its kind; an object of no listed definition is shown without a label. The controls bar of a player (`PlayerBar`) holds undo, redo and close, and a status line showing the string `edit.refused` after a refusal; undo and redo apply to the file shown, else the last one changed.
5. **Strings**: public constants of `LiveEditor` name the keys a game provides in its six languages: `STRING_UNDO` (`edit.undo`), `STRING_REDO` (`edit.redo`), `STRING_CLOSE` (`edit.close`), `STRING_REFUSED` (`edit.refused`), `STRING_REMOVE` (`edit.remove`), `STRING_PLACE` (`edit.place`) and the prefix `STRING_OBJECT` (`edit.object.`). The last three add to the four keys of the page, for the level mode.
6. **Threads**: the runtime thread, as for the development profile.

## Options considered

- **The inverse of an undo kept in the patch, as in the journal of the run.** Rejected: the inverse of an allowed group may be out of the scope, and would be refused when the patch is read back.
- **The labels of the level mode left in English.** Rejected: a player sees the game's language ([`../../AGENTS.md`](../../AGENTS.md) section 8).
- **A second interface for a player (option B of decision 5).** Rejected by the accepted ADR-0335 decision 1.

## Consequences

- **Positive consequences:** a player changes only what the game allowed, in the game's language, and finds the change after a restart; the development profile is unchanged.
- **Costs / constraints:** the patch of a document is written whole at each save; the values of a choice parameter are shown as their raw value; a group list of objects is not shown to a player; the values of an object placed in the level are those of its definition (no in-game edit of `VALUES` in the level mode).
- **Impact on modules and APIs:** `LiveEditor` gains the player constructor and the seven string constants; `PlayerPatches.save` of batch 2 becomes `getKept` and `write` (package-private); package-private `PlayerEdits`, `PlayerChanges`, `PlayerBar`, `Bar` and `ControlsState` in `edit-live`; no dependency changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PlayerEditorTest` (8 tests: a change saved and read by new patches, undo and redo left out of the patch, a document opened again after a save, a change out of the scope, the inspector of a player and its labels, the level mode with every operation, a limited level mode, the arguments), the tests of the development profile unchanged; `PlayerEditExample` and its test; shared code at the Java 21 level.

## Validation

Accepted with the page by the owner on 2026-12-16. Batch 3 of [`player-editor.md`](../features/player-editor.md).
