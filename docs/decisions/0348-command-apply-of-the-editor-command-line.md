# ADR-0348 — The command `apply` of the editor command line

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: project owner (decision of 2026-12-11: the command `apply` brought into phase E2, and every PROPOSED choice of the run validated); agent, for the details below, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-010`, `REQ-EDIT-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0337](0337-agent-surface-of-the-editor.md) decision 1 and [ADR-0341](0341-command-line-of-the-editor-schema-export-and-validate.md) decision 4 for the new command

## Context

[`../features/edit-documents.md`](../features/edit-documents.md), "Command `apply`", specifies the command `apply <journal> <folder>...`: read the journal, find each group's document by its resource key under the folders, replay the groups, write back the documents where a group applied, report each group skipped or refused, exit `0`, `1` or `2`. It leaves a few points to the batch: the meaning of "group N" and of "journal" in a report line, how the key of a file is found when no resource root of the registry applies, what counts as an error of a group and what as an input error, and how a file is replaced.

## Decision

1. **The command.** `apply <journal> <folder>...` (at least the journal and one folder, else the usage on the standard error and exit code `2`) is `ApplyCommand` of `editor`, package-private like `schema` and `validate`; `ApplyDocuments` finds and opens the documents. It reads the journal with `Journal.read` (its file, line, column and rule on the standard error when it is not valid, exit code `2`), opens each document with the edit format of its format (`EditorRegistry.getEditFormat`, so with the traits, actions and roots a game launcher registers), replays with `Journal.replay`, writes the documents back and reports.
2. **Finding the document of a key.** Each folder is walked as `validate` walks it (the `*.json` files, leaving out `target`, `node_modules` and hidden folders). The key of a file is its path below the nearest folder that holds it and whose path ends with a resource root of the registry ([ADR-0342](0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decision 2, the folder given or a folder above it), and below the folder given when no folder ends with a root: the folder given is then the resource root of the file, which serves `Resources` for its check. `DataFiles.locate` is the one place of this rule, shared with `validate`, whose fallback stays the folder of the file. A key found in no file, or in two different files (the same file reached by two folders counts once), is an error of the group: refused, reported, exit code `1`.
3. **Report lines.** One line per group skipped or refused, on the standard output: `<journal>:group <N>: skipped (document <D>, <reason>)` or `refused (...)`, where `<journal>` is the journal path as given on the command line, `N` the index of the group in the journal counted from `0` (as `ReplayResult.Entry.index`), `D` its document key and the reason the one `Journal.replay` reports (`the base differs and a test failed at /drag`, `the base differs and the group has no test`, or the message of the refusal, which carries its location), or the reason of the key (no data file, found in two files with their paths, the file refused by its format reader with its location, a format without an edit format). Then `Applied A of N groups to F files.`, with `F` the number of files written.
4. **Exit codes.** `0` when every group applied; `1` when a group was skipped or refused, the files whose groups applied being written all the same; `2` for an input or output error: a journal that cannot be read or is not valid, a folder that is missing or is not a folder (checked before anything is read), a data file that cannot be read, a file that cannot be written (the other files are still written and reported). `2` prevails over `1`.
5. **Writing a file.** A document where at least one group applied is written whole with its canonical bytes (the layout of the writer): to a temporary file created in its own folder (`<name>*.tmp`), the permissions of the old file copied where the file system has POSIX permissions, then moved over the old file (`Files.move`, replace existing); the temporary file is deleted if anything fails. A document where no group applied is not touched, even when its groups were all skipped or refused. The writing is behind a package-private interface (`ApplyCommand.FileSink`) so that a test makes it fail.
6. **Nothing else.** No option (no dry run, no output folder, no revision check: the revision of a group is reported by the replay and never compared), no backward-compatibility path, no new dependency.

## Options considered

### A: the folder given is the resource root when no registry root applies (chosen)

A project folder (`src/main/resources`, a game folder of the examples) serves the keys below it with no registration; a game with roots keeps its keys relative to its root, as `validate` reads them.

### B: the key of a file under no root is its name, as `validate` does

Rejected: a journal key such as `objects/bomb.json` could never be found, since a game's journal keys are paths in its resources.

### C: refuse a key found in several files by taking the first

Rejected: applying a group to the wrong copy of a file changes the project silently; an error of the group is cheap and visible.

## Consequences

- **Positive consequences:** the changes made in the in-game editor reach the project tree with the checks of the engine readers, from the command line or the CI; the command is testable headless.
- **Costs / constraints:** a journal recorded on a key rooted at a registry root only applies when the launcher registers that root; a changed file is rewritten in the layout of the writer (the first write of a hand-written file changes its layout, [`../features/edit-documents.md`](../features/edit-documents.md), "Saving").
- **Impact on modules and APIs:** `editor`: package-private `ApplyCommand`, `ApplyDocuments`, `DataFiles.locate` and `DataFiles.Location`; no public signature changes; the usage text and the Javadoc of `EditorLauncher` gain the command.
- **Impact on tests and documentation (including Android/DEX compatibility):** `ApplyCommandTest` (editor), `BombEditorTest` (examples), `EditorLauncherTest` (usage errors); `editor-command-line.md`, `testing.md`, `agent-workflow.md`, `edit-documents.md`; desktop only, no Android impact.
