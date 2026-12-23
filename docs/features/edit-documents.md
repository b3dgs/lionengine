# Edit documents: operations, undo and redo, the journal

The change model of every front-end of the editor: a definition file opened as a document, changed only by groups of JSON Patch operations that the rules of the engine check, undone and redone, recorded in a journal, and saved in a form the engine loads with the same result.

- State: Available
- Modules: `edit`; the round trip and the command `apply` in `editor`, `showcase-editor`
- Requirements: `REQ-EDIT-007`, `REQ-EDIT-003`, `REQ-EDIT-001`, `REQ-EDIT-010`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0332, ADR-0337, ADR-0341, ADR-0342, ADR-0343, ADR-0344, ADR-0345, ADR-0346, ADR-0348, ADR-0360, ADR-0468, ADR-0471, ADR-0478

## What it does

- Opens a file only with the check of its format, and refuses a change the engine would refuse, with the field and the rule.
- Applies a gesture as one group, undone as one, and joins the values of a dragged slider into one undo step.
- Records every group in a journal file, and replays it on another copy of the files, even one that changed.
- Applies a journal to the files of a project from the command line.
- The in-game editor ([`in-game-editor.md`](in-game-editor.md)), the desktop editor ([`desktop-editor.md`](desktop-editor.md)), the attachment ([`editor-attachment.md`](editor-attachment.md)), the changes of the players ([`player-editor.md`](player-editor.md)) and the agent server ([`editor-command-line.md`](editor-command-line.md)) build on it.

## Rules

### Document

- `EditDocument.open(bytes, key, format, resources)` reads the bytes with the strict `JsonReader`, the key as source. A root that is not an object, a `format` other than the one given, a missing `version` and a file its check refuses are a `DefinitionException` with file, line and field.
- An `EditFormat` is a format name, its schema (`null` for a format that has none) and its check, a `DocumentCheck` over the root, the resources and the key: the engine's own reader of the format. The editor implements no rule of the engine a second time.
- The revision is `0` at the opening and grows by one at each group applied, undo and redo included; it is never reused.
- The canonical bytes are those the `JsonWriter` of `core` writes for the content. The hash is `sha-256:` followed by the 64 lower-case hexadecimal digits of their SHA-256: a file written by hand and the same file saved have the same hash.
- `getRoot()` is an immutable `JsonObject` read again from the canonical bytes, so its lines, columns and paths are those of the file as it will be saved. No mutable tree is public: a document is changed by operations only.
- `over(resources)` gives resources that serve this document as edited, and every other file as the resources given do. They keep the content of the call: a later change needs another call.

### Operations

- The operations are those of JSON Patch (RFC 6902): `add`, `remove`, `replace`, `move`, `copy`, `test`, with paths that are JSON Pointers (RFC 6901). `~0` stands for `~` and `~1` for `/`; an array index is `0` or a number without a leading zero; `-` names the place after the last element, for an addition only.
- `add` sets a member, in place when it exists, at the end of its object when it does not; or inserts an element at its index or at the end. The parent must exist.
- `remove` and `replace` need an existing target. `move` removes the value at `from` and adds it at `path`; a move to its own path changes nothing; a `from` that is a proper prefix of `path` is refused.
- `copy` adds a copy; the copies of one group hold at most 16 MiB together, the largest document the reader takes.
- `test` compares the kind, the members whatever their order, the elements in order, the text, and the numbers by value: `1` equals `1.0`.
- Only `test` may use the root pointer `""`, and no operation changes, removes or moves the `format` member of the root.
- A number keeps its kind: an integer stays an integer, a real stays a real. The order of the other members never changes.
- An `OperationGroup` holds at least one operation, in order, and an optional label.
- An error is a `DefinitionException` whose source is the key, whose path is the JSON path of the pointer that failed, without line or column, and whose message names the operation by its index from `0`: `Operation 2 (replace): no member maxSped`. The other rules: `no element 5`, `not an array index: 01`, `the parent is not an object or an array`, `a value cannot move into itself`, `the value differs`, `only test may use the root pointer`, `the format member cannot change`, `the copies are larger than a document of 16777216 bytes`.

