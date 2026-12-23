# ADR-0491 — A change checked against the other files as edited

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-23 to the seven open questions: the recommended option of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-EDIT-007`, `REQ-EDIT-010`, `REQ-EDIT-012`; kept: `REQ-EDIT-001`, `REQ-EDIT-015`
- Open questions resolved: `OQ-330` (option A); opened: `OQ-334`
- Supersedes / superseded by: supersedes in part [ADR-0361](0361-desktop-editor-workspace-and-public-validation.md) decision 7 (only the saved file is checked again after a save), [ADR-0437](0437-level-tab-brush-and-blocks.md) decision 2 (when the brush learns, and with which tilesets), [ADR-0447](0447-assistant-of-the-brush.md) decision 3 (the accepted pairs last until the next save) and [ADR-0469](0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md) decision 15 (the tile count of a rules file read from the tileset on the disk); completes [ADR-0480](0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md) decision 7 (the pictures and the views read every file as edited)

## Context

Since [ADR-0480](0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md) decision 7 the pictures and the views read every file as edited. Four readers still read the other files from the disk, so a level painted with a tile that only the edited tileset has was refused until the tileset was saved (`OQ-330`).

## Decision

1. **A group, an undo, a redo and a save are checked with the other documents as edited**, saved or not. The tilesets that name an auto-tiling rules file are read as edited too.
2. **An opening, a reload and a file followed on the disk read the files**, as the command `validate` does: a file valid on the disk is opened whatever is edited elsewhere.
3. **The agent tool `level_objects` reads the tilesets of the level as edited.**
4. **The brush learns with the tilesets as edited**, and learns again when an opened tileset changes, not only after a save.
5. **The generation of a theme reads its palette image through the same resources** (`Workspace.getLiveResources`). Nothing differs today: the editor edits no image.
6. **A save writes only the file asked, even when another file it needs is not saved.** The other file stays unsaved and marked changed. The saved file is then checked from the disk, as before, and has a problem (the problems panel, `list_files`) until the other file is saved. Save all writes both and leaves no problem. This is the behavior ADR-0361 decision 7 and [ADR-0416](0416-the-changes-of-the-agent-server.md) decision 4 already give; no record says whether to save both, refuse or ask, which is `OQ-334`.
7. **After a save, every file that has a problem is checked again**, not only the saved one, so the problem of decision 6 goes with the save of the other file.

## Details chosen by the batch

- `Workspace.refresh()` too checks again every file with a problem, opened ones included, except an opened one whose file no longer exists.
- `Workspace.canOpen(file)` is `true` for any opened document, even when its file has a problem. Without it, `read_file` gave an agent the bytes of the disk of a level saved before its tileset and edited again.
- Rejected for decision 2: an opening checked as edited. The disk is looked at before every agent tool, so an unsaved tileset that refuses a level changed on the disk would make each call fail, the undo included.
- The pairs accepted in the assistant of the brush are lost when an opened tileset changes, as they are at a save.
- While the tilesets as edited refuse the level, the brush learns nothing until the tileset or the level changes.
- An undo of a tileset is refused while the rules file it names, as edited, uses a tile that only the edit has: the rules are undone first.

## Options considered

- **Keep the four readers and state the limit in their help** (`OQ-330`, B). Not chosen: a person who edits a tileset and a level in one session saw the tile in the view and could not paint it.

## Consequences

- **Positive consequences:** a tileset and the level that uses it are edited in one session, in the window or by an agent, and saved in the end.
- **Costs / constraints:** between the save of a level and that of the tileset it needs, the level on the disk is one the engine refuses. A save checks again each file that has a problem.
- **Impact on modules and APIs:** `editor` and `editor-swing`; no public signature. The contracts of `Workspace.apply`, `undo`, `redo`, `save`, `saveAll`, `refresh` and `canOpen` change as above. No file format changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** failed before the change: `WorkspaceEditedTest` (5 of its 6 tests), `RulesTilesetsTest.testEditedTileset`, `AgentChangesTest.testLevelObjectsEditedTileset` and `LevelToolsTest.testBrushEditedTileset`. New: `LevelAssistantTest.testTilesetEdited` of `editor-swing`. No example: these are for the author of a tool. Desktop only, no Android impact.

## Validation

The option is decided by the owner's answer of 2026-12-23; the details above await his review in the pull request. `mvn verify` passed on the batch, and the platform tests of `editor-swing` on a virtual display; the window was not opened by hand.

- Open: `OQ-334`, the save of a file before one it needs, and the agent tool `validate`, which `OQ-330` did not name: it still reads the other files from the disk, so it reports a problem on a level that `apply` just accepted.
- Left: the result of the agent tool `save` does not name the problem the saved file has; `list_files` does.
- Left: the exits offered in the level tab and the learning of the brush leave out a level file that has a problem, so a level saved before its tileset is left out until the tileset is saved.
