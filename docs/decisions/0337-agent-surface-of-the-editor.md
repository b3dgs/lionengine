# ADR-0337 — Command line and agent server of the editor

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: agent, on the owner's wish of 2026-12-08 to use agents for the editor; reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-DEF-002`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Agents build this engine and its games. Two things are needed:
- **For an agent building the editor:** a way to check the editor's behavior without clicking in a window.
- **For an agent building a game:** a way to read and change levels and definitions with the same checks as a person, and to see the result.

The engine is deterministic, runs headless and captures frames.

## Decision

1. **Command line (agent).** The `editor` module runs without a window:
   - `validate`: every definition file and level of a project against its schemas, with file, line and field;
   - `schema`: the JSON Schemas of [ADR-0331](0331-parameter-schemas-of-definition-factories.md);
   - `import`: a Tiled or LDtk level to the engine format, [ADR-0333](0333-engine-native-level-format.md);
   - `apply`: an operation journal applied to a project, [ADR-0332](0332-edit-documents-operations-and-journal.md);
   - `render`: a PNG of a level or a definition, drawn by the engine through its frame capture.

   The CI runs `validate` on `examples` and `showcase`.
2. **Agent server (agent).** The `editor` module serves the Model Context Protocol over its standard input and output:
   - **tools:** the operations, the queries (documents, schemas, selection, objects of a level), validation and a frame of a view;
   - **same rules as a person:** changes made through it go through the same validation, undo history and journal as a person's, and are reviewed as a file diff.

   It is written on the `JsonReader` and `JsonWriter` of `core`. A protocol library is added only if a batch records it in [`../dependencies.md`](../dependencies.md).
3. **Playtest bots (later, agent).** With a fixed step and seeded randomness, an agent can run a level headless with an input script, for example to check that a gap is within reach of the jump. The format of the scripts and what a bot reports are left to a later ADR.

## Options considered

### A: command line and agent server in `editor` (chosen)

Agents use the same model as the interface; the CI checks the data of the repository. Cost: a protocol to keep in step with the operations.

### B: agents edit JSON files directly

Works today. Rejected as the only way: no checks against schemas before the game loads the file, no view of the result.

## Consequences

- **Positive consequences:**
  - agents check their changes and see them;
  - the editor's behavior can be tested headless;
  - the CI validates every data file of the repository.
- **Costs / constraints:** a protocol surface to keep in step with the operations.
- **Impact on modules and APIs:** in `editor` only.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - tests of each command and of the server over a fake standard input and output;
  - `docs/agent-workflow.md` gains how an agent uses them;
  - desktop only.

## Validation

Accepted by the owner on 2026-12-10 (answers 2ok 3ok 7ok 8ok 9ok to the packet of PR #1317, after the choices of 2026-12-08 and 2026-12-10).
