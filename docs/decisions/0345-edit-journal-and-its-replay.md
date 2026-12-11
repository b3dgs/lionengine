# ADR-0345 — The journal of the edit documents, its file `lionengine.journal` and its replay

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: project owner, 2026-12-11 (owner decision of that day: every PROPOSED choice is validated), on the names and details proposed by edit-documents batch 3 for what [ADR-0332](0332-edit-documents-operations-and-journal.md) decision 5 and the page [`../features/edit-documents.md`](../features/edit-documents.md) leave to it
- Related requirements: `REQ-EDIT-007`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0332](0332-edit-documents-operations-and-journal.md) decision 5 accepts a journal: a list of groups, each with the key of its document and the revision and content hash it applies to, written as JSON, and replayed with the rule that a group whose base differs from the document is applied only if its `test` operations pass, otherwise skipped and reported. [ADR-0335](0335-in-game-editor-for-developers-and-players.md) decision 5 gives it to the player patches of phase E7, [ADR-0337](0337-agent-surface-of-the-editor.md) decision 1 to the command `apply` (batch 5). The page [`../features/edit-documents.md`](../features/edit-documents.md) gives the file format and the replay rules, marked PROPOSED and accepted by the owner on 2026-12-11. Batch 2 ([ADR-0344](0344-edit-formats-checks-recorded-groups-undo-and-redo.md)) made `apply`, `undo` and `redo` return the group as recorded. This ADR records the names of batch 3 and the details the page did not state.

## Decision

1. **Types.** `Journal` (public, final): the list of groups, its file and its replay; `JournalGroup` (public, final, immutable): the key of the document (the text of `ResourceKey.path()`), the revision, the base hash and the recorded `OperationGroup` (its label travels in the group); `ReplayResult` (public, final, immutable) with its record `ReplayResult.Entry(index, document, revision, status, reason)` and its enumeration `ReplayResult.Status` (`APPLIED`, `SKIPPED`, `REFUSED`). `JournalSchema` and `JournalFile` are package-private, as `ParticleSchema` and `ParticleDefinitionFile`. `JournalGroup` has no value equality (an `OperationGroup` has none); the tests compare the fields and the written operations.
2. **Recording.** `Journal.apply(document, group)`, `apply(document, group, merge)`, `undo(document)` and `redo(document)` read the key, the revision and the hash of the document, call the same method of the document, add one `JournalGroup` with what they read and the group the document returned, and return it. A call the document refuses adds nothing and lets its exception out. A front-end that applies groups on its own reads the three values before its call and uses `add(JournalGroup)`. A merged group enters the journal as any other: merging concerns the undo steps only.
3. **File.** `lionengine.journal`, version 1, as the page shows it, written by `toBytes()` and `write(JsonWriter)` with the `JsonWriter` of `core` (`label` only when the group has one), read by `Journal.read(byte[], String source)` and `Journal.read(JsonValue)`. `Journal.getSchema()` gives the schema of its root; it is closed: the format, the version, the groups, each with `document` (a resource key, not empty), `revision` (an integer from `0`), `base` (a text, not empty), an optional `label` and `operations` (at least one). A member the schema does not declare is the error `Unknown field` of every engine format, at the member; `comment` is allowed at the root, in a group and in an operation, and is not kept. An empty list of groups is a valid journal. The members an operation does not use are ignored, as `Operation.read` does (RFC 6902 appendix A.11), but an operation member that is not `op`, `path`, `from`, `value` or `comment` is refused.
4. **What the schema cannot declare.** The `value` of an operation is any JSON value; no parameter of `core` declares an object of free members, an array of any values or `null`. The schema declares the `value` as a union of its number, boolean and text forms, and the reader reads the operations of a group as an array and each operation with `Operation.read`, checking the names of its members itself; the schema of the operations therefore describes the scalar forms only, and the JSON Schema that `schema` will write for the journal (batch 5) refuses a `value` that is an object or an array until the engine declares such a parameter. This is an engine change request, not a workaround in the editor: a parameter type for a free JSON value in `core`, which `lionengine.journal` would then declare, and the in-game editor and the agent server would use to show it.
5. **Replay.** `Journal.replay(Collection<EditDocument>)`: the documents are matched with the groups by key (two documents of one key, or a `null` document, are an `IllegalArgumentException`); the groups are replayed in order, each reported by an entry whatever became of the one before. A group whose `document` no given document has is `REFUSED` (`no document opened for the key`). A group whose `base` equals the hash of its document is applied with `EditDocument.apply`, as any group. A group whose `base` differs is `SKIPPED` when it has no `test` (`the base differs and the group has no test`) or when a `test` fails (`the base differs and a test failed at <pointer>`, the pointer of the first test that fails); otherwise it is applied. A group that breaks a rule of an operation other than a `test`, or that the check of the format refuses, on either base, is `REFUSED` with the message of the `DefinitionException` or `ResourceException`, located in the file as that exception is. A skipped or refused group changes nothing. The revision of a group is reported in its entry and never compared.
6. **Which tests count.** The tests of a group are evaluated in order on a copy of the document with the operations before them applied, as `apply` would: a test after a `replace` of the same pointer sees the new value. `EditDocument` gets a package-private method `findFailedTest(OperationGroup)` that applies the operations to a copy of its tree and gives the index of the operation that broke a rule when it is a `test`, `-1` otherwise; the group is then applied for real, so its own refusal is the one reported. A `test` of a member that does not exist fails, as RFC 6902 states.
7. **Documents only.** The replay changes the documents it is given, their revisions and their undo stacks as any applied group does, and never the journal or a file; writing the documents back is the caller's (the command `apply` of batch 5, the player patches of phase E7). `ReplayResult` gives `getEntries()`, `getApplied()`, `getSkipped()`, `getRefused()` and `isComplete()`; the exit code and the output lines of `apply` are batch 5's.
8. **Tests and example.** `JournalTest` (recording, the file written then read, the invalid files, the replay on the same base, on a changed base with passing and failing tests, without test, refused by the check or by a rule, without document), `JournalSchemaContractTest` (the `SchemaContract` suite of the `core` test JAR, bound to the journal schema, so `edit` gets the `core` test JAR in test scope; still `core` and `resources` only), and the example `EditDocumentExample` (`record`, `replay`), whose test replays the gesture on the same file, on a file whose drag changed and on a file whose other member changed.

