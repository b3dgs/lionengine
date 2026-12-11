# ADR-0344 — Edit formats and their checks, the recorded group, the inverse, undo and redo

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: project owner, 2026-12-11 (owner decision of that day: every PROPOSED choice is validated), on the names and details proposed by edit-documents batch 2 for what [ADR-0332](0332-edit-documents-operations-and-journal.md) and the page [`../features/edit-documents.md`](../features/edit-documents.md) leave to it
- Related requirements: `REQ-EDIT-007`, `REQ-EDIT-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0332](0332-edit-documents-operations-and-journal.md) decisions 3 and 4 accept that a group is checked before it applies, a refused group changing nothing and naming the field and the rule, and that each document keeps the inverse of each applied group. [ADR-0341](0341-command-line-of-the-editor-schema-export-and-validate.md) decision 3 makes the engine's own reader of a format its check. The page [`../features/edit-documents.md`](../features/edit-documents.md) gives the order of an application, the recorded group, the inverse, the stacks, the merging and the history limit, marked PROPOSED and accepted by the owner on 2026-12-11. Batch 1 ([ADR-0343](0343-edit-module-json-pointers-operations-and-the-edit-document.md)) opened a document without a check. This ADR records the names of batch 2 and the details the page did not state.

## Decision

1. **`EditFormat` and `DocumentCheck`.** the record `EditFormat(String name, Schema schema, DocumentCheck check)` (a record, as Sonar asks of a class of final components only): `name()`, `schema()` (`null` when the format has none, as `lionengine.strings`), `hasSchema()`, `check()`; a `null` name or check is an `IllegalArgumentException`. `DocumentCheck` is a functional interface, `void check(JsonValue root, Resources resources, ResourceKey key)`, which lets the `DefinitionException` of the engine reader out (a `ResourceException` of a file the reader needs goes out too, and refuses the group the same way). A reader of a root reads `root` (`ObjectDefinition.read(root, registry)`), a reader through the resources reads `key` (`ParticleLoader.load(resources, key)`).
2. **Opening.** `EditDocument.open(byte[] bytes, ResourceKey key, EditFormat format, Resources resources)` replaces the batch 1 signature (no compatibility kept). The bytes are read, the header checked, then the check runs on the bytes as given, served under the key, so that its error is located in the file as given; then the document takes the canonical form. `getFormat()` stays the format name; `getSchema()` gives the schema of the edit format.
3. **The resources of a check.** `Resources` is not a provider, so the document places first a `StreamProvider` of `resources` that serves the bytes to check under its key, then the resources of the game wrapped as a read-only provider (`has` is `exists`, `open` is `open`, never writable): a check cannot write, the `Resources` it is given having no writable provider. They are built once per document; the bytes to check are registered before each check.
4. **Order of an application.** The operations apply in order to a copy of the tree; the copy is written by the `JsonWriter`, read again by the `JsonReader`, its header checked, then the check runs on the new canonical bytes and their root. Only then does the document take the new tree, bytes, root, version and hash, its revision grow by one and its stacks change. A refusal at any step (an operation, the writer, the header, the check, a resource the check needs) changes nothing.
5. **Recorded group.** A `test` of the current value is inserted before each `replace`, `remove` and `move` (of the value at its `from`, a `move` to its own path included), unless the tests that directly precede the operation, since the last operation that is not a test, already test that pointer: an earlier test followed by another change does not count, so a recorded group stays safe to replay on a changed base. The value is copied when it is recorded. A recorded group recorded again gives itself. `apply` returns the recorded group, a new group with the label of the group given.
6. **Inverse.** Computed operation by operation as the group applies, the operations taken in reverse order, their values copied: `add` of a new member gives `remove`; `add` of an element gives `remove` at the index where it was inserted (`-` becomes that index); `add` over a member gives `replace` with the old value; `remove` and `replace` give `add` and `replace` of the old value; `move` gives `move` back from the place it was put to the place it was taken from (an index where it was inserted, and the index it was taken from), or, when it overwrote a member, `replace` of the old value then `add` of the moved value at `from`; `copy` gives what its `add` gives; `test` gives nothing. RFC 6902 appends a member added to an object, so the inverse of the removal of a member (by `remove` or `move`) also removes and adds again each member that followed it, in order, which gives the member order back: undoing a group gives the same canonical bytes.
7. **Stacks.** A step is a recorded group with its inverse. A group whose inverse is empty (only tests, or a move to its own path) changes nothing: it leaves both stacks unchanged, the redo stack included. `canUndo()`, `undo()`, `canRedo()`, `redo()`: undo applies the inverse of the last step through the same path as any group and moves the step to the redo stack; redo applies its recorded group again and moves it back with the inverse computed again; both return the group they applied, as recorded, which is the group a journal keeps (batch 3); with nothing to undo or redo they throw `IllegalStateException`; a refused undo or redo changes neither the stacks nor the document.
8. **Merging.** `apply(OperationGroup, boolean merge)`: with `merge`, the group joins the last step when that step was pushed by a group applied right before (no undo or redo in between), and both groups do nothing but `replace` and `test` and replace the same set of pointers. The step then holds both recorded groups, one after the other, under the label of the first, which redo applies again, and the inverse of the first.
9. **History limit.** `DEFAULT_HISTORY_LIMIT` is `256`; `setHistoryLimit(int)` from `1` (an `IllegalArgumentException` below) drops the oldest steps of the undo stack at once; `getHistoryLimit()`. The redo stack holds only steps undone and has no limit of its own.
10. **Tests and example.** `edit` depends on `core` and `resources` only, even in test scope (`scripts/check-modules.py`), so its `EditDocumentCheckTest` checks with a reader written on a `Schema` parameter of `core`, as an engine reader reads; the engine's particle reader checks `EditDocumentExample` in `examples` (`PARTICLES`, `open(byte[])`, `negativeDrag()`, one undo), and its test shows the refusal of a drag below zero with its field and parameter.

## Options considered

### A: inverses as standard operations, computed as a group applies (chosen)

The inverse is a group like any other: undo goes through the checks, and the journal of batch 3 keeps it as a group of its own, replayable on another copy. Cost: the removal of a member early in a large object gives an inverse that adds the following members again.

### B: a copy of the tree kept per step

Simpler to undo, but an undo would not be a group of operations: the journal could not keep it, nor replay it on another copy of the file. Refused.

### C: an operation that inserts a member at a place

Would restore the member order in one operation, but it is not JSON Patch: a journal would no longer be a list of standard patches. Refused.

## Consequences

- **Positive consequences:**
  - one check for every front-end: the engine reader of the format, the editor never re-implementing a rule;
  - undo and redo are groups like the others, checked, counted in the revision and ready for the journal.
- **Costs / constraints:**
  - the opening signature of `EditDocument` changed; its only callers are the example and the tests;
  - a group copies the values it changes and the members that follow a removed member.
- **Impact on modules and APIs:** new public types `EditFormat`, `DocumentCheck`; `EditDocument.open` changed, `getSchema`, `apply(OperationGroup, boolean)`, `canUndo`, `undo`, `canRedo`, `redo`, `getHistoryLimit`, `setHistoryLimit` and `DEFAULT_HISTORY_LIMIT` added; `apply` now returns the recorded group.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `EditDocumentCheckTest`, `UndoRedoTest`, `EditDocumentTest` and `EditDocumentExampleTest`;
  - no new Android API: `java.util` collections, `java.io.ByteArrayInputStream` and the `StreamProvider` of `resources`.

## Validation

Proposed on 2026-12-11 by edit-documents batch 2; the rules it applies are those of the accepted [ADR-0332](0332-edit-documents-operations-and-journal.md) and [ADR-0341](0341-command-line-of-the-editor-schema-export-and-validate.md) and of the choices of the page. Accepted by the owner on 2026-12-11 (owner decision of that day: every PROPOSED choice is validated).
