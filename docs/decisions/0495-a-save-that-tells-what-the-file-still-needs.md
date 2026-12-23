# ADR-0495 — A save that tells what the file still needs

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "apply recommended for OQ-333 and OQ-334" of 2026-12-23: the recommended option of the question below) and agent (the details the batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-EDIT-001`, `REQ-EDIT-010`, `REQ-EDIT-012`; kept: `REQ-EDIT-007`
- Open questions resolved: `OQ-334` (option A); opened: `OQ-335`
- Supersedes / superseded by: supersedes in part [ADR-0415](0415-the-agent-server-of-the-editor.md) decision 5 (the tool `validate` reads only the file asked as edited) and [ADR-0416](0416-the-changes-of-the-agent-server.md) decision 4 (the result of the tool `save`); completes [ADR-0491](0491-a-change-checked-against-the-other-files-as-edited.md) decision 6 and [ADR-0361](0361-desktop-editor-workspace-and-public-validation.md) decision 7, whose saves stay as they are

## Context

Since [ADR-0491](0491-a-change-checked-against-the-other-files-as-edited.md) a level may use a tile that only the edited, unsaved tileset has. A save of that level writes the level only, and the engine then refuses the level on the disk until the tileset is saved too. The author learned it by looking at the problems panel or at `list_files`. The agent tool `validate` read the other files from the disk, so it reported a problem on a level that `apply` had just accepted (`OQ-334`).

## Decision

1. **A save writes the file asked and no other**, as before.
2. **The window tells at once, and offers to save the other files.** When a file just written has a problem that comes from other files changed and not saved, a yes or no question names the file, the problem and those files. Yes saves them as any save does, the question on a file changed on the disk included. No writes nothing more: the other files stay changed, the problem stays in the panel. Save all, with every file written, asks nothing.
3. **The result of the agent tool `save` names the problem.** When a file written has a problem, whatever its cause, the result gains the member `problems`: for each such file its `path`, its `problem` (the line `validate` prints) and `unsaved`, the changed files not saved that the problem comes from, empty when saving them would not remove it. Without a problem the result is the one of ADR-0416.
4. **The agent tool `validate` reads every file as edited**, saved or not, opened or not, so it agrees with `apply`.
5. **The command `validate` reads the disk**: a command has no edited state. The help of the command and the description of the tool each say which state they read.
6. **`Workspace.findUnsavedCauses(File)` finds those files**, for the window, the tool and any other front end of the editor. It checks the file of the disk with every changed document of the same resources in the place of its file, then without each in turn: the causes are those without which the file is refused. It writes and notifies nothing.

## Details chosen by the batch

- Only the files the problem comes from are offered, never every changed file.
- The question is a yes or no confirmation, as the question on a file changed on the disk, with the warning icon. Rejected: the question asked on closing, whose Discard would be false here, and the notice line, which offers no action.
- One offer per file written, after every file of the save is written; none after a save that failed.
- A file saved through the offer may raise an offer of its own (not tested).
- `EditorShell.save()` answers `true` once the file asked is written, whatever the answer to the offer. A tab closed with Save gets the offer before it closes.
- In the tool `validate`, a resource that a reader cannot read is a problem of that file, as in `list_files`, and no longer a refusal of the whole call (not tested).
- Rejected for the tool `save`: `problems` always present, and a note in plain text beside the result, which a program cannot read.

## Options considered

- **Save both files** (`OQ-334`, B). Not chosen: it writes a file nobody asked for.
- **Refuse the save until the other file is saved** (C). Not chosen: it blocks a save.
- **As before, the problem shown in the panel and by `list_files`** (D). Not chosen: the author learns of the gap only by looking.

## Consequences

- **Positive consequences:** a person or an agent who saves a level before its tileset learns it from the save, with the files to save next.
- **Costs / constraints:** the level on the disk is still refused until the other file is saved. A file saved with a problem costs one more check, and one per changed document of the same resources. `Workspace` has 50 methods, the limit of the Sonar rule on the number of methods of a class: the next one needs a class of its own.
- **Impact on modules and APIs:** `editor`: `Workspace.findUnsavedCauses(File)`, public; the result of the tool `save` gains a member; the descriptions of the tools `save` and `validate` and the help of the command `validate` change. `editor-swing`: no public signature. No file format changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** failed before the change: `AgentUnsavedTest.testSaveNamesProblem`, `testValidateAsEdited`, `testValidateNotOpened` and `testStateTold`, `DocumentSavesTest.testAccepted` and `testDeclined`. New: `WorkspaceEditedTest.testUnsavedCauses` and `testUnsavedCausesOfTwo`, `DocumentSavesTest.testNoOffer`, `testClosed` and `testAcceptedConflict`, `AgentUnsavedTest.testSaveWithoutProblem`, and `DocumentSavesWindowTest` (platform tag, the real question). No example: the method is for the author of an editor front end. Desktop only, no Android impact.

## Validation

The option is decided by the owner's answer of 2026-12-23; the details above await his review in the pull request. `mvn verify` passed on the batch, and the platform tests of `editor` and `editor-swing` on a virtual display. Open: `OQ-335`, the reverse case, where the file saved breaks a file on the disk whose changes are not saved; nothing tells it.
