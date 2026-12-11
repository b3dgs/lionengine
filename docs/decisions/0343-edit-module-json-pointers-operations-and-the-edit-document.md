# ADR-0343 — The module `edit`: JSON Pointers, operations, groups and the edit document

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: agent, for the names and the details that [ADR-0332](0332-edit-documents-operations-and-journal.md) and the page [`../features/edit-documents.md`](../features/edit-documents.md) leave to its batch 1, after the owner accepted the recommended options of phase E2 on 2026-12-11; to be reviewed by the owner in its pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-007`, `REQ-EDIT-001`, `REQ-EDIT-009`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0330](0330-engine-editor-scope-and-organization.md) decision 7 and [ADR-0332](0332-edit-documents-operations-and-journal.md) decisions 1, 2, 6 and 7 accept a shared module `edit` holding the edit documents and their JSON Patch operations, written by the project on the JSON reader and writer of `core`. The page [`../features/edit-documents.md`](../features/edit-documents.md) gives its rules and marks its choices PROPOSED; the owner accepted them on 2026-12-11. Its batch 1 declares the module and adds the pointers, the operations, the groups and the document without the check of a format (batch 2). This ADR records the final names of batch 1 and the details the page did not state.

## Decision

1. **Module.** `edit` (`lionengine-edit`, root package `com.b3dgs.lionengine.edit`) is declared by flow B of [`../change-process.md`](../change-process.md): shared code at the Java 21 level, optional, headless, main dependencies `core` and `resources` only, no third-party library. Its row is in the table of [`../architecture/modules.md`](../architecture/modules.md); the Android build takes it from the aggregator `pom.xml` like every module that does not set `jdk.version` (`android/settings.gradle.kts`), so the Android verification job lints it (`NewApi`) and dexes it with D8 and R8; no device test of its own yet. `examples` depends on it for `EditDocumentExample`; no engine module does. The root package `edit` is a string prefix of `editor`, the root of another module: harmless, the package rule running per module with its own base package ([ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md)).
2. **`JsonPointer`.** `parse(String)` (an `IllegalArgumentException` for `null`, a text not empty that does not start with `/`, or a `~` not followed by `0` or `1`), `ROOT`, `END` (`-`), `getText()`, `getTokens()` (decoded, unmodifiable), `isRoot()`, `getPath()`, `equals` and `hashCode` on the text. `getPath()` writes the JSON path of `core` (`$`, `.name`, `['name']`, `[index]`) and, without the document, takes a token of the index form (`0` or digits without leading zero) for an index; the errors of a document name the exact path, a token being an index where the value it applies to is an array and a member name where it is an object.
3. **`Operation`.** Immutable; `Kind` (`ADD`, `REMOVE`, `REPLACE`, `MOVE`, `COPY`, `TEST`, with `getName()`, the text of `op`); the member names `OP`, `PATH`, `FROM`, `VALUE`; `getKind()`, `getPath()`, `getFrom()` (`null` but for `move` and `copy`), `getValue()` (`null` but for `add`, `replace` and `test`). Factories `add`, `replace` and `test` with a `JsonValue`, a `long`, a `double`, a `boolean` or a `String`, each value written by a `JsonWriter` and read back so that it keeps its kind (`add("/a", 1.0)` writes `1.0`); `remove(path)`, `move(from, path)`, `copy(from, path)`. `read(JsonValue)` reads the JSON object of an operation with the errors of `Configuration` (located at the member, naming it) and ignores the members the operation does not use, as RFC 6902 section 4 requires (its appendix A.11); `write(JsonWriter)` writes `op`, `path`, then `from` or `value`.
4. **`OperationGroup`.** Immutable; `OperationGroup(List<Operation>)` and `OperationGroup(List<Operation>, String label)` (at least one operation, no `null`; the label `null` when none), `size()`, `get(int)`, `getOperations()`, `getLabel()`.
5. **`EditDocument`, batch 1.** `open(byte[] bytes, ResourceKey key, String format)`: the strict reader with the key as source; a root that is not an object, a `format` member missing or not the one given, or a `version` member missing or not an `int`, cannot be opened, located in the file as given. `getKey()`, `getFormat()`, `getVersion()`, `getRevision()`, `getHash()`, `getRoot()` (the `JsonObject` read from the canonical bytes), `toBytes()` (a copy), `apply(OperationGroup)` returning the group as recorded (the group itself until the recorded tests of batch 2). Batch 2 adds the edit format, its check and the resources to `open`, `getSchema()`, undo and redo; the opening signature then changes.
6. **Rules of an application.** The operations apply in order to a copy of the tree with the rules of RFC 6902 and the subset of the page; an error is a `DefinitionException` with the key as source, line and column `UNKNOWN`, the JSON path of the pointer that failed, and the message `Operation <index> (<op>): <rule>`, the index counted from `0` as the operations of a JSON group are; the rules are `no member <name>`, `no element <token>`, `not an array index: <token>`, `the parent is not an object or an array`, `a value cannot move into itself`, `the value differs`, `only test may use the root pointer` and `the format member cannot change`. A `move` whose `from` equals its `path` changes nothing (removing then adding a member would move it to the end of its object). The root pointer is refused as `from` too (but for `test`, which has none). The copy is then written by the `JsonWriter` (a refusal, such as a nesting deeper than its limit, is the error `Cannot write the document: <reason>`), read again by the `JsonReader`, and its header checked as at the opening, so a group that removes `version` or makes it a text is refused, located in the new canonical bytes. Only then does the document take the new tree, bytes, root, version and hash, and its revision grow by one.
7. **Equality of `test`.** Numbers by value whatever their kind: an integer equals a real number when the real number is integral, inside the `long` range and equal once converted (`9007199254740993` differs from `9007199254740992.0`); `0.0` equals `-0.0`; the rest as the page states.
8. **Canonical bytes and hash.** The canonical bytes are those the `JsonWriter` writes for the tree; the hash is `sha-256:` and the 64 lower-case hexadecimal digits of `MessageDigest` `SHA-256` (API 1), written with `Character.forDigit` (no `HexFormat`, forbidden on Android).

## Options considered

### A: a parsed pointer and a private tree written by the engine writer (chosen)

The rules of RFC 6902 and 6901 are written once over a tree of the module; the root a front-end reads is the immutable `JsonValue` of `core`, read again from the canonical bytes so that its lines are those of the saved file. Cost: each group writes and reads the whole document, bounded by the limits of the reader (16 MiB).

### B: operations on the `JsonValue` tree of `core`

Would need public mutators on the immutable values of `core`, which every engine reader relies on: refused.

### C: a third-party JSON Patch library

A new dependency for some hundred lines, with its own JSON model beside the one of `core`, and its Android compatibility to verify: refused by the page ("Dependencies").

## Consequences

- **Positive consequences:**
  - one implementation of the operations for the in-game editor, the desktop editor, the journal and the agents;
  - a file written by hand and the same file saved have the same hash, so a journal made on one replays on the other.
- **Costs / constraints:**
  - the opening signature of `EditDocument` changes in batch 2, when the edit format and its check come;
  - a group writes and reads the whole document: a gesture, never a frame path.
- **Impact on modules and APIs:** new module `edit` and its public types `JsonPointer`, `Operation`, `Operation.Kind`, `OperationGroup`, `EditDocument`; `examples` depends on it.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `JsonPointerTest`, `OperationTest`, `EditDocumentTest` (every example of RFC 6902 appendix A, the subset, the member order, the number kinds, the hash) and `EditDocumentExampleTest`;
  - shared code built by the Android verification job (lint `NewApi`, D8, R8); its APIs are in [`../android-compatibility.md`](../android-compatibility.md), "Pending checks of the accepted decisions".

## Validation

Proposed on 2026-12-11 by edit-documents batch 1; the module, its dependencies and the rules it applies are those of the accepted [ADR-0330](0330-engine-editor-scope-and-organization.md) and [ADR-0332](0332-edit-documents-operations-and-journal.md) and of the choices of the page the owner accepted on 2026-12-11. Accepted by the owner on 2026-12-11 (owner decision of that day: every PROPOSED choice is validated).
