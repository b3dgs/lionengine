# ADR-0468 — What follows an edit is built from the edited files; listeners and paths of the edit modules

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-EDIT-004`; kept: `REQ-EDIT-005`, `REQ-EDIT-007`, `REQ-EDIT-009`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0344](0344-edit-formats-checks-recorded-groups-undo-and-redo.md) decisions 1, 8 and 9 (`hasSchema`, a merged step holding both groups, `getHistoryLimit`), [ADR-0345](0345-edit-journal-and-its-replay.md) decision 1 (the entry of a replay), [ADR-0349](0349-edit-live-module-and-changes-between-steps.md) decisions 2, 3, 9 and 10 (`DocumentProvider`, the constructor, the content an object is compared with, `stepsWorld`), [ADR-0360](0360-the-rule-of-a-field-in-edit.md) decisions 2, 3 and 5 (`write` of an `Object`, `escape`, `MemberPath`), [ADR-0401](0401-listeners-remote-groups-and-notice-of-the-live-editor.md) decisions 1, 3 and 4 (the names of the listener, the refusal told, `isReloaded`), [ADR-0402](0402-edit-session-module-protocol-and-pairing.md) decisions 4 and 8 (the profile of the hello, `getEditorName`), and [ADR-0411](0411-the-player-profile-of-the-in-game-editor.md) decision 1 (the constructor of a player)

## Context

The review of 2026-12-22 found that the in-game editor changed only what the game had already built: an object created after the edit of its file came from the shipped file, and an object added between two edits got the second and never the first (EDIT-4); the provider that would have corrected it was hidden (EDIT-3). It also found a socket left open by each refused attachment (EDIT-11), an applied change reported as refused when a listener failed (EDIT-15), `copy` operations that could exhaust the memory (EDIT-17), a rule of the journal that three classes wrote again for one group (EDIT-7), pointers built and walked by hand (EDIT-2), and listeners that broke the `onYyy` rule of the conventions (EDIT-13).

## Decision

### The edited files

1. **`LiveEditor.getProvider()` serves the files as edited.** A game places it first in the resources its loaders read: what it builds after an edit is right without a line of its own. It serves the opened documents only, and may be read by a loading worker.
2. **`EditDocument.over(resources)`** gives read-only resources that serve one document as edited and every other file from the game: what a reloader of a game's own format gives to its loader.
3. **`ObjectReloader.add` gives a living object the changes made before it was added.** The content an object has is the one its file had in the resources of the reloader when it was added, then each change it got; a pending object gets them with the next object added or the next change. `add` may therefore throw the `DefinitionException` or the `ResourceException` of the file.

### Applying and refusing

4. **Reloaders and listeners run after the change, outside of what can refuse it.** A reloader that fails is reported as before and the change stays applied. A listener that throws changes nothing of the result: every listener is told, then the exception goes to the loop.
5. **`Journal.replay(document, group)`** applies the replay rule to one group and keeps the group as recorded, with its tests, so it replays on another base as any other. The in-game editor and the patches of a player use it.
6. **A refusal keeps its exception**: `ReplayResult.Entry.refusal()`, and `LiveListener.onRefused` receives the `DefinitionException` or the `ResourceException` with its place in the file.
7. **The `copy` operations of a group copy at most 16 MiB together** (`JsonReader.DEFAULT_MAX_DOCUMENT_SIZE`, the largest document the reader takes), checked before each copy is made.
8. **A merged undo step holds the tests of the first group with the values of the last.** Groups that replace or test a value inside another one they replace keep both, one after the other. The journal keeps every group.

### Values and paths

9. **`FieldPath.write` and `change` take a `JsonValue`**, of any kind. `JsonValues` (`edit`) makes one from a number, a boolean or a text and compares two by content.
10. **`JsonPointer.child(name)`, `child(index)` and `find(root)`** build and follow a pointer, and the factories of `Operation` take one too. `FieldPath.escape` is removed.

### Names

11. **Listeners**: `LiveListener.onApplied`, `onRefused`; `LinkListener.onHello`, `onJournal`, `onGroup`, `onApplied`, `onRefused`, `onState`, `onInvalid`, `onEnded`. Nothing orders the answers of the game with its groups: `LinkListener` says so.
12. **`LiveEditor.beginStep()`** replaces `stepsWorld()`: it is called once per step and changes the state. The slowdown stays an `int` (`NORMAL`, `HALF`, `QUARTER`), checked in one place, `LiveEditor.isSlowdown`.
13. **Two constructors, one per profile**: `LiveEditor(inbox, resources, formats, store, log)` for a development build, `LiveEditor(inbox, patches, strings, log)` for a player, whose patches already hold the resources and the formats.
14. **Members without use are removed**: `EditFormat.hasSchema`, `EditDocument.getHistoryLimit`, `LiveEditor.isReloaded`, `PlayerPatches.getReports`, `GameSession.getEditorName`. The wire details of `SessionProtocol` are package-private.

### Session

15. **The protocol is at version 2**: the hello has no `profile` any more, since a session is served by a development build only. A game and an editor of different revisions are refused by the version check, not by a missing member.
16. **What cannot be served is refused at once**: `GameSession` refuses the editor of a player, `SessionConfig` a name that `network` refuses; `GameSession.start` and `EditorLink.connect` close the transports they were given when a value is invalid. The link closes its client at the end of the update in which the session was refused or ended.

## Options considered

- **The changes applied again by the game after it rebuilt its objects.** Rejected: each game would have to do it at every place that builds from a file, as Fox Hop did after it rebuilt its level.
- **An enumeration for the slowdown.** Rejected: the value is a divisor sent on the wire and compared by the desktop editor; one check is enough.
- **The answers queued with the groups to order them.** Rejected: the attachment of the desktop editor ends with the right hash without it, and an answer would wait for a long journal.
- **`JsonValue.of(...)` in `core`.** Not done: `JsonValues` is in `edit`, its only user with the modules over it.

## Consequences

- **Positive consequences:** an edited file is the file of the run for everything the game builds; a refusal names the line and the field; a wrong code no longer keeps a socket.
- **Costs / constraints:** the provider must be placed first by the game. A literal `null` as the first argument of `Operation.add` is ambiguous. A game and an editor must be of the same revision.
- **Impact on modules and APIs:** `edit`, `edit-live`, `edit-session`, `editor`, `editor-swing`, the examples and the showcase follow. No file format changes. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `EditorLinkTransportTest`, `ListenerFailureTest`, `SessionAnswersTest`, `CopyLimitTest`, `EditedFilesTest` and `SessionStartTest` hold the cases that failed before; `PageRowsTest` replaces `MemberPathTest`. No JDK API is added.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. Open questions: `OQ-303` (the frame size the in-game editor assumes) and `OQ-304` (`LevelEdits` out of the in-game editor module). Not checked in this batch: the Android build, and a socket opened by a `SessionWay`, which no test can see leak.
