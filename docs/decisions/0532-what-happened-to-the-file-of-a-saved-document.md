# ADR-0532 — What happened to the file of a saved document

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened") and agent (the shape of the API, left to the review of the pull request)
- Related requirements: `REQ-SAVE-008` (its wording changes), `REQ-SAVE-005`, `REQ-SAVE-006`
- Open questions resolved: none; answers the engine change request #1444 and the store part of #1443
- Supersedes / superseded by: supersedes in part [ADR-0528](0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) decision 7 (nothing written at the read, the first content always kept)

## Context

A `SavedDocument` gives the defaults for a file that is missing, refused or unreadable, and tells which by the log only. Swell Window must ask its player before a new game replaces a save that may be whole: it needs to know what happened, and whether the refused content has a copy, before the first save. It also keeps a log that grows over the 1 MiB that `SaveStore.openOrOff` reads.

## Decision

1. **`SavedDocument.getLoad()` tells what happened at the read**, and a save does not change it:
   - `READ`: the value is the one of the file, or of its backup;
   - `MISSING`: there is no file, also with a store that is off;
   - `REFUSED`: the codec refused the file, and the backup gave no value;
   - `UNREADABLE`: a failure of the storage or a content over the read limit, and the backup gave no value. The file may be whole.

   When the file and its backup fail for different reasons, the state is the one of the file; with a backup alone, it is the one of the backup.
2. **The refused content is written to `refusedKey` at the read**, by the constructor. The file itself is not written while the value does not change. A copy that fails is a warning (`Refused file not copied: <refusedKey>`) and the game goes on: the save that replaces the file tries again before, and fails without replacing the file while the copy cannot be written.
3. **A last argument of the constructor, `Keep`, says which content stays** when an earlier run kept another one: `FIRST`, the default, keeps the earlier one with a warning at the read; `LATEST` replaces it.
4. **`isRefusedKept()` tells whether the refused content of the file is under `refusedKey`**, copied by this document or by an earlier run, also when the value comes from the backup. It is `false` when nothing was refused, no key was given, another content stays there, the copy failed, or the file is `UNREADABLE`, whose content is unknown. A save that makes the copy turns it to `true`.
5. **`SaveStore.openOrOff` takes a read limit**, for a game id or a folder: `openOrOff(gameId, log, readLimit)` and `openOrOff(folder, log, readLimit)`, from 1 byte to 16 MiB. The store has this limit, off or not. A limit out of range is an `IllegalArgumentException`, before the folder is created and before anything is logged.

## Options considered

### The refused content written before the first save only

It writes nothing for a player who changes nothing. But the game cannot tell, when it asks its player, whether the only copy is about to be replaced.

### The value as an `Optional`, and a codec that records its refusals

A file that cannot be opened never reaches the codec, so an unreadable file and a missing one stay the same for the game.

### The latest refused content always kept

The first is the one the player had before anything went wrong. A game whose save goes on from version to version prefers the latest: it says so.

### A method that changes the read limit of a store

Two stores over one folder break the rule that the store alone reads and writes it.

## Consequences

- Positive consequences: a game asks before it replaces the only copy of a progress (`SaveOnBackgroundExample.isProgressAtRisk`); a save over 1 MiB is read in a store that never stops the game.
- Costs / constraints: a document with a `refusedKey` may write at the start of the game. An unreadable file has no content to keep.
- Impact on modules and APIs: `composition`: `getLoad`, `isRefusedKept`, a constructor, `Load` and `Keep` of `SavedDocument`; `resources`: two forms of `SaveStore.openOrOff`.
- Impact on tests and documentation (including Android/DEX compatibility): `SavedDocumentTest`, `SaveStoreFolderTest`, `SaveOnBackgroundExampleTest`; `REQ-SAVE-008` and [`features/save-data.md`](../features/save-data.md). No JDK API is added.

## Validation

The test classes above. Accepted on the request of the owner of 2026-12-27, who asked for the change of `REQ-SAVE-008` through #1444.
