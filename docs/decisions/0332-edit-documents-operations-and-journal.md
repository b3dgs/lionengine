# ADR-0332 — Edit documents, operations and the operation journal

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: agent, for the design, on the owner's request of 2026-12-08 (desktop editor, in-game editor, agents); reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-DEF-001`, `REQ-DEF-002`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The desktop editor, the in-game editor, a desktop editor attached to a running game, the players' changes and the agents all change the same files. Each needs undo and redo, a check of the values and a record of what changed. If each front-end changed the files its own way, they would disagree.

## Decision

1. **An edit document** is a definition file or a level (`core` JSON) opened for editing, with:
   - its resource key;
   - its format and version;
   - its schema ([ADR-0331](0331-parameter-schemas-of-definition-factories.md));
   - a revision number;
   - the hash of its content.
2. **Every change is an operation** on a document. The operations are those of JSON Patch (RFC 6902): `add`, `remove`, `replace`, `move`, `copy` and `test`. Their paths are JSON Pointers (RFC 6901).
   - An operation is itself JSON.
   - An editing gesture (moving ten objects) is one group of operations, undone as one.
   - Standard and documented formats were chosen so that agents and tools already know them.
3. **Validation.** A group is checked against the schema before it is applied. A refused group changes nothing and names the field and the rule.
4. **Undo and redo.** Each document keeps the inverse of each applied group.
5. **The journal.** A list of groups, each with the key of its document, the revision and the content hash it applies to, written as JSON. It is used for:
   - the attachment of the desktop editor to a running game ([ADR-0335](0335-in-game-editor-for-developers-and-players.md));
   - the players' changes kept in user storage ([ADR-0335](0335-in-game-editor-for-developers-and-players.md));
   - the agents ([ADR-0337](0337-agent-surface-of-the-editor.md)).

   A group whose base hash differs from the document is replayed only if its `test` operations pass; otherwise it is skipped and reported.
6. **Saving.** A saved document is written by the `JsonWriter` of `core` ([ADR-0190](0190-save-data-batch-1-json-writer.md)). Fields keep their order, and the indentation is stable, so that a change gives a small diff under version control. Whether a field equal to its default is written or left out follows the original file: a field present stays present.
7. **Module.** All of this is the shared module `edit` (`core`, `resources`), headless, with no object model and no rendering ([ADR-0330](0330-engine-editor-scope-and-organization.md)).

## Options considered

### A: JSON Patch operations over the JSON documents (chosen)

One model for every format, every front-end and the agents; standard; serializable. Cost: a typed change (move an object) is expressed as paths, wrapped by helpers per format.

### B: typed commands per format (`MoveEntity`, `SetEmitterRate`)

Readable, but one class per change and per format, a serialization of its own, and nothing for agents to reuse.

### C: snapshots of the whole document for undo, no operations

Simple, but nothing to send to a running game or to keep as a player's change, and large for levels.

## Consequences

- **Positive consequences:**
  - one change model for every front-end;
  - undo, live sync, player patches and agent actions on the same mechanism;
  - diff-friendly files.
- **Costs / constraints:**
  - a JSON Patch and JSON Pointer implementation in `edit`, written by the project (no new dependency);
  - helpers per format for readable changes.
- **Impact on modules and APIs:** new module `edit`.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - unit tests of every operation, of undo and redo, of validation and of the journal replay with a changed base;
  - the round trip of every data file of `examples` and `showcase`;
  - shared code at the Java 21 level.

## Validation

Accepted by the owner on 2026-12-10 (answers 2ok 3ok 7ok 8ok 9ok to the packet of PR #1317, after the choices of 2026-12-08 and 2026-12-10).
