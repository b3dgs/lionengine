# ADR-0410 — The patches of a player

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: decisions 3 and 4 of [`player-editor.md`](../features/player-editor.md), option A: the patched documents served by a provider placed first, a group that no longer applies reported, then dropped at the next save); agent for the names and the details below that the page leaves to its batch 2, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-007`, `REQ-SAVE-005`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

`REQ-EDIT-005` keeps the changes of a player as an operation journal in the writable storage of the platform, applied over the shipped data when the game loads a document, a group made on a changed document applied only if its `test` operations pass, otherwise skipped and reported. [ADR-0409](0409-the-scope-of-a-player.md) gives the scope that a patch read back must respect. Batch 2 of [`player-editor.md`](../features/player-editor.md) adds the patches to `edit-live`.

## Decision

1. **`PlayerPatches`** (public, final, `edit-live`): `new PlayerPatches(SaveStore store, Resources shipped, List<EditFormat> formats, PlayerScope scope)`, the scope closed (`IllegalArgumentException` otherwise, as for a `null` argument or a format named twice). The shipped resources must not hold the provider of the patches.
2. **Storage**: the patch of a document of key `k` is a `lionengine.journal` ([ADR-0345](0345-edit-journal-and-its-replay.md)) of the groups of `k`, written whole with its backup copy by the save store ([ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md)) under `getPatchKey(k)`, that is `PATCH_FOLDER` (`edit/player/`) followed by the path of `k`. `hasPatch(k)` tells whether the store lists it (its copy or its backup). A level of the player is the patch of its own key over its template.
3. **Loading**: `getProvider()` is a read-only `ResourceProvider` that has a key when the scope allows it and it has a patch, or when it is a level of the player (`isPatched(k)`); `open` replays the patch over the shipped bytes (the template's for a level of the player) at each call, never cached, and serves the bytes of the document (`EditDocument.toBytes()`); any other key is `MISSING` there, so the next providers serve it. A shipped document refused by its format is `INACCESSIBLE`.
4. **Replay**: each group of the patch in order: a group naming another document is refused (`Another document: <path>`); a group the scope refuses is refused with the message of the scope when its base is the hash of the document, and skipped (`the base differs and ` followed by that message) when it is not, since it may have been in scope on the document it was made on; never applied either way. Any other group is replayed by the journal's own rule (one group at a time). The outcome is kept: `getReport(k)` (a `ReplayResult`, `null` before the first replay or after a reset) and `getReports()` (every document replayed, in the order first replayed). A patch that neither its copy nor its backup can read is replayed as empty, the shipped document served and the failure kept as `getError(k)`.
5. **Writing** (package-private, used by the player editor of batch 3): `getKept(k)` returns the groups of the last replay of `k` that applied (the document is replayed first when it was not), and `write(k, groups)` rewrites the patch with exactly the groups given, each a group of `k` journaled with the revision and hash before it. The player editor writes the kept groups followed by the groups of its session that were not undone ([ADR-0411](0411-the-player-profile-of-the-in-game-editor.md)). A group skipped at the last load is thus dropped at the first save after it, never before. `reset(k)` deletes the patch and its backup and forgets its report.
6. **`ReplayResult` gains a public constructor** `ReplayResult(List<Entry>)` in `edit` (copied, `IllegalArgumentException` for `null` or a `null` entry): a front-end that replays groups one at a time with a check of its own before each reports them in one result, as `getReport` does. It is the only change of an existing public API in this batch, additive.
7. **Threads**: the runtime thread with the save store ([ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md)); the public methods are synchronized so that a loading worker may read the provider too.

## Options considered

- **The game calls the patches for each file (option B of decision 3).** Rejected by the owner: every reader would change, and a game could forget a file.
- **A group dropped at once when skipped, or kept forever (options B and C of decision 4).** Rejected by the owner.
- **The scope checked inside `Journal.replay`.** Rejected: `edit` knows no scope; a hook on the journal is a larger change of its API than a public constructor of the result.
- **An out-of-scope group always refused.** Rejected: after a game update the index of an object may name another one, and a group made in scope then reads as a refusal; the base tells the two cases apart.

## Consequences

- **Positive consequences:** the readers of a game load a patched document unchanged; a patch changed by hand never applies what the scope refuses; a game update keeps what still applies and tells the player what does not before it is dropped.
- **Costs / constraints:** a patched document is replayed at each load (allocation at the rate of loads); a corrupt patch, in both copies, is overwritten at the next save of its document.
- **Impact on modules and APIs:** `edit-live` gains `PlayerPatches`; `edit` gains the public constructor of `ReplayResult`; the package-private `Documents` reads a document under another key (a level of the player); no dependency changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PlayerPatchesTest` (8 tests: no patch and a level of the player served from its template, a change saved and served to a new game read by the level reader, a changed base applied and skipped then dropped at the save, groups out of scope written by hand, a file's `player-editable` parameter, the backup and an unreadable patch, the reset, the arguments), `JournalTest.testResultBuilt`, `PlayerPatchExample` and its test; shared code at the Java 21 level.

## Validation

Accepted with the page by the owner on 2026-12-16. Batch 2 of [`player-editor.md`](../features/player-editor.md).