## Options considered

### A: one group per applied group, recorded by wrappers of the document calls (chosen)

The journal reads the three values before the call, so a front-end cannot read them after (when they have changed) and cannot forget an undo.

### B: the document keeps the journal

Would make every document hold a list that grows without bound and tie the journal of several documents to one of them. Refused: a journal spans the documents of a session, and the player profile keeps one journal per document or per level.

### C: skip every group of another base, test or not

Simpler, but the page and ADR-0332 decision 5 let a group with passing tests apply: that is what keeps a player's patch alive after a game update. Refused.

## Consequences

- **Positive consequences:**
  - one file format for the attachment of the desktop editor, the player patches, the agents and `apply`, read with the rules of the engine formats;
  - a replay that tells each group's fate and its reason, so a front-end or a command can show it.
- **Costs / constraints:**
  - the `value` of an operation is wider than its declaration (point 4): the JSON Schema of the journal is narrower than the reader until the engine change request is done;
  - a replay on a changed base applies the operations twice (a dry run for the tests, then the application), on a copy of the tree.
- **Impact on modules and APIs:** new public types `Journal`, `JournalGroup`, `ReplayResult` (with `Entry` and `Status`); `edit` gets the `core` test JAR in test scope; no other module changes.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `JournalTest`, `JournalSchemaContractTest`, `EditDocumentExampleTest`;
  - no new Android API: `java.util` collections and `java.nio.charset.StandardCharsets`.

## Validation

Proposed on 2026-12-11 by edit-documents batch 3; the rules it applies are those of the accepted [ADR-0332](0332-edit-documents-operations-and-journal.md) decision 5 and of the choices of the page. Accepted by the owner on 2026-12-11 (owner decision of that day: every PROPOSED choice is validated).
