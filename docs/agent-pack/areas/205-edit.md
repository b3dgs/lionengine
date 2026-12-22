# Edit

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Open a definition file for editing, change it by groups of JSON Patch operations and save it in its canonical form

- Module: `edit`
- Types: `EditDocument`, `EditFormat`, `DocumentCheck`, `OperationGroup`, `Operation`, `JsonPointer`
- Example: `EditDocumentExample`
- Since: 11.0.0

`EditDocument.open(bytes, key, editFormat, resources)` reads the file with the strict reader (a root object, its `format` the one given, an integer `version`) and runs the check of its `EditFormat` (name, schema or none, `DocumentCheck`: the engine reader of the format, such as `(root, resources, key) -> new ParticleLoader(resources).load(key)`); `document.over(resources)` gives read-only resources that serve the file as edited, for the loaders of the game; `apply(group)` applies the operations of RFC 6902 (`add`, `remove`, `replace`, `move`, `copy`, `test`) in order to a copy, with JSON Pointer paths (RFC 6901) and the subset (only `test` on the root pointer, the `format` member never changed): then runs the check over resources that serve the new bytes under the key before the game's; a refused group (its `copy` operations over 16 MiB together included) changes nothing and its `DefinitionException` names the operation by its index, the rule and the JSON path (`Operation 2 (replace): no member maxSped`), or the field and parameter the engine reader names; each group applied grows the revision by one; `apply` returns the group as recorded (a `test` of the current value before each `replace`, `remove` and `move`); `undo()` applies the inverse of the last group and `redo()` its recorded group again, each checked and returning the group applied; `apply(group, true)` merges slider groups that replace the same pointers into one undo step, the first tests with the last values; the undo stack keeps `DEFAULT_HISTORY_LIMIT` (256) groups, `setHistoryLimit(int)`; `toBytes()` gives the canonical bytes the `JsonWriter` of `core` writes (the members in order, numbers of the same kind) and `getHash()` their SHA-256 (`sha-256:` and 64 hexadecimal digits), equal for a file written by hand and the same file saved; `Operation.read` and `write` give an operation as its JSON object; the editor registry gives the `EditFormat` of each registered format (`EditorRegistry.getEditFormat`), and every data file of `examples` and `showcase` of a registered format round trips: opened, saved, its saved tree equal to its own, the engine reader reading the saved bytes, saving again giving the same bytes and hash (edit-documents batch 4); the journal is the next row (`features/edit-documents.md`) (ADR-0343, ADR-0344)

## Record the changes made to edit documents in a journal, write and read it as a file, and replay it on other copies of the documents

- Module: `edit`
- Types: `Journal`, `JournalGroup`, `ReplayResult`
- Example: `EditDocumentExample`
- Since: 11.0.0

`Journal.apply(document, group)`, `undo(document)` and `redo(document)` do what the document does and add one `JournalGroup` per applied group, with the key of the document and the revision and hash it had before and the group as recorded (a refused group adds nothing); `toBytes()` and `Journal.read(bytes, source)` write and read the file `lionengine.journal` (version 1: `groups`, each with `document`, `revision`, `base`, an optional `label` and its `operations`; `Journal.getSchema()` is its closed schema, the `value` of an operation a free JSON value of any kind (ADR-0346), `comment` is allowed, an unknown member is refused with its place); `replay(documents)` replays the groups in order on the documents their key names and returns a `ReplayResult` with one entry per group, its index, document, revision and reason: a group whose `base` is the hash of its document is applied; one whose base differs is applied only if it has a `test` and all its tests pass, otherwise it is skipped (`the base differs and a test failed at /drag`, `the base differs and the group has no test`); a group the check or a rule refuses, or whose document is not given, is refused with the reason, its exception kept in `refusal()`, and the replay goes on; `replay(document, group)` does it for one group made elsewhere and keeps it in the journal when applied; it changes the documents only, writing them back is the caller's (ADR-0345) `new ReplayResult(entries)` builds a result for a front-end that replays groups one at a time with a check of its own (the patches of a player, ADR-0410)

## Read the value of a field of a document at its place in a schema (a member, a member of a group, an item of a range or a list, a member of an element of a list of groups, an entry of a map, a form of a union) and get the operation group of a change of it, the same rule as the inspectors of the editors

- Module: `edit`, `core`
- Types: `FieldPath`, `JsonValue`, `JsonValues`, `JsonPointer`
- Example: `LiveEditExample`
- Since: 11.0.0

`new FieldPath(prefix, parameter)`, then `member(parameter)`, `item(index)`, `entry(key)`, `form(index)` and `element(index)` down the levels; `getName()` (`speed.min`, `factor.y`), `getPointer()`, `getDefault()`; `read(parent)` the value written, `null` when not; `change(parent, value)` with a `JsonValue` of any kind (`JsonValue.of(4L)`, `of(0.5)`, `of(true)`, `of("text")`; `JsonValues.same(a, b)` compares by content), one operation labeled by the name: a `replace` of the pointer when written, otherwise the `add` of the first level not written; `FieldPath.round(value, step)` rounds a real to the decimals of a step; `JsonPointer.child(name)` and `child(index)` build a pointer, `find(root)` follows it (`null` when absent) (ADR-0360, ADR-0468, ADR-0471). `LiveEditExample` uses it through the in-game inspector, whose stepper change of `maxSpeed` is a `FieldPath` group; the test of the rule is `FieldPathTest` of `edit`.