### Applying a group

- The operations apply in order to a copy of the content; the copy is written by the `JsonWriter`, read again, its header checked, then given to the check with resources that serve the new bytes under the key of the document. The document takes the new content only when all of this passes: a refused group, undo or redo changes nothing.
- `apply` returns the recorded group: the group with a `test` of the current value before each `replace`, `remove` and `move`, unless the tests just before it already test that pointer. The journal keeps it and redo applies it.
- The inverse is computed operation by operation, in reverse order. The undo of a removed member puts it back at its place, so an undo gives the same canonical bytes.
- A group that changes nothing changes neither undo nor redo; its revision still grows.
- `undo()` and `redo()` apply as any group and return the group applied. A new group empties the redo stack. Without anything to undo or redo, an `IllegalStateException`: `Nothing to undo`, `Nothing to redo`.
- `apply(group, true)` joins the group to the last step when that step was applied just before, without an undo or a redo in between, and both replace exactly the same pointers. The step keeps the first inverse, and the tests of the first group with the values of the last.
- The undo stack holds 256 steps (`DEFAULT_HISTORY_LIMIT`), settable with `setHistoryLimit` from `1`; the oldest is dropped, never from the journal.

### Journal

- `Journal.apply`, `undo` and `redo` call the document and add one `JournalGroup`: the key, and the revision and hash read before the call. A refused group adds nothing.
- `replay(documents)` replays the groups in order on the documents their key names. On the same hash, a group applies as any other. On another hash, it applies only when it holds a `test` and all its tests pass, else it is skipped.
- Each group gives an entry: its index, document, revision, status (`APPLIED`, `SKIPPED`, `REFUSED`) and reason, with the exception of a refusal. The reasons: `the base differs and the group has no test`, `the base differs and a test failed at <pointer>`, `no document opened for the key`, or the message of the refusal. The replay goes on with the next group.
- A rule broken by an operation that is not a `test` is a refusal, not a skip. The revision is reported, never compared.
- `replay(document, group)` replays one group made elsewhere, and keeps it in this journal when it applies.
- A replay changes documents only: writing the files is the caller's.

### Saving and the round trip

- `toBytes()` gives the canonical bytes: members in their order, two spaces, one member or element per line, a final line feed. A field present stays present: only `remove` and `move` take one away.
- The first save of a file written by hand takes this layout; the values do not change, and every later save changes only the lines of the changed values.
- A file round trips (`REQ-EDIT-003`) when the saved bytes hold the same tree, in order, kind and value, a real compared by its bits; the engine reader reads them; and saving them again gives the same bytes and hash.
- `EditorRegistry.getEditFormat(format)` of `editor` gives the edit format of a registered format, `null` for another; with a folder, the readers that look at neighbouring files use it.

### Field of an inspector

- `FieldPath` is the rule of one field for both inspectors, so the same gesture gives the same operations (ADR-0360): the place of a value from the object of the file or of a trait, down through members, items of a range or a list, elements, map entries and the forms of a union.
- `read` gives the value written, a range written as one number giving it for both items. `write` gives a `replace` when the value is written, else an `add` at the first level not written, the other items at their defaults; a range written as one number becomes the array of its two items, and a list of fixed count written too short is replaced whole; an item without a default takes the new value. `change` gives the group of that one operation, labeled by the name of the field.
- `round(value, step)` rounds a real half up to the decimals of its step.
- `JsonValues.same` compares two values with the kind of their numbers, whatever the order of the members.
- `edit.level.LevelEdits` gives the groups of the gestures on a level document: [`level-format.md`](level-format.md).

### Command `apply`

```text
editor apply <journal> <folder>...
```

