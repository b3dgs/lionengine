# ADR-0401 — Listeners, remote groups and a notice line for `LiveEditor`

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (2026-12-15: every recommended option of [`editor-attachment.md`](../features/editor-attachment.md), among them decisions 9 and 12: the groups applied told to a listener with their origin, the pairing code in a notice line of the in-game editor); agent for the names and the details below that the page leaves to its batch 2, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-004`, `REQ-EDIT-005`
- Open questions resolved: none
- Supersedes / superseded by: none; extends [ADR-0349](0349-edit-live-module-and-changes-between-steps.md) (the changes posted between steps) and [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) (the controls bar)

## Context

Engine change request 2 of [`editor-attachment.md`](../features/editor-attachment.md): the session of `edit-session` (batch 3) must send to the desktop editor each group the game applied, never send back a group that came from the editor, post the groups of the editor so that the game applies them by the replay rule of the journal ([ADR-0345](0345-edit-journal-and-its-replay.md)), and show its pairing code in the game. `LiveEditor` told nobody what it applied, applied only groups made in the game, and its controls bar showed only refusals.

## Decision

1. **`LiveListener`.** A public interface of `edit-live` with two methods: `applied(EditDocument document, JournalGroup group, boolean remote)`, called on the runtime thread after each group applied (a post, an undo, a redo, a remote group), with the group as it entered the journal of the run (its revision and base hash before it) and after the reloaders of its format; and `refused(ResourceKey key, JournalGroup group, RuntimeException refusal)`, called for each remote group refused. A local refusal is told to no listener: the interface shows it already. `addListener` (in order, `null` refused) and `removeListener`; `close()` drops them.
2. **The origin of a group: `postRemote(JournalGroup)`, not a flag of `post`.** The page envisaged `post` taking the origin; a remote group differs in more than its origin (it names its document by key and carries the hash it was made on, applied by the replay rule), so it is its own method. Any thread, through the inbox as `post`; at the start of the next turn the group is applied to the document of its key by a one-group replay ([ADR-0345](0345-edit-journal-and-its-replay.md): applied as any group when its base is the hash of the document, otherwise only if it holds a `test` and every test passes), added to the journal of the run with the revision and hash of the document before it, the reloaders called, the listeners told with `remote` `true`.
3. **Refusals of a remote group.** A format with no reloader is refused with `Format not edited by the game: <format>` (the game would not follow the change); a group the replay skips or the check of the format refuses with `Group not applied: <reason>`; a missing file or a file with no edit format as a post is. Each is reported as any refusal (`getLastRefusal`, `getRefusalCount`, the log) and told to the listeners.
4. **What the session reads.** `getDocuments()` (the documents opened, a copy), `getJournalGroups()` (the journal of the run, in order) and `isReloaded(format)`, on the runtime thread.
5. **A notice line.** `setNotice(String)` (runtime thread, `null` refused, empty clears) and `getNotice()`: the status line of the controls bar, where a refusal is shown, shows the notice when the interface opens and each time a new one is set; a later refusal replaces it in that line, a later notice the refusal. The session writes `Attach: <code> (port 19890)` there.

## Options considered

- **Option A, a listener, a method for remote groups and a notice (chosen).** The session stays outside `edit-live`, which knows no network; the replay rule is the one of the journal.
- **Option B, `post(key, group, origin)`.** Rejected: a remote group needs its base hash for the replay rule, which `post` has no place for, and a local post never needs it.
- **Option C, the session polls the journal of the run.** Rejected: no origin, and the undo of a remote group could not be told from a local one.

## Consequences

- **Positive consequences:** any code of a development build can follow what the in-game editor applies; the desktop editor's groups are applied with the same checks and reloaders as the game's.
- **Costs / constraints:** a listener runs on the runtime thread at the start of a turn and must not block it.
- **Impact on modules and APIs:** `edit-live` gains `LiveListener`, `LiveEditor.addListener`, `removeListener`, `postRemote`, `getDocuments`, `getJournalGroups`, `isReloaded`, `setNotice`, `getNotice`, and the package-private `RemoteGroups`; no other module changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `LiveListenerTest` (local groups and an undo told, a remote group applied and journaled with its base, a remote group on another base applied by its tests or refused, a remote group the reader refuses, a format with no reloader and a file with no format refused, a local refusal told to nobody, a listener removed); `LiveInterfaceTest.testNotice`; the example `LiveListenerExample` and its test; the row of `edit-live` in the API index. Nothing new for Android: plain Java collections.

## Validation

Accepted with the page by the owner on 2026-12-15. Batch 2 of [`editor-attachment.md`](../features/editor-attachment.md).
