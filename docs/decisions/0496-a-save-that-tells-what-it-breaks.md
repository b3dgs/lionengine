# ADR-0496 — A save that tells what it breaks

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "apply recommended for OQ-335" of 2026-12-23: option A of the question below) and agent (the details the batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-EDIT-001`, `REQ-EDIT-010`, `REQ-EDIT-012`
- Open questions resolved: `OQ-335` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0495](0495-a-save-that-tells-what-the-file-still-needs.md) decision 3 (`problems` names only files written); completes the rest of ADR-0495 and [ADR-0491](0491-a-change-checked-against-the-other-files-as-edited.md) decision 7 (the files checked again after a save), which stays as it is

## Context

A tileset loses a tile, and the level that used it is changed to stop using it. When the tileset is saved first, the level on the disk still names the tile, so the engine refuses it until the changes of the level are saved. [ADR-0495](0495-a-save-that-tells-what-the-file-still-needs.md) tells only what the file just saved needs, and nothing told this reverse case (`OQ-335`).

## Decision

1. **A save writes the file asked and no other**, as before.
2. **After a save, the files it broke are looked for on the disk.** A file is broken by the save when it is opened with unsaved changes, the engine refuses its version on the disk, and the engine accepts that version with the former content of the files saved. A file already refused before the save is not named.
3. **The window tells at once, and offers to save the changes that repair those files.** One yes or no question names the files saved, the files broken with the problem of each, and the files to save. Yes saves them as any save does. No writes nothing more. A save that breaks nothing asks nothing.
4. **The result of the agent tool `save` names them too**, in the member `problems` of ADR-0495, after the files written: `path`, `problem`, and `unsaved`, the changed files to save to repair it. A `path` that is not in `saved` is a file the save broke. The description of the tool says so. Without a problem the result is unchanged.
5. **When one save raises both offers, the question on what the saved file needs comes first**, then the one on what it breaks, which names only what is still broken after the first answer.
6. **`SaveCheck` of `editor` finds the broken files**, for the window, the tool and any other front end of the editor: `new SaveCheck(workspace, files)` before the save keeps the content on the disk of the files to save, and `findBroken()` after it gives a `BrokenFile(problem, unsaved)` for each. It writes and notifies nothing.

## Details chosen by the batch

- When the unsaved changes would not repair a broken file (the level as edited still uses the lost tile), the window says so in an error dialog, without an offer, and the tool gives `unsaved: []`. Rejected: saying nothing, since the decision is to name the files.
- `unsaved` holds only files that are all needed for the repair, found by the search of ADR-0495: usually the broken file itself, sometimes another file with it.
- A save asks at most one question on what it breaks, whatever the number of files saved or broken. What the saved files need stays one question per file written (ADR-0495), so one file saved raises at most one question per direction. A file saved through an offer may raise offers of its own, as in ADR-0495.
- In the window, a file that is both needed and broken is asked about once, in the first question. The tool names it twice: in `unsaved` of the file written, and as a `path` of its own.
- When the first question is declined and the broken file needs those same files, the second question names them again beside it.
- After a "no", a second save of the same file asks nothing: it does not break the other file again.
- In the dialog, each problem line starts with the name of its file.
- `Workspace` gains no method: `SaveCheck` is a class of its own, and four private methods of `Workspace` become package-private for it.

## Options considered

- **Leave it, the problem found when the level is checked again** (`OQ-335`, B). Not chosen: the author learns of the gap when the level is next opened.

## Consequences

- **Positive consequences:** a person or an agent who saves a tileset before the levels that used its lost tile learns it from the save, with the files to save next.
- **Costs / constraints:** each save reads the former version of each file to save, then checks once each changed document of the same resources, and more for each one refused.
- **Impact on modules and APIs:** `editor`: `SaveCheck` and `BrokenFile`, public; the tool `save` may list files it did not write in `problems`, and its description changes. `editor-swing`: no public signature. No file format changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** failed before the change: `AgentUnsavedTest.testSaveNamesBroken` and `testSaveNamesNotRepaired`, `DocumentSavesBrokenTest.testAccepted`, `testDeclined`, `testNotRepaired` and the test of both offers, since split into `testBothAccepted` and `testBothDeclined`. New: `SaveCheckTest`, `AgentUnsavedTest.testSaveBreaksNothing`, `DocumentSavesBrokenTest.testNoOffer` and `testNeededAndBroken`, and `DocumentSavesWindowTest.testOfferBroken` (platform tag, the real question). No example: the types are for the author of an editor front end. Desktop only, no Android impact.

## Validation

The option is decided by the owner's answer of 2026-12-23; the details above await his review in the pull request. `mvn verify` passed on the batch, and the platform tests of `editor` and `editor-swing` on a virtual display.

- Left on purpose, as `OQ-335` says: a file without unsaved changes that the save breaks is not told, and no save could repair it. Telling it would take a check of every data file of the same resources at each save, opened or not, or an index of which file names which, then its problem shown in the panel without an offer. The owner may ask for it.
- Left: after a "no", the broken file shows no problem in the panel nor in `list_files` until it is checked again. The decision asks for the window and the tool only.
- Left: `Workspace.findUnsavedCauses` could join `SaveCheck`, which would free one of the 50 methods of `Workspace`.
- Not covered by a test: two broken files in one question; a question shown together with the message on a file that the changes would not repair; a file both needed and broken in the result of the tool.