- The key of a file is its path below the nearest folder that ends with a resource root of the registry, else below the folder given.
- Each document is opened with the edit format of its format, over the resources of its root; the groups are replayed; a file is written only when one of its groups applied, whole, to a temporary file of its folder, with the permissions of the old one, that then takes its place.
- The files searched are the `*.json` and the `*.autotile` below the folders, but the folders `target`, `node_modules` and those whose name starts with `.`.
- A key found in no file or in two different files (the reason names them), a format without an edit format and a file that is not valid refuse the groups of that document. One file reached twice counts once.
- Output: one line per group not applied, `<journal>:group <index>: <skipped|refused> (document <key>, <reason>)`, then `Applied <a> of <n> groups to <f> files.`
- Exit codes: `0` when every group applied; `1` when one was skipped or refused, the other files still written; `2` for the usage, a journal that cannot be read or is not valid, a missing folder, a file that cannot be read or written; `2` prevails over `1`.

## API

Module `edit`; signatures: [`lionengine-edit.txt`](../agent-pack/api/lionengine-edit.txt).

| Type | Role | Example |
|---|---|---|
| `EditDocument`, `EditFormat`, `DocumentCheck` | document, format and check | `EditDocumentExample` |
| `Operation`, `OperationGroup`, `JsonPointer`, `JsonValues` | changes and paths | `EditDocumentExample` |
| `Journal`, `JournalGroup`, `ReplayResult` | record and replay | `EditDocumentExample` |
| `FieldPath` | field of an inspector | |
| `level.LevelEdits` | gestures on a level | `LevelEditExample` |

## Files and formats

`lionengine.journal`, version 1, read and written by `Journal`, its schema given by `Journal.getSchema()`:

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

- `document` is the resource key, `revision` and `base` those of the document before the group, `label` an optional text for a history list, `operations` the recorded group, at least one. `groups` may be empty.
- `value` is any JSON value. A member of RFC 6902 that the operation does not use is ignored; any other member is refused at its place. A `from` that is not a text is refused in every operation. `comment` is allowed at the root, in a group and in an operation.

## Lifecycle and threads

- A document holds no stream, file or native resource and needs no closing. One thread uses it at a time, that of its front-end; its root is immutable and any thread may read it.
- A journal is a value, used on one thread.
- Applying a group writes and reads the whole document: it is for a gesture, never for a frame.
- `edit` depends on `core`, `resources` and `level` only: no object model, no rendering, no user interface, no third-party library. No engine module depends on it, but `edit-live`, `edit-session` and the editor modules.

## Platforms

`edit` is shared code, for Android too: `java.util`, `MessageDigest` with `SHA-256` and the JSON types of `core`. The command `apply` is desktop only.

## Editor impact

This is the change model of the editor. It adds no parameter to a schema; it reads the schemas of every format and runs the engine readers as its checks.

## Tests

- `JsonPointerTest`, `OperationTest`, `EditDocumentTest`, `CopyLimitTest`, `JsonValuesTest`: the pointers, each operation and each error of RFC 6902 with the examples of its appendix A, the subset, revision and hash.
- `EditDocumentCheckTest`, `UndoRedoTest`: refusals that change nothing, the new bytes served first, inverses, joining and the limit.
- `JournalTest`, `JournalSchemaContractTest`: the file, the replay on the same and on a changed base.
- `FieldPathTest`; `LevelEditsTest`, `LevelObjectEditsTest`, `LevelPlaceEditsTest`.
- `RoundTripTest` of `editor` and `ShowcaseRoundTripTest` of `showcase-editor`: every data file of a registered format of `examples` and `showcase`, the repository files only read.
- `ApplyCommandTest` of `editor`; `BombEditorTest` of `examples`, through a launcher that adds the traits of a game.
- On an Android device or emulator, through the in-game editor: `ShowcaseActivityTest.testFoxHopEditor` and `PlayerDeviceTest`.

## Not done

- A journal is not compared by revision nor merged by content: a group whose tests fail is skipped.
- The files of other tools (Tiled, LDtk, Aseprite) and the provenance files are not opened as documents.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 430
-->
