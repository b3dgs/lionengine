# ADR-0341 — Command line of the editor: the schema export, `validate` and the editor registry

- Status: PROPOSED
- Date: 2026-12-10
- Decision makers: agent, for the points [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 5, [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md) decision 5 and [ADR-0337](0337-agent-surface-of-the-editor.md) decision 1 leave to the first batch of `editor`; to be reviewed by the owner in its pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-010`, `REQ-EDIT-001`, `REQ-EDIT-002`, `REQ-DEF-002`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0337](0337-agent-surface-of-the-editor.md) decision 1 gives the `editor` module a command line whose `validate` checks every definition file of a project against its schemas, with file, line and field, and whose `schema` writes the JSON Schemas of [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 5; the CI runs `validate` on `examples` and `showcase`. [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md) decision 5 extends the editor by `EditorExtension`s registered by a launcher. Left open: how `validate` finds the schema of a file, the outputs and exit codes, the mapping of each parameter type to JSON Schema, and what the extension point holds. The schemas of the engine formats exist since phase E1 but are private to their readers; only the trait factories give theirs publicly (`TraitFactory.getSchema()`, `TraitFactoryRegistry.getSchema(id)`).

## Decision

1. **Module.** `editor` is declared by the first batch of [`../features/editor-command-line.md`](../features/editor-command-line.md): desktop only, Java 25, headless, root package `com.b3dgs.lionengine.editor`, main dependencies the engine modules it uses (batch 1: `core`, `resources`, `resources-file`, `ecs`, `traits`, `dynamics`, `graphics`, `inventory`, `inventory-ui`), listed in its row of [`../architecture/modules.md`](../architecture/modules.md) so that `scripts/check-modules.py` checks them.
2. **Registry.** `EditorRegistry` holds the formats, each with a `FormatReader` and, when the format publishes it, its `Schema`, and an empty `World` with a `TraitFactoryRegistry` in which the extensions register trait factories with the code of the game. `EngineExtension` registers the standard trait ids and the engine formats whose reader needs only the file; `EditorLauncher.launch(args, out, err, extensions...)` fills a registry in order and runs a command; `EditorLauncher.main` is the default launcher with `EngineExtension`.
3. **`validate` runs the engine readers.** The format of a file is the text of the `format` member of its root object. A file of a registered format is read by the engine's own reader of that format, which reads through its schema and makes the checks its code keeps; its `DefinitionException` is the report. A file that is not JSON is an error; any other file is skipped and counted by format. Folders are walked for `*.json`, leaving out `target`, `node_modules` and hidden folders.
4. **Outputs and exit codes.** One line per invalid file, `file:line:column: message (path P, id I, parameter N)`, then a summary line, on the standard output; the usage and the input and output errors on the standard error. Exit code `0` success, `1` an invalid data file, `2` a usage, input or output error.
5. **`schema`.** One JSON Schema per format that publishes its schema (`<format>.schema.json`) and per trait id whose factory declares one (`traits/<namespace>.<name>.schema.json`), written by the `JsonWriter` of `core`.
6. **Mapping.** Draft 2020-12 keywords for every type and constraint JSON Schema can state (the table of the feature page); the others as annotations of the prefix `x-lionengine-` (type, unit, step, flags, label key, not below, same count); every object closed (`additionalProperties: false`) but for `comment`; a group of alternatives as an entry of `allOf`; registered objects through `$defs`.
7. **Engine change request.** The engine format readers publish the schema of their root (proposed `public static Schema getSchema()`), in batch 2 of the feature page, so that `schema` writes one file per engine format. Until then the engine formats are registered without schema.

## Options considered

### A: `validate` runs the engine readers (chosen)

The checks are the engine's: the schema, the checks kept in code, the same messages and locations; nothing to keep in step. Cost: a reader that needs what a game gives (the actions of the bindings, the image of a sheet, the tile count of auto-tiling rules) waits for the game registries, and the first error of a file only is reported.

### B: `validate` walks the schemas generically with `Parameter.read`

Every error of a file could be reported. Rejected: the checks kept in the code of the readers would be missed, the format schemas are not public, and the walk would re-implement how a reader reads its alternatives and registered objects.

### C: a JSON Schema validator library over the exported schemas

Rejected: a dependency to record and review, and JSON Schema cannot state every constraint (the table of the feature page).

## Consequences

- **Positive consequences:** the CI and agents check data files with the rules of the game; a text editor completes trait parameters from their JSON Schemas now, and every format once batch 2 publishes their schemas; a game extends the editor with a few lines.
- **Costs / constraints:** one error per file; the engine formats wait for batch 2 for their JSON Schemas; the formats that need game data wait for batch 3.
- **Impact on modules and APIs:** a new desktop module and its public types (`EditorExtension`, `EditorRegistry`, `FormatReader`, `DataFile`, `EngineExtension`, `EditorLauncher`); batch 2 adds a public `getSchema()` to the engine format readers.
- **Impact on tests and documentation (including Android/DEX compatibility):** tests of each command over fake standard output and error, `validate` over the data files of `examples`; desktop only, left out of the Android build.

## Validation

To be reviewed by the owner in the pull request of batch 1 of [`../features/editor-command-line.md`](../features/editor-command-line.md); until then the choices stand as PROPOSED and reversible.
