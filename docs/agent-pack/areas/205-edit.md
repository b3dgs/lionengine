# Edit

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Open a definition file for editing, change it by groups of JSON Patch operations and save it in its canonical form

- Module: `edit`
- Types: `EditDocument`, `EditFormat`, `DocumentCheck`, `OperationGroup`, `Operation`, `JsonPointer`
- Example: `EditDocumentExample`
- Since: 11.0.0

`EditDocument.open(bytes, key, editFormat, resources)` reads the file and checks it with its `EditFormat` (a name, a schema or none, a `DocumentCheck`: the engine reader of the format, such as `(root, resources, key) -> new ParticleLoader(resources).load(key)`; `EditorRegistry.getEditFormat` gives that of a registered format). `apply(group)` applies operations of RFC 6902 with JSON Pointer paths, then the check; a refused group changes nothing and its `DefinitionException` names the operation, the rule and the path. `undo()`, `redo()`; `apply(group, true)` merges the groups of a slider into one undo step; `setHistoryLimit(int)` (256). `document.over(resources)` gives resources that serve the file as edited. `toBytes()` gives the canonical bytes, `getHash()` their SHA-256. The journal is the next row. Rules: `features/edit-documents.md`

## Record the changes made to edit documents in a journal, write and read it as a file, and replay it on other copies of the documents

- Module: `edit`
- Types: `Journal`, `JournalGroup`, `ReplayResult`
- Example: `EditDocumentExample`
- Since: 11.0.0

`Journal.apply(document, group)`, `undo(document)` and `redo(document)` do what the document does and record each group applied. `toBytes()` and `Journal.read(bytes, source)` write and read a `lionengine.journal` file. `replay(documents)` replays it on other copies: a group is applied when its document is still the one it was made on, or when it has a `test` and all its tests pass; otherwise it is skipped, and a refused one does not stop the replay. The `ReplayResult` holds one entry per group with its reason. `replay(document, group)` does it for one group made elsewhere. It changes the documents only: writing them back is the caller's. Rules: `features/edit-documents.md`

## Read the value of a field of a document at its place in a schema (a member, a member of a group, an item of a range or a list, a member of an element of a list of groups, an entry of a map, a form of a union) and get the operation group of a change of it, the same rule as the inspectors of the editors

- Module: `edit`, `core`
- Types: `FieldPath`, `JsonValue`, `JsonValues`, `JsonPointer`
- Example: `LiveEditExample`
- Since: 11.0.0

`new FieldPath(prefix, parameter)`, then `member(parameter)`, `item(index)`, `entry(key)`, `form(index)` and `element(index)` down the levels; `getName()` (`speed.min`), `getPointer()`, `getDefault()`. `read(parent)` gives the value written, `null` when not; `change(parent, value)`, with a `JsonValue` (`JsonValue.of(0.5)`...), gives one operation: a `replace` when written, otherwise the `add` of the first level not written. `FieldPath.round(value, step)` rounds to the decimals of a step; `JsonValues.same(a, b)` compares by content; `JsonPointer.child(name)` builds a pointer, `find(root)` follows it
