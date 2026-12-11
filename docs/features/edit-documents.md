# Feature: edit documents, operations, undo and redo, the journal (phase E2 of the editor)

**Status: VALIDATED for what [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md), [ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md), [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 1, [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md), `REQ-EDIT-001`, `REQ-EDIT-003`, `REQ-EDIT-007` and `REQ-EDIT-010` state** (written on 2026-12-11, when the owner accepted the recommended options of phase E2, "all recommended"). Every choice these documents left to this page was the recommended option, and every one is a decision since the owner decision of 2026-12-11 (every PROPOSED choice validated); the batch that implements a choice records its final names in its ADR.

- Owner: project owner
- Roadmap phase: E2 of the editor ([`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7"); the area and its phases are in [`editor.md`](editor.md); the in-game editor of the same phase is [`in-game-editor.md`](in-game-editor.md)
- Affected modules: new shared module `edit` (declared by batch 1); `editor` (batches 4 and 5: the round trip of `examples` and the command `apply`); `showcase-editor` (batch 4: the round trip of `showcase`)
- Requirements: `REQ-EDIT-007` (operations, validation, undo and redo, the journal), `REQ-EDIT-003` (the round trip of the definition files; the levels follow in phase E5), `REQ-EDIT-001` (only files the engine loads), `REQ-EDIT-010` (the command `apply`, batch 5); kept unchanged: `REQ-DEF-001`, `REQ-DEF-002`, `REQ-EDIT-002`
- Applicable ADRs: [ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md) (the whole page), [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md) (the names and details of batch 1), [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md) (the names and details of batch 2), [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decisions 2, 3, 7, 8 and 9 (the editor a client of the engine, the module `edit` and its dependencies, the round-trip check), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) (the schemas), [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) decisions 2 and 3 (the format of a file and its engine reader, reused as the check of a document), [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decisions 1 and 2 (the game data and resource roots of an editor registry), [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 1 (the command `apply`), [ADR-0190](../decisions/0190-save-data-batch-1-json-writer.md) (the `JsonWriter` of `core`), [ADR-0044](../decisions/0044-java-21-shared-level-and-api-21-constraints.md) (shared code at the Java 21 level)
- Open questions involved: none
- Editor impact: this is the editor; it adds no parameter and changes no schema; it reads the schemas of every format and runs the engine readers as its checks

## Objective

One change model for every front-end of the editor ([ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md), context): a definition file opened as an edit document, changed only by groups of JSON Patch operations that are checked with the rules of the engine before they apply, undone and redone, recorded in a journal that can be replayed on another copy of the file, and saved in a form the engine loads with the same result. The in-game editor of this phase ([`in-game-editor.md`](in-game-editor.md)), the desktop editor of phase E3, the attachment of phase E6, the player patches and the agent server of phase E7 all build on it.

## Out of scope

- Levels: the level format is phase E5 ([ADR-0333](../decisions/0333-engine-native-level-format.md), [`editor.md`](editor.md)); an edit document over a level, its round trip and its helpers come with that page. Nothing here depends on a level.
- Helpers per format that turn a typed change into paths ("move this object", [ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md), "Costs"): each front-end writes the ones it needs; this page gives the paths and the operations.
- Applying a change to a running game, live reloaders and selection: [`in-game-editor.md`](in-game-editor.md).
- The players' patches applied over the shipped data when a game loads a document, and their scope rules: phase E7 ([ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decision 5); this page gives the journal and its replay they use.
- The agent server and the commands `import` and `render`: phases E5 and E7.
- The formats of other tools (Tiled, LDtk, Aseprite) and the provenance files: they have no engine reader in the editor and are not opened.
- A JSON Patch or JSON Pointer library: written by the project on the `JsonReader` and `JsonWriter` of `core` ([`editor.md`](editor.md), "Dependencies").

## Expected behavior

### Module (VALIDATED, ADR-0330 decision 7, ADR-0332 decision 7)

`edit` is a shared, optional, headless module (`lionengine-edit`, root package `com.b3dgs.lionengine.edit`), on `core` and `resources` only, at the Java 21 level with the Android constraints, built by the Android verification job; no object model, no rendering. Only `edit-live` and the editor modules depend on it ([`../architecture/modules.md`](../architecture/modules.md), "Planned modules of the editor"). Batch 1 declares it through flow B of [`../change-process.md`](../change-process.md).

### Edit document (VALIDATED, ADR-0332 decision 1)

An edit document is one definition file opened for editing. It has its resource key, its format (the text of the `format` member of its root, as `validate` reads it, [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) decision 3), its version (the `version` member), the schema of its format ([ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md)), a revision number and the hash of its content.

- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md), [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)): a document is opened from the bytes of the file, its key, its format and the resources of the game (or of the folder of the file): the bytes are read by the strict `JsonReader` of `core` with the key as source; a root that is not an object, a `format` that is not the one given, or a file the check of the format refuses (below) cannot be opened, and the `DefinitionException` of the engine says why, with file, line and field. A document is opened only for a format registered with a check: the editor never opens a file it cannot check.
- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)): the revision is `0` when the document is opened and grows by one at each group applied, an undo and a redo included; it is never reused, so a revision names one content of one opening.
- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)): the hash is `sha-256:` followed by the 64 lower-case hexadecimal digits of the SHA-256 digest (`java.security.MessageDigest`, on Android since API 1) of the canonical bytes of the document: the bytes the `JsonWriter` of `core` writes for its tree. A file written by hand and the same file saved by the editor have the same hash, so a journal made on one replays on the other.
- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)): the content of a document is a tree private to `edit`, built from the values the reader gives and written back by the `JsonWriter`; after each change the document gives its root as an immutable `JsonValue` read again from its canonical bytes, so that its lines, columns and JSON paths are those of the file as it will be saved.

### Operations and paths (VALIDATED, ADR-0332 decision 2)

Every change is an operation of JSON Patch (RFC 6902) whose paths are JSON Pointers (RFC 6901): `add`, `remove`, `replace`, `move`, `copy` and `test`, each itself a JSON object with the members of RFC 6902 (`op`, `path`, `from`, `value`). An editing gesture (moving ten objects, the drag of a slider) is one group of operations, undone as one. The rules of RFC 6902 hold, each error refusing the whole group:

- A pointer is `""` (the root) or a sequence of `/` and reference tokens, `~0` standing for `~` and `~1` for `/` in a token; an array index is `0` or a number without leading zero, and `-` names the place after the last element, for `add` only.
- `add` sets a member of an object (replacing a member that exists) or inserts an element in an array at its index or at `-`; the parent must exist.
- `remove` removes a member or an element that exists; `replace` replaces one that exists.
- `move` removes the value at `from` and adds it at `path`; a `from` that is a proper prefix of `path` is refused (a value cannot move into itself). `copy` adds a copy of the value at `from` at `path`.
- `test` checks that the value at `path` equals its `value`: the same kind, the same members whatever their order, the same elements in order, the same text, numbers equal by value (`1` equals `1.0`, as RFC 6902 states).
- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)), the subset: no operation but `test` on the root pointer `""`, and no operation that changes, removes or moves the `format` member of the root: a document keeps its format. A `value` is any JSON value; its numbers keep their kind (an integer stays an integer, a number with a fraction or an exponent stays a real), so that a parameter declared as an integer is never written as `1.0`.
- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)), member order: `add` of a new member appends it at the end of its object; `replace` and `add` over an existing member keep its place; `move` and `copy` into an object follow `add`. The order of the other members never changes ([ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md) decision 6).
- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)): an error of an operation is a `DefinitionException` whose source is the key of the document, whose path is the JSON path of the pointer that failed (`/traits/lionengine:movable/maxSpeed` gives `$.traits['lionengine:movable'].maxSpeed`), without line and column (`DefinitionException.UNKNOWN`), and whose message names the operation by its index in the group and the rule, for example `Operation 2 (replace): no member maxSped`.

### Validation (VALIDATED, ADR-0332 decision 3)

A group is checked before it is applied; a refused group changes nothing and names the field and the rule.

- Decided (owner decision of 2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), the check of a format: the engine's own reader of the format, as `validate` runs it ([ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) decision 3, [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 2: the editor never re-implements a rule of the engine). An edit format is a format name, its schema (or none, as for `lionengine.strings`) and its check: a function of the root, the resources and the key of the document, which throws the `DefinitionException` of `REQ-DEF-002` at the first error. A front-end builds the edit formats from the engine readers it knows; the `editor` module from the formats of its `EditorRegistry` (batch 4), the in-game editor from the readers its game registers ([`in-game-editor.md`](in-game-editor.md)).
- Decided (owner decision of 2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), the order of an application: the operations apply in order to a copy of the tree; the copy is written by the `JsonWriter` (a value it refuses, such as a text longer than its limit, refuses the group), read again by the `JsonReader`, then given to the check with resources that serve the new bytes under the key of the document before the resources of the game (a `StreamProvider` of `resources` placed first), so that a reader that loads its file through the resources (`ParticleLoader.load(resources, key)`) reads the changed content. Only when all of this passes does the document take the new tree, bytes, root and hash, and its revision grow by one.
- The refusal is the `DefinitionException` of the operation or of the engine reader: its message is the rule, its path the field, its parameter the declared parameter when the reader names one, its line and column those of the canonical bytes.

### Recorded group, undo and redo (VALIDATED, ADR-0332 decision 4)

Each document keeps the inverse of each applied group.

- Decided (owner decision of 2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), the recorded group: the document records a group as applied, with a `test` of the current value inserted before each `replace`, `remove` and `move` (of the value at its `from`) that the group does not already test at that path. The recorded group is the one the journal keeps and the one redo applies again; its tests make its replay safe on a changed base (below).
- Decided (owner decision of 2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), the inverse: computed when the group applies, operation by operation in reverse order: `add` of a new member or element gives `remove`, `add` over an existing member gives `replace` with the old value, `remove` gives `add` of the old value at the same place, `replace` gives `replace` with the old value, `move` gives `move` back (`from` and `path` swapped, the array index of the place it was taken from), `copy` gives `remove` (or `replace` with the old value when it overwrote a member), `test` gives nothing.
- Decided (owner decision of 2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), the stacks: undo applies the inverse of the last group through the same path as any group (checked, revision plus one, recorded in the journal as a group of its own) and moves it to the redo stack; redo applies the recorded group again; a new group empties the redo stack. A refused undo or redo (a check that changed in between, which a game registering a new factory can cause) leaves both stacks and the document unchanged.
- Decided (owner decision of 2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), merging: a front-end may apply a group as the continuation of the last one (a slider dragged through many values): when the last group of the undo stack and the new one replace exactly the same pointers, they become one undo step whose inverse is the inverse of the first; each still enters the journal.
- Decided (owner decision of 2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)), the history limit: 256 groups by default, settable per document from 1; the oldest group is dropped from the undo stack, never from the journal.

### Journal (VALIDATED, ADR-0332 decision 5)

A journal is a list of groups, each with the key of its document, the revision and the content hash it applies to, written as JSON; it serves the attachment of phase E6, the players' changes of phase E7, the agents, and the command `apply` (batch 5).

- Decided (owner decision of 2026-12-11), the file format (`lionengine.journal`, version 1, with its schema in `edit`, so that `schema` and `validate` of the editor can register it):

  ```json
  {
    "format": "lionengine.journal",
    "version": 1,
    "groups": [
      {
        "document": "com/b3dgs/lionengine/showcase/meadow/particles/dust.json",
        "revision": 3,
        "base": "sha-256:9f2c...e1",
        "label": "drag",
        "operations": [
          {"op": "test", "path": "/drag", "value": 4},
          {"op": "replace", "path": "/drag", "value": 6}
        ]
      }
    ]
  }
  ```

  `document` is the resource key of the document, `revision` and `base` the revision and hash of the document the group was applied to, `label` an optional text for a history list (no game reads it), `operations` the recorded group, at least one operation. `comment` is allowed at the root and in a group, as in every engine file. Written by the `JsonWriter` of `core` in the order of the groups.
- Decided (owner decision of 2026-12-11), replay: the groups of a journal are replayed in order on the documents their key names. A group whose `base` equals the hash of its document is applied as any group. A group whose `base` differs is applied only if it holds at least one `test` and all its `test` operations pass; otherwise it is skipped. A skipped group, and a group refused by its check, is reported with its index, its document and the reason (the base differs and a test failed, with its pointer; the base differs and the group has no test; the refusal of the check), and the replay goes on with the next group. The revision of a group is reported, never compared.
- Decided (owner decision of 2026-12-11): replaying changes documents only; writing them back is the caller's (the command `apply` writes files, the player patches of phase E7 stay in user storage).

### Saving (VALIDATED, ADR-0332 decision 6, REQ-EDIT-001, REQ-EDIT-003)

A saved document is written by the `JsonWriter` of `core`: the members keep their order and the indentation is the writer's one layout (two spaces, one member or element per line, a final line feed), so that a change gives a small diff under version control. A field equal to its default is written or left out as the original file had it: a field present stays present, since no operation removes a member but `remove` (and `move` from it).

- Decided (owner decision of 2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)): a document gives its canonical bytes; writing them to a file or to a store is the caller's. The first save of a file written by hand rewrites it in the layout of the writer (an array written on one line takes one element per line, a real such as `1.50` becomes `1.5`): the values the engine reads do not change, and every later save changes only the lines of the changed values.
- Decided (owner decision of 2026-12-11), the round trip of `REQ-EDIT-003`: a file is loaded as an edit document, saved, and loaded again by the engine with the same result when (1) its tree and the tree of the saved bytes are equal member by member, in order, kind and value (a real compared by its bits, so `-0.0` stays `-0.0`), (2) the engine reader of its format reads the saved bytes without error, and (3) saving the saved document again gives the same bytes and the same hash. The `JsonWriter` contract (the strict reader reads back equal values) makes (1) hold for every file the reader accepts; the batch 4 test checks it on every file.

### Command `apply` (VALIDATED, ADR-0337 decision 1, REQ-EDIT-010)

`apply` applies an operation journal to a project. Decided by the owner on 2026-12-11, brought into phase E2 (the page [`editor.md`](editor.md) lists it under E7) so that the changes made in the in-game editor on the desktop reach the project tree with the checks of this page ([`in-game-editor.md`](in-game-editor.md), "Saving the changes"):

```text
editor apply <journal> <folder>...   applies the groups of the journal to the data files under the folders
```

- The journal is read and checked against its schema; each group names its document by its resource key, found under the folders given, by the resource roots of the registry ([ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decision 2: a folder whose path ends with a root serves the keys below it), as a game launcher of the editor knows them; a key found in no folder, or in two, is an error of the group.
- Each document is opened with the edit format of its format from the registry, the groups replayed in order (above), and the document written back to its file, in place, only when at least one of its groups applied; a file is written whole (written to a temporary file of its folder, then moved over the old one).
- Output and exit codes as `validate` ([ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) decision 4): one line per skipped or refused group, `journal:group N: skipped (document D, test failed at /drag)` or the refusal with its location, then `Applied A of N groups to F files.`; exit code `0` when every group applied, `1` when a group was skipped or refused (the files whose groups applied are still written), `2` a usage, input or output error.

## Envisaged APIs / contracts

Module `edit`, root package `com.b3dgs.lionengine.edit` ([`../architecture/interfaces.md`](../architecture/interfaces.md) section 3). Names decided by the owner decision of 2026-12-11, each batch recording its final names in its ADR; the names of batch 1 are fixed by [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md), those of batch 2 by [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md):

- `JsonPointer` (batch 1, done): a parsed pointer of RFC 6901, `parse(String)`, `ROOT`, `END`, `getTokens()`, `getText()`, `isRoot()` and `getPath()` (for the errors).
- `Operation` (batch 1, done): one operation, immutable, its `Kind` (`ADD`, `REMOVE`, `REPLACE`, `MOVE`, `COPY`, `TEST`, `getName()`), `getPath()`, `getFrom()`, `getValue()`; factories `add`, `replace` and `test` with values given as `JsonValue`, `long`, `double`, `boolean` or `String` (the only way outside `core` to make a value is the reader, so the factories make it), `remove(path)`, `move(from, path)`, `copy(from, path)`; `read(JsonValue)` and `write(JsonWriter)` as its JSON object.
- `OperationGroup` (batch 1, done): the operations of a gesture, in order, and an optional label; immutable; at least one operation; `size()`, `get(int)`, `getOperations()`, `getLabel()`.
- `EditFormat` and `DocumentCheck` (batch 2, done): the record `EditFormat(name, schema or null, check)` with `hasSchema()`; `DocumentCheck.check(JsonValue root, Resources resources, ResourceKey key)`, throwing `DefinitionException`.
- `EditDocument` (batches 1 and 2, done): `open(byte[], ResourceKey, EditFormat, Resources)`; `getKey()`, `getFormat()` (the name), `getVersion()`, `getSchema()`, `getRevision()`, `getHash()`, `getRoot()`; `apply(OperationGroup)` returning the recorded group, `apply(OperationGroup, boolean merge)`; `canUndo()`, `undo()`, `canRedo()`, `redo()` (each returning the group it applied, as recorded), `getHistoryLimit()`, `setHistoryLimit(int)`, `DEFAULT_HISTORY_LIMIT`; `toBytes()`.
- `Journal` and its groups (batch 3): read from and written as `lionengine.journal`, its schema (`getSchema()`), a group added per applied group of a document, and `replay`, whose result lists the applied, skipped and refused groups with their reasons.
- In `editor` (batch 4): the edit formats of an `EditorRegistry` (its formats with their readers as checks); (batch 5) the command `apply`, package-private as the other commands.

The canonical names of [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md) apply. No public mutable tree: a front-end reads a document through its `JsonValue` root and changes it through operations only.

## Batches (order)

1. **The module, pointers, operations and the document** (`REQ-EDIT-007`, `REQ-EDIT-001`). Declares `edit` (POM, aggregator, its row moved into [`../architecture/modules.md`](../architecture/modules.md), its root package in [`../architecture/interfaces.md`](../architecture/interfaces.md), [`../android-compatibility.md`](../android-compatibility.md), [`../testing.md`](../testing.md)); `JsonPointer`, `Operation`, `OperationGroup`; `EditDocument` opened from bytes with its tree, revision, hash and canonical bytes, applying a group of the six operations with the rules and the subset above, without a check yet (a format with a check that accepts everything); its example `EditDocumentExample` in `examples` (a particle file changed, saved, printed). Depends on: phase E1 (done). Read: this page ("Edit document", "Operations and paths", "Saving"), ADR-0332, `JsonReader`, `JsonWriter`, `JsonValue`, `JsonObject`, `JsonArray`, `DefinitionException` of `core` and their tests, `JsonPath` (the path syntax of the errors), ADR-0044 and [`../android-compatibility.md`](../android-compatibility.md), "Before using a Java language feature, a Java API or a dependency in shared code" and "Java features and APIs at API 26". Acceptance: one test per operation and per error case of RFC 6902 (the examples of its appendix A), the pointer escapes and `-`, the subset refusals, the member order, the hash of a file written by hand equal to that of its saved form, `check-modules.py` and the Android verification job green. Model Opus, effort `high`.
2. **Validation, the recorded group, undo and redo** (`REQ-EDIT-007`). `EditFormat`, `DocumentCheck`; the order of an application with the check over resources that serve the new bytes first; the recorded group with its tests; the inverse; the undo and redo stacks, merging, the history limit; a refused group, undo or redo changing nothing. Depends on: 1. Read: this page ("Validation", "Recorded group, undo and redo"), ADR-0332 decisions 3 and 4, ADR-0341 decision 3, `StreamProvider` and `Resources` of `resources`, `ParticleLoader` (a reader through the resources) and `ObjectDefinition.read` (a reader of a root) with their tests. Acceptance: a group refused by the engine reader of a particle file names its field and parameter and leaves the document, its revision and its hash unchanged; the inverse of each operation, checked by applying a group then its inverse and comparing the canonical bytes; redo emptied by a new group; merging of slider groups; the limit. Model Opus, effort `high`.
3. **The journal and its replay** (`REQ-EDIT-007`). The format `lionengine.journal` with its schema (closed, as the engine format readers close theirs), read and written; a group added per applied group, undo and redo included; replay on the same base, on a changed base with passing and failing tests, without tests, refused by the check, each reported. Depends on: 2. Read: this page ("Journal"), ADR-0332 decision 5, ADR-0335 decision 5 (what phase E7 will do with it), `Schema`, `Parameter` and one format reader with its schema (`ParticleLoader`). Acceptance: a journal written then read gives equal groups; a replay after a change of the base applies the groups whose tests pass and reports the others; the `SchemaContract` suite bound to the journal schema. Model Sonnet, effort `high`.
4. **The round trip of every data file of `examples` and `showcase`** (`REQ-EDIT-003` for definition files, `REQ-EDIT-001`, the round-trip check of [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 9). `editor` adds `edit` to its dependencies and gives the edit formats of its registry; a test of `editor` opens, saves and checks every file of `examples` of a registered format, and a test of `showcase-editor` every file of `showcase` with the launcher of its game, by the three conditions of "Saving"; the files are not rewritten in the repository. Depends on: 2. Read: this page ("Saving"), `EditorRegistry`, `DataFile`, `ExamplesDataTest`, `ShowcaseDataTest`. Acceptance: every file of a registered format round trips, the count of files per format recorded in the "State" below; a test whose check refuses the saved bytes shows that a broken round trip fails. Model Sonnet, effort `medium`.
5. **The command `apply`** (`REQ-EDIT-010`, `REQ-EDIT-001`). The command of "Command `apply`", its usage line, its output and exit codes, `lionengine.journal` registered by `EngineExtension` (so that `validate` checks a journal and `schema` writes its JSON Schema); [`../testing.md`](../testing.md) and [`../agent-workflow.md`](../agent-workflow.md) give the command to an agent. Depends on: 3 and 4. Read: this page ("Command `apply`"), ADR-0341 decision 4, `CommandLine`, `ValidateCommand`, `EditorLauncherTest`, `ValidateCommandTest`. Acceptance: tests over fake standard output and error and a temporary folder: a journal applied to two files, a skipped group and exit code `1` with the other file written, a key in no folder, a broken journal, a file that cannot be written; `BombEditor` applies a journal to the object files of its example. Model Sonnet, effort `high`.

## Lifecycle and concurrency

A document lives from its opening until its owner drops it; it holds no stream, file or native resource, and needs no closing. It is not thread-safe: one thread uses it at a time, the thread of its front-end (in a running game, the runtime thread, [`in-game-editor.md`](in-game-editor.md)); the `JsonValue` root it gives is immutable and may be read by any thread once published. Its check runs on the thread that applies the group and reads through the resources given, which are thread-safe for reading (`Resources`). A journal is a value: built, read, written and replayed on one thread. Nothing is allocated per frame: a group is applied on a gesture, never in a frame loop; applying one writes and reads the whole document (its size is bounded by the limits of the reader, 16 MiB by default).

## Units and Android/DEX compatibility

No unit of its own: the values are those of the files, declared by their schemas and never converted. `edit` is shared code at the Java 21 level, built and run by the Android verification job from batch 1: it uses `java.util` collections, `java.security.MessageDigest` (`SHA-256`, on Android since API 1), `java.nio.charset.StandardCharsets` (API 19) and the JSON types of `core`; no API above API 26 and no desugared library ([`../android-compatibility.md`](../android-compatibility.md)). The command `apply` (batch 5) is in `editor`, desktop only.

## Dependencies

`edit`: `core`, `resources`; no third-party library (JSON Patch and JSON Pointer written by the project, [`editor.md`](editor.md), "Dependencies"). Batch 4 adds `edit` to `editor`; `showcase-editor` reaches it through `editor`. Forbidden: any engine module depending on `edit` (only `edit-live` and the editor modules, [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 7); a user interface, a renderer or a frontend type in `edit`; reflection.

## Tests

- Unit tests: `JsonPointerTest` (parsing, escapes, `-`, errors), `OperationTest` (each kind read and written, its factories), `EditDocumentTest` (each operation and each error of RFC 6902 with the examples of its appendix A, the subset refusals, the member order, the kind of numbers, revision and hash, canonical bytes), `EditDocumentCheckTest` (a group refused by a check changes nothing, the refusal with its field and rule, the new bytes served first), `UndoRedoTest` (inverse of each operation, stacks, merging, limit, refused undo), `JournalTest` (read and write, replay on the same and a changed base, skipped and refused groups reported).
- Contract tests: the `SchemaContract` suite of the `core` test JAR bound to the journal schema (batch 3).
- Integration tests: `RoundTripTest` of `editor` over `examples` and of `showcase-editor` over `showcase` (batch 4); `ApplyCommandTest` of `editor` (batch 5); the example `EditDocumentExample` run headless by its test (batch 1).
- Platform/performance tests: none (headless, never on a frame path); the Android verification job builds and runs the shared module.

## State

Specified on 2026-12-11 (phase E2, owner acceptance of the recommended options). Each batch records here what it delivered, with its date, ADR and the gaps it found.

- Batch 1 (2026-12-11, [ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)): the module `edit` declared (`core`, `resources`, Java 21; its row in [`../architecture/modules.md`](../architecture/modules.md)); `JsonPointer`, `Operation`, `OperationGroup` and `EditDocument` opened from bytes, a key and a format, with its revision, its hash and its canonical bytes, applying the six operations with the rules and the subset above; example `EditDocumentExample` (a particle file changed by one group, saved, read again by `ParticleLoader`). Details fixed by the ADR: an operation is named by its index counted from `0`; the members an operation does not use are ignored (RFC 6902 appendix A.11); a `move` to its own path changes nothing; the root pointer is refused as `from` too; after the operations the new content is written, read again and its header (`format`, an integer `version`) checked as at the opening, so a group cannot remove the version. Android: `edit` is taken by the Android build from the aggregator `pom.xml` like every shared module, so the verification job lints it (`NewApi`) and dexes it with D8 and R8; it uses only APIs of API 1 or verified on API 26 ([`../android-compatibility.md`](../android-compatibility.md), "Pending checks of the accepted decisions"). Gap: no device test runs `edit` on the API 26 emulator yet (the device tests live in `android/verification`, outside this batch), so its run time on Android is not verified; a later batch adds an `EditTest` there. No check of a format yet (batch 2): a group is refused only by the rules above.
- Batch 2 (2026-12-11, [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md)): `EditFormat` and `DocumentCheck`; `EditDocument.open(bytes, key, format, resources)` runs the check of the format on the file as given, and each group, undo and redo runs it on the new canonical bytes, served under the key by a `StreamProvider` placed before the resources of the game (read only); the recorded group with its tests, the inverse of each operation, the undo and redo stacks, merging and the history limit (256). Details fixed by the ADR: a test is not inserted when the tests directly before the operation already test its pointer; the inverse of the removal of a member also removes and adds again the members that followed it, so an undo gives the same canonical bytes; a `move` that overwrote a member is undone by `replace` then `add`; a group that changes nothing leaves both stacks unchanged; merging needs the last step pushed by a group applied right before (no undo or redo in between), and the merged step redoes both recorded groups; undo and redo return the group they applied, as recorded, for the journal of batch 3. The particle reader checks `EditDocumentExample` (a drag below zero refused with its field and parameter, one undo); `edit` cannot depend on `graphics`, even in test scope, so `EditDocumentCheckTest` checks with a reader on a `Schema` parameter of `core`. Gap: none.

## Acceptance criteria

- [ ] Requirements covered: `REQ-EDIT-007` (batches 1 to 3), `REQ-EDIT-003` for definition files (batch 4), `REQ-EDIT-010` for `apply` (batch 5).
- [ ] API reviewed in the pull request of each batch, its names recorded in the ADR of the batch.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc.
- [ ] Headless example (`EditDocumentExample`), its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling (`scripts/check-modules.py`).
- [ ] Android/DEX compatibility verified: `edit` built and run by the Android verification job.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 430
phase: E2
modules: `edit`; batch 4 `editor`, `showcase-editor`; batch 5 `editor`
requirements: REQ-EDIT-007, REQ-EDIT-003, REQ-EDIT-001, REQ-EDIT-010
batches: 5
done: 1 (2026-12-11, ADR-0343), 2 (2026-12-11, ADR-0344)
remaining: 3 to 5; next: batch 3 (the journal and its replay)
-->
