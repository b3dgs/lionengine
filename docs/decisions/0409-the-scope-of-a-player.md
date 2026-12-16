# ADR-0409 — The scope of a player

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: [`player-editor.md`](../features/player-editor.md) validated, one pull request for phase E7); agent for decision 2 of that page (option A, restating [ADR-0335](0335-in-game-editor-for-developers-and-players.md) decision 1) and for the names and rules below that the page leaves to its batch 1, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-002`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

`REQ-EDIT-005` lets a player of a released game change only what the game allows: the `player-editable` parameters of a schema ([ADR-0331](0331-parameter-schemas-of-definition-factories.md)) and the level operations the game declares ([ADR-0335](0335-in-game-editor-for-developers-and-players.md) decisions 1 and 5). The same check must hold when the player makes a change and when a patch is read back from the storage, where a file may have been changed by hand. Batch 1 of [`player-editor.md`](../features/player-editor.md) adds that check to `edit-live`.

## Decision

1. **`PlayerScope`** (public, final, `edit-live`): built by the game on the runtime thread, then closed with `close()` (`isClosed()`); a change after the close is an `IllegalStateException` (`Scope closed`), a closed scope is read only and may be read from any thread. `allowFile(ResourceKey)`, `allowLevel(ResourceKey level, List<LevelObject> definitions, Set<LevelOperation> operations, Registry<?> kinds)`, `addPlayerLevel(ResourceKey key, ResourceKey template)`; `isAllowed(key)` (a file or a level), `isLevel(key)`, `getOperations(level)`, `getDefinitions(level)`, `getPlayerLevels()`, `getTemplate(key)`; `check(EditDocument, OperationGroup)` throws an `IllegalArgumentException` naming the first operation out of scope, `Not allowed for a player: <op> <path>` (the kind in lower case, the pointer as written), or `Not allowed for a player: <key>` for a document outside the scope. A key is either a file or a level of the scope, never both. A `null` argument or a list holding `null` is an `IllegalArgumentException`.
2. **The definitions of a level are `LevelObject`s, not keys** (a final name the page left open: it wrote `List<ResourceKey>`). An object of a level is of a listed definition when it has the same `file` and the same registry `id` as one of them (either may be absent, compared as written); its name, position and values do not count. So a game lists a definition file (`light-crate`) and a kind of its registry (`foxhop:monster`) the same way, as the level mode of [ADR-0385](0385-live-reloader-of-levels-and-level-mode-of-the-in-game-editor.md) lists them for its place buttons. The `Registry<?>` given with them is the registry of the kinds of the level: the schema of an object's `id` gives its values for `VALUES`.
3. **`LevelOperation`** (public enum): `PLACE`, `MOVE`, `REMOVE`, `VALUES`. Each allows exactly the shapes that `LevelEdits` makes ([ADR-0382](0382-operations-of-a-level-document-in-edit-live.md)), on objects of a listed definition, under `/layers/<l>/objects/<o>`:
   - `PLACE`: one `add` per group of an object at the end of the objects of an object layer (`-` or the size of the list), its definition listed, with no `values` or, when `VALUES` is declared too, values that reach only `player-editable` parameters of its kind;
   - `MOVE`: a `replace` of `x` or `y`;
   - `REMOVE`: a `remove` of the object, the only change of its group;
   - `VALUES`: an `add`, `replace` or `remove` below `values` that reaches only `player-editable` parameters of the schema of the object's registry id; an object with no id (a definition file) has no values a player may change.
   The changes of a group below the object it places are checked against that object. The cells, the shapes, the layers, the size, the tilesets and the properties of a level are never in the scope of a player.
4. **The parameters of a file**: an `add`, `replace` or `remove` is allowed when its pointer reaches a `player-editable` parameter of the schema of the document's format, through the nested schemas on its way (an object parameter by its member name, a list by an index token, then its element's schema); a pointer above such a parameter is allowed only when every member of the value it writes, and of the value it replaces or removes, reaches a `player-editable` parameter. A `test` is always allowed, as it changes nothing; a `move` and a `copy` never are.
5. **Player levels**: `addPlayerLevel(key, template)` records a level of the player served under `key` from the shipped `template`; its scope is the one `allowLevel` gives to `key` (batch 2 serves it).

## Options considered

- **Definitions as keys (`List<ResourceKey>`, the page's sketch).** Rejected: a kind of a level's registry has no file, so the monsters of Fox Hop could not be listed.
- **A pointer above a `player-editable` parameter refused outright.** Rejected: `LevelEdits.setValue` adds the missing objects on the way to a value; such a group would never be allowed.
- **Checking only the changed members of a `replace` above a parameter.** Rejected for now: it needs a diff of two values; a `replace` that carries a non-editable member, even unchanged, is refused. The editor of batch 3 writes the editable parameter itself.

## Consequences

- **Positive consequences:** one check, made by the editor and by the reader of a patch, so a hand-written patch cannot reach what the game does not allow; the scope is data only (keys, registry ids, operations), with no class or reflection ([ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md)).
- **Costs / constraints:** the values of an object built from a definition file (its traits) are out of the scope of a player; a `replace` of an object of values that holds a non-editable member is refused even when that member does not change.
- **Impact on modules and APIs:** `edit-live` gains `PlayerScope` and `LevelOperation`, and the package-private `ScopeRules` and `LevelScope`; no dependency changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PlayerScopeTest` (10 tests: the parameters of a file, a value above a parameter, `move`, `copy` and `test`, a document out of scope, each level operation allowed and refused, a definition not listed, a cell, a layer, a value not flagged, groups written by hand, player levels, the arguments), `PlayerScopeExample` and its test; shared code at the Java 21 level, no new API of the JDK.

## Validation

Accepted with the page by the owner on 2026-12-16. Batch 1 of [`player-editor.md`](../features/player-editor.md).
