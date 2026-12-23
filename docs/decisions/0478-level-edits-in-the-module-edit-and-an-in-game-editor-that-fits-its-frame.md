# ADR-0478 — The level edits in `edit`, an in-game editor that fits its frame

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: kept: `REQ-EDIT-004`, `REQ-EDIT-005`, `REQ-EDIT-007`, `REQ-EDIT-009`, `REQ-EDIT-015`
- Open questions resolved: `OQ-303` (option A), `OQ-304` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0382](0382-operations-of-a-level-document-in-edit-live.md) decision 2 (the types in `edit-live`, the public labels), [ADR-0330](0330-engine-editor-scope-and-organization.md) decision 7 and [ADR-0332](0332-edit-documents-operations-and-journal.md) decision 7 (`edit` on `core` and `resources` only, the level documents outside it), and [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) decisions 3 and 7 (the signature of `openInterface`, the layout of a frame of 640 by 360)

## Context

- `LevelEdits` and its helpers build the operations of a level document from `core`, `edit` and `level` only, but lived in `edit-live`: the desktop editor depended on the in-game one for them (`OQ-304`, findings EDIT-9 and EDITOR-25). The choice of 2026-12-12 kept the dependencies of `edit` as they were decided first.
- The pages and the controls bar of the in-game editor were made for a frame of 640 by 360: in a frame of 320 pixels, the buttons from `UNDO` on were outside the screen (`OQ-303`, finding EDIT-8).
- Two to-dos of the review report: the edit of a mark took a `null` element to say "no change" and 25 labels were public (EDIT-21); the class documentation of `LiveEditor` had grown to 138 lines (EDIT-25).

## Decision

1. **`LevelEdits`, with `LevelEdits.Cell` and `LevelEdits.Mark`, and its package-private helpers are in the package `com.b3dgs.lionengine.edit.level` of the module `edit`, which depends on `level`.** A game changes one import.
2. **What needs a running game stays in `edit-live`**: `LevelReloader`, `LevelGame`, `LevelScope`, `LevelOperation` and the level mode of the interface.
3. **`LiveEditor.openInterface(theme, cache, textures, objects, frontEnd, width, height)`** takes the size of the logical frame in pixels. The rows of a page, the background of the bar and the rows of buttons follow it. In a frame of 640 by 360 nothing changes.
4. **The labels of the groups are package-private**: `OperationGroup.getLabel()` reads the one of a group.

## Details chosen by the batch

- Width, then height, the last two parameters, as in `CommandBuffer(width, height, ...)`; a size below 1 is an `IllegalArgumentException` and nothing is opened.
- The size is kept until the interface closes: a game that changes its logical frame closes it and opens it again.
- **One row of buttons when they all fit**: 592 pixels for the nine of a developer, 196 for the three of a player; otherwise two rows, five then four (two then one for a player), never a third. In two rows a button is as wide as fits, 64 pixels at most: 62 in a frame of 320.
- The line of the refusal is as wide as a row of buttons; the panel starts below it.
- Rows of a page: what the frame holds below the bar and its line, at least 3; 18 with a mouse and 8 on touch in 640 by 360, as before.
- Not in the question: **a row gets lower when the frame cannot hold the bar, its line and three rows**, 28 pixels in place of 32 in 320 by 180 on touch; otherwise the `MORE` button would be below the screen. The panel is as wide as a frame narrower than 256 pixels.
- The interface is made for a frame from 320 by 180: below it nothing is refused, but a text may pass its button.
- The constants `MOUSE_ROW`, `TOUCH_ROW`, `BUTTON_WIDTH` and `PANEL_WIDTH` of `LiveEditor` stay public; they are now the largest sizes. The finding proposed to take them out of the API; the option of the question did not.
- EDIT-21: an edit of a mark compares the old and the new element as `LevelWriter` writes them. An element the file writes otherwise (`[3, 1]` for `[3.0, 1.0]`) still gives its test alone, as before.
- EDIT-25: the class documentation of `LiveEditor` is 48 lines: the calls of a game in their order, the changes, the ownership, the threads. The rules taken out of it are on the pages [`in-game-editor.md`](../features/in-game-editor.md) and [`player-editor.md`](../features/player-editor.md).

## Options considered

- **Keep the placement** (`OQ-304`, B), or a sixth editor module. Not chosen: the first binds the desktop editor to the in-game one for no code of a running game, the second is a module for one class.
- **Keep the frame assumed and write it on the page** (`OQ-303`, B). Not chosen: a pixel-art game often has a frame of 320 by 180.
- **The size read from the `CommandBuffer`.** Rejected: it is known at the first render only, after the pages are laid out.
- **Buttons kept 64 pixels wide in as many rows as needed.** Rejected: three rows of 32 pixels take a third of a frame of 180 on touch.

## Consequences

- **Positive consequences:** a tool edits a level document without the in-game editor; the in-game editor is usable in a small frame.
- **Costs / constraints:** `edit` brings `level`, and through it `tilemap` and `physics`, to every module that edits a document; it stays headless and shared.
- **Impact on modules and APIs:** `edit` (the dependency, the package), `edit-live`, the import in `editor`, `editor-swing`, the examples and the showcase. `edit-session` and the file formats do not change.
- **Impact on tests and documentation (including Android/DEX compatibility):** `LevelEditsTest`, `LevelObjectEditsTest` and `LevelPlaceEditsTest` moved to `edit`, without the test of the reloader, now `LevelMarkReloaderTest` of `edit-live`; new: `LiveLayoutTest`, `LevelPlaceEditsTest.testSameWrittenOtherwise`. No JDK API is added.

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request, the lower rows of a small frame first. Fox Hop was looked at with the size 320 by 180 given for a trial, with a mouse; the profile of a player and the touch front-end were not looked at in that size, their positions are checked by `LiveLayoutTest`. Not checked in this batch: the Android build.
