# Feature: command line of the editor, `schema` and `validate` (end of phase E1)

**Status: VALIDATED for what [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) decision 5, [ADR-0334](../decisions/0334-desktop-editor-on-swing-and-flatlaf.md) decision 5, [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 1, `REQ-EDIT-001` and `REQ-EDIT-010` state; every choice of this page is marked PROPOSED and recorded in [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) (PROPOSED), to be reviewed in the pull request of batch 1, and, for batch 3, in [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (PROPOSED).**

- Owner: project owner
- Roadmap phase: E1 of the editor (end), [`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7"; the area and its phases are in [`editor.md`](editor.md)
- Affected modules: `editor` (declared by batch 1); the engine modules whose format readers publish their schema (batch 2: `ecs`, `graphics`, `tilemap`, `inventory`, `inventory-ui`, `input-api`); `examples`, `showcase`, `core` (`Schema.close()`) and the new desktop module `showcase-editor` (batch 3, [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md)); the CI workflow (batch 4)
- Requirements: `REQ-EDIT-010` (the commands `schema` and `validate`, the `validate` step of CI), `REQ-EDIT-001` (the CI checks the data files of `examples` and `showcase`), `REQ-EDIT-012` (the per-game launcher example, batch 3); kept unchanged: `REQ-EDIT-002`, `REQ-DEF-002`
- Applicable ADRs: [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decisions 2, 7, 8 and 9, [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) decision 5, [ADR-0334](../decisions/0334-desktop-editor-on-swing-and-flatlaf.md) decisions 5 and 6, [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 1, [ADR-0338](../decisions/0338-map-parameters-and-alternatives-in-schemas.md), [ADR-0339](../decisions/0339-schema-constraints-counts-ranges-colors-and-cross-member-checks.md) and [ADR-0340](../decisions/0340-union-parameters-and-text-lengths-in-schemas.md) (the parameter types mapped), [ADR-0020](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md) (no plugin loader), [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) (PROPOSED: the choices of this page), [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (PROPOSED: the game data of the registry and the showcase launchers, batch 3)
- Open questions involved: [`OQ-275`](../open-questions.md) (opened by batch 3: which files `validate` walks in a folder, the `*.autotile` rules files); the placement of the editor extensions of the showcase games, left to batch 3, is decided by [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decision 6
- Editor impact: this is the editor; it reads the schemas of every engine format and trait factory, and needs each format reader to publish the schema of its root (engine change request of batch 2)

## Objective

A developer, an agent or the CI checks every data file of a project without a window and before the game loads it, with the same rules as the game, and a text editor or an agent completes and checks the definition files from JSON Schemas generated from the parameter schemas of [`parameter-schemas.md`](parameter-schemas.md). This page declares the module `editor`, its extension registry, its command line with the commands `schema` and `validate`, and the CI step that runs `validate` on `examples` and `showcase` ([ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 1, `REQ-EDIT-010`).

## Out of scope

- The commands `import` (phase E5), `apply` and `render`, and the agent server (phase E7): [`editor.md`](editor.md).
- Edit documents, inspectors and the Swing application (phases E2 and E3).
- The formats of other tools (Tiled, LDtk, Aseprite) and the provenance files of the assets: they have no engine reader in the editor and are skipped.
- A JSON Schema validator: `validate` runs the engine readers, not the exported JSON Schemas; no library is added.
- A plugin loader, `ServiceLoader` or class loading by name ([ADR-0334](../decisions/0334-desktop-editor-on-swing-and-flatlaf.md) decision 5).

## Expected behavior

### Module (VALIDATED, ADR-0330 decision 7)

`editor` is desktop only, headless, at the Java 25 level, excluded from the Android build (the `jdk.version` of its POM), and uses only public engine APIs; no engine module depends on it. Its main dependencies in batch 1 (PROPOSED): `core`, `resources`, `resources-file`, `ecs`, `traits`, `dynamics`, `graphics`, `inventory`, `inventory-ui`; batch 3 adds `input-api`, `tilemap`, `render-api` and `graphics-imageio` ([ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decision 3); a later batch adds the module it uses to the row of `editor` in [`../architecture/modules.md`](../architecture/modules.md).

### Extensions and registry

- VALIDATED ([ADR-0334](../decisions/0334-desktop-editor-on-swing-and-flatlaf.md) decision 5): the editor is extended by explicit registration of `EditorExtension`s on an editor registry; it ships a default launcher with the extension of the engine modules; a game writes its own launcher, a `main` of a few lines, that adds its extensions and calls the same registration code as its game `main`.
- PROPOSED: the registry is `EditorRegistry`. It holds the formats, each with its reader and, when the format publishes it, its `Schema`; and an empty `World` with a `TraitFactoryRegistry` over it, in which the extensions register the trait factories, with the code of the game: `registry.getTraits().register("game:health", registry.getWorld().register(Health.TYPE), Health.FACTORY)`. A format name starts with a lower-case letter and holds only lower-case letters, digits, `.`, `_` and `-` (it names the file of its JSON Schema); a name given twice, an invalid name, a `null` reader or schema is refused with `IllegalArgumentException`.
- PROPOSED: `EngineExtension` is the extension of the engine modules. It registers the standard trait ids of [ADR-0032](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) and [ADR-0137](../decisions/0137-standard-traits-factories-of-the-standard-trait-ids.md) and those added since (`lionengine:transformable`, `movable`, `gravity`, `jumpable`, `collidable`, `lifetime`, `steerer`, `depth`, `track-rider`, `rigid-body`), and the engine formats whose reader needs nothing but the file: `lionengine.object` (over the trait factories of the registry, a game adding its own), `lionengine.particles`, `lionengine.items`, `lionengine.panel` and `lionengine.strings`. `lionengine.object`, `lionengine.particles`, `lionengine.items` and `lionengine.panel` are registered with the schema their reader publishes (`getSchema()`, batch 2), `lionengine.strings` without schema; `EditorLauncher.main` is the default launcher; `EditorLauncher.launch(args, out, err, extensions...)` is the call of a game launcher.
- PROPOSED (batch 3, [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md)): the registry also holds what a game gives to the engine readers: resource roots (`addRoot(folder)`), the actions of the game (`addAction(action)`) and the tile count of the tileset of each auto-tiling rules file (`addTileCount(rules, tileCount)`, the key of the rules file in its resources); a root given twice, an invalid one, a `null` action, an action whose id or name is taken, a tile count below `1` or given twice for one key is refused with `IllegalArgumentException`. One game per launcher: two games would declare the same action ids and rules keys. `EngineExtension` also registers, with the schema their reader publishes, `lionengine.sheet` (read by `SheetLoader` through an `ImageCache` over a headless texture store that keeps no pixel, with the decoders of the engine for `png` and `gif` and the `ImageIoDecoder` of `graphics-imageio` for `jpg`, `jpeg` and `bmp`; a missing or broken image is an error on the member `image`), `lionengine.bindings` (read by `Bindings.read` against the actions of the registry: with none, an action of the file is an error of the engine) and `lionengine.autotile` (read by `AutoTileRulesLoader.load` with the tile count of the registry; without one, the error `No tile count given by the game for the tileset of the rules file <key>`). `addFormat(format, schema, reader)` closes the schema (`Schema.close()`, public since batch 3). `EditorLauncher.run(args, extensions...)` is the `main` of a game launcher: `EditorLauncher.run(args, new EngineExtension(), new GameEditor())`, the standard streams in UTF-8, the process exiting with the exit code.

### How `validate` checks a file (PROPOSED)

- The paths are files or folders. A file named on the command line is checked whatever its name; a folder is walked recursively, in name order, for its files named `*.json`, leaving out the folders `target`, `node_modules` and the hidden ones (a name starting with `.`).
- Each file is read by the strict `JsonReader` of `core`, its source being the path as the command shows it: a file that is not valid JSON is an error, located by the reader.
- The format of a file is the text of the `format` member of its root object, the header of every engine file (`Configuration.FORMAT`). A file whose root is not an object, without a text `format`, or of a format no extension registers (`lionengine.provenance`, a game format of a game without its launcher, an engine format of a later batch) is skipped and counted by format.
- A file of a registered format is read by the reader of the format, which is the engine's own reader ([ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 2: the editor never re-implements a rule of the engine): it reads through the parameters of its schema and makes the checks its code keeps (a cross-member check, an id given twice), and throws the `DefinitionException` of `REQ-DEF-002` at the first error. An object definition file reads its `traits` map through the trait factories of the registry: each registry id is the key of a factory, whose schema reads its parameter object (`TraitFactoryRegistry.getSchema(id)`); an id no extension registers is an error of the engine ("Unknown registry id"), so a game validates its object files with its own launcher (batch 3).
- A reader that loads its file through the resources (`ParticleLoader.load(resources, key)`) is given the resources of the folder of the file and its name as the key (`DataFile`); for a file under a folder whose path ends with a root of the registry (batch 3), the resources of that folder and the path of the file below it, so that a sheet finds its image and a rules file its key as the game loads them.
- One error per file: the engine readers stop at the first. A file that cannot be read is named on the standard error and the command ends with exit code `2` once every file was tried.

### Outputs and exit codes (PROPOSED)

- Standard output of `validate`: one line per invalid file, `file:line:column: message (path P, id I, parameter N)`, the parts in parentheses given when the error has them, then one summary line: `Checked N files: V validated, E with errors, S skipped (C1 format1, ..., Cn without a format).` The file is the path as the command shows it; the line and the column are `0` when the error has no location (`DefinitionException.UNKNOWN`); the message is the one of the engine without the location the engine appends to it, which the line gives in its own places (the whole message is kept when it does not end with that location).
- Standard output of `schema`: the path of each file written, one per line.
- Standard error: the usage on a usage error, a path that does not exist, a file that cannot be read or written.
- Exit codes: `0` success; `1` a data file is invalid; `2` a usage error (no command, an unknown command, missing or extra arguments), a path that does not exist, a file that cannot be read or written. `help` writes the usage to the standard output with code `0`.

### Command-line syntax (PROPOSED)

```text
editor schema <folder>       writes the JSON Schemas into the folder
editor validate <path>...    checks the data files of the files and folders
editor help                  prints the usage
```

`editor` stands for the launcher: `java -cp <class path> com.b3dgs.lionengine.editor.EditorLauncher`, or the `main` of a game launcher. Packaging the command (a script, the runtime of [ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md)) is phase E7.

### `schema` (PROPOSED)

`schema <folder>` writes the JSON Schema (draft 2020-12, [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) decision 5) of each registered format that publishes its schema, as `<folder>/<format>.schema.json`, and of each trait id whose factory declares one, as `<folder>/traits/<namespace>.<name>.schema.json` (the `:` of the id replaced by `.`, which an id part cannot hold), in registration order, replacing a file that exists and creating the folders. A trait factory without schema (a game factory, owner decision of 2026-12-10) gets no file. Each document is written by the `JsonWriter` of `core` (UTF-8, two-space layout, final line feed), its `title` the format or the trait id.

### JSON Schema mapping (PROPOSED)

Every keyword is of draft 2020-12 (`"$schema": "https://json-schema.org/draft/2020-12/schema"`); what JSON Schema cannot state is written as an annotation of the prefix `x-lionengine-`, which a validator ignores and an editor or an agent reads.

| Declaration | JSON Schema |
|---|---|
| A schema (the root, a nested object) | `"type": "object"`, `properties` (one per parameter, in declaration order, and `comment` with any value, unless a parameter is named so), `required` (the required parameters that are no member of a group of alternatives), `"additionalProperties": false` (an unread member is an error, `REQ-DEF-002`) |
| Every parameter | `description`; `x-lionengine-type` (the type in lower case, words joined by `-`: `integer`, `long`, `real`, `boolean`, `text`, `choice`, `resource-key`, `registry-id`, `color`, `object`, `list`, `map`, `range`, `union`); `default` when it has one that JSON can write |
| integer | `"type": "integer"`, `minimum` and `maximum`: the declared bounds, else those of `int` |
| long | `"type": "integer"`, `minimum` and `maximum`: the declared bounds, else those of `long` |
| real | `"type": "number"`, the declared `minimum` and `maximum` (an infinite bound is no bound) |
| unit, step | `x-lionengine-unit` (`meters`, `seconds`, `meters-per-second`, `meters-per-second-squared`, `degrees`, `pixels`, `tiles`; none for `NONE`), `x-lionengine-step` (the step never refuses a value, so it is not `multipleOf`) |
| boolean | `"type": "boolean"` |
| text, resource key | `"type": "string"`, `minLength` and `maxLength` when declared (in characters, Unicode code points in both, ADR-0340) |
| choice | `"type": "string"`, `enum` of the values |
| registry id | `"type": "string"`, `"pattern": "^[a-z][a-z0-9_-]*:[a-z][a-z0-9_-]*$"`, the lengths |
| color | `"type": "string"`, `"pattern": "^#([0-9A-Fa-f]{6}\|[0-9A-Fa-f]{8})$"`, opaque `"^#[0-9A-Fa-f]{6}$"`; the default written `#AARRGGBB`, opaque `#RRGGBB`, in capitals |
| nested object | the keywords of its schema; a registered object outside a map, `"type": "object"` |
| list | `"type": "array"`, `items` (the element), `minItems` and `maxItems` when declared; as many as another list: `x-lionengine-same-count` (its name) |
| map | `"type": "object"`, `propertyNames` (a registry id: its pattern; one of a list: `enum`; a color: its pattern; free text: none), `additionalProperties` (the value); a skipped comment: `properties` holds `comment` |
| map of registered objects | `propertyNames` (the registry id pattern), `properties`: one `$ref` per id of the trait registry to `#/$defs/<id>`, `"additionalProperties": false`; `$defs` at the root holds the schema of each id (`"type": "object"` for a factory without schema) |
| number or range | `anyOf`: the number, or `"type": "array"` of two numbers (`minItems` and `maxItems` `2`), the bounds on each |
| union | `anyOf` of its forms, each mapped by its type |
| not below another member | `x-lionengine-not-below` (its name) |
| flags | `x-lionengine-basic: true`; a player-editable parameter: `x-lionengine-label-key` (its key) |
| group of alternatives | an entry of `allOf` titled by the group, with its description, holding `anyOf` one entry per alternative, titled by it: one of its members present (`anyOf` of `required`), its required members `required`, the members of the other alternatives absent (`not` `anyOf` of `required`); an optional group adds an entry `none`: no member of the group present |
| dotted names | nothing: they change the names in the errors only |

What JSON Schema cannot express, left to `validate` (the engine readers) and stated by the annotations where they exist: an integer written with a fraction or an exponent (`1.0` is an integer for JSON Schema, not for the engine); the order of a range (`min <= max`); a number not below another member; a list as long as another; the same color written twice in two forms as keys of a map; the checks kept in the code of a reader (an id given twice, an area outside its panel, a convex polygon); a default that JSON cannot write (an infinite number, a nested object): left out, the description stating it. The step is an annotation.

### Engine change request (batch 2, PROPOSED)

The schemas of the engine formats exist but are private (`ObjectDefinition` says so: "a format reader that is not a registry does not publish its schema yet"), so batch 1 exports the schemas of the trait factories only. Batch 2 makes each engine format reader publish the schema of its root, with no change to the files read: proposed `public static Schema getSchema()` on `ObjectDefinition`, `ParticleLoader`, `SheetLoader`, `AutoTileRulesLoader`, `ItemCatalog`, `PanelLayout` and `Bindings` (closed schemas, immutable), each with its test and API-index row; `EngineExtension` then registers each format with its schema, and `schema` writes one file per engine format (the object format with the schemas of the registered trait ids in `$defs`). The strings files have no schema (their keys are data, [`parameter-schemas.md`](parameter-schemas.md), "Out of scope"). A second, optional request: `DefinitionException` giving its description without the location, so that `validate` need not take it off the message.

## Envisaged APIs / contracts

Module `editor`, root package `com.b3dgs.lionengine.editor` ([`../architecture/interfaces.md`](../architecture/interfaces.md) section 3). Names fixed by [ADR-0334](../decisions/0334-desktop-editor-on-swing-and-flatlaf.md): `EditorExtension` and its editor registry. Proposed by batch 1, reviewed in its pull request:

- `@FunctionalInterface public interface EditorExtension { void register(EditorRegistry registry); }`
- `public final class EditorRegistry`: `EditorRegistry()`, `void addFormat(String format, FormatReader reader)`, `void addFormat(String format, Schema schema, FormatReader reader)`, `List<String> getFormats()`, `FormatReader getReader(String format)`, `Schema getSchema(String format)`, `World getWorld()`, `TraitFactoryRegistry getTraits()`
- `@FunctionalInterface public interface FormatReader { void read(DataFile file); }` (throws `DefinitionException`)
- `public record DataFile(String source, JsonValue root, Resources resources, ResourceKey key)`
- `public final class EngineExtension implements EditorExtension`
- `public final class EditorLauncher`: `static void main(String[] args)`, `static int launch(String[] args, PrintStream out, PrintStream err, EditorExtension... extensions)`
- Batch 3 (PROPOSED, [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md)): `EditorRegistry` `void addRoot(String folder)`, `List<String> getRoots()`, `void addAction(Action action)`, `List<Action> getActions()`, `void addTileCount(ResourceKey rules, int tileCount)`, `int getTileCount(ResourceKey rules)` (`0` without one); `EditorLauncher` `static void run(String[] args, EditorExtension... extensions)`; in `core`, `public void close()` of `Schema` (was package-private); the per-game launcher example `BombEditor` of `examples` with `ObjectDefinitionExample.register(registry, fuses, spots)`; the module `showcase-editor` with `NeonRallyEditor`, `PearlPuffEditor`, `FoxHopEditor`, `StarMothEditor`, `GrimHollowEditor` and `BogAndBoneEditor`; `static List<Action> getActions()` on the `Game` class of each showcase game and `static Map<ResourceKey, Integer> getTileCounts(Resources resources, TextureStore textures)` on that of Bog and Bone.

The commands, the JSON Schema mapping and the report lines are package-private.

## Batches (order)

1. **The module, the schema export and `validate` of the engine formats** (`REQ-EDIT-010`, `REQ-EDIT-001`). Declares `editor` (POM, aggregator, row of [`../architecture/modules.md`](../architecture/modules.md)); the registry, the extension of the engine modules, the launcher and its command line; the JSON Schema mapping of every parameter type and constraint; `schema` (the trait factories) and `validate` (`lionengine.object`, `particles`, `items`, `panel`, `strings`); tests over fake standard output and error, and `validate` over every data file of `examples`. Depends on: phase E1 ([`parameter-schemas.md`](parameter-schemas.md), done). Acceptance: a test checks the mapping of each parameter type; `validate` reports a broken file with file, line, column, path and parameter and exits non-zero; the data files of `examples` validate clean. Model Opus, effort `high`.
2. **The engine formats publish their schema** (engine change request of the editor, `REQ-EDIT-010`, `REQ-EDIT-002`). `getSchema()` on the readers listed above (engine modules `ecs`, `graphics`, `tilemap`, `inventory`, `inventory-ui`, `input-api`), their API-index rows; `EngineExtension` registers the formats with their schema; `schema` writes one file per engine format and a test checks the object format with its `$defs`. Depends on: 1. Read: this page ("Engine change request", "JSON Schema mapping"), the private `SCHEMA` constants of the readers, `EngineExtension`, `JsonSchemaMappingTest`. Acceptance: one file per engine format; every existing test of the modules unchanged. Model Sonnet, effort `high` (public API change of six modules).
3. **The game registries and the showcase**: the sheets (`lionengine.sheet`, read with an image cache and the `graphics-imageio` decoder), the bindings (the actions a game gives), the auto-tiling rules (the tile count of their tileset), an extension per showcase game (its traits and formats) and a per-game launcher example in `examples` (`REQ-EDIT-012`); `validate` over `showcase` with its launchers, no error. Depends on: 1 (2 for the schemas). Open point below. Model Opus, effort `high`.
4. **The CI step**: the `linux` job of `build.yml` runs `validate` on `examples` and `showcase` after the build (`REQ-EDIT-001`, `REQ-EDIT-010`), failing on exit code `1` or `2`; [`../testing.md`](../testing.md) and [`../agent-workflow.md`](../agent-workflow.md) say how an agent runs the commands ([ADR-0337](../decisions/0337-agent-surface-of-the-editor.md), "Consequences"). Depends on: 3. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

One command per process, on the thread that launches it: the extensions register, then the command runs and returns its exit code; `main` exits with it. The registry, its world and its trait factories are not thread-safe and never create an object. The files are read whole, one at a time; the readers keep nothing.

## Units and Android/DEX compatibility

The units are those of the parameters, declared, never converted, written as annotations. `editor` is desktop only (Java 25 level, `jdk.version` 25), so the Android build leaves it out (`android/settings.gradle.kts`); it uses `java.io`, `java.nio.file` and the JDK collections, no Android check applies.

## Dependencies

The public APIs of the engine modules listed under "Module"; no third-party library (the JSON Schemas are written with the `JsonWriter` of `core`; no JSON Schema validator). Forbidden: any engine module depending on `editor`; a user interface toolkit in `editor`; reflection, `ServiceLoader`.

## Tests

- Unit tests: the mapping of each parameter type and constraint (`JsonSchemaMappingTest`); the registry, its format names and the extension of the engine modules (`EditorRegistryTest`); the report lines (`DiagnosticsTest`); the data file (`DataFileTest`).
- Command tests over fake standard output and error (ADR-0337, "Consequences"): `EditorLauncherTest` (usage and exit codes, extensions in order), `ValidateCommandTest` (valid files of each format, a broken file with its file, line, column, path, id and parameter, a file that is not JSON, a reader through the resources, the files skipped by format, the folders left out, a missing path), `SchemaCommandTest` (a file per trait id, a format with its schema, a folder that cannot be written).
- Integration tests: `ExamplesDataTest` runs `validate` over every data file of `examples`; batch 3: `GameFormatsTest` (the sheet, bindings and auto-tiling formats, valid and broken, under a root), `BombEditorTest` (the per-game launcher example), `ShowcaseDataTest` of `showcase-editor` (each game folder with its launcher, the other folders with the engine only, the six rules files named, a bindings file of each game); batch 4 the CI step.
- Platform/performance tests: none (headless, not on a frame path).

## State

Batch 1 done on 2026-12-10 ([ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md), PROPOSED): the module `editor` with `EditorExtension`, `EditorRegistry`, `FormatReader`, `DataFile`, `EngineExtension` and `EditorLauncher`; `schema` writes the JSON Schemas of the ten standard trait ids; `validate` checks the files of `lionengine.object`, `lionengine.particles`, `lionengine.items`, `lionengine.panel` and `lionengine.strings`. Over `examples`, it validates the item catalog and the three panels and skips the provenance files and the Aseprite export (no error). Over `examples` and `showcase` together, by hand: 176 files checked, 78 validated (the object, particle, catalog, panel and strings files), none with an error, 98 skipped (65 provenance files, 31 sprite sheets of batch 3, 2 without a format). Gaps: the engine formats do not publish their root schema (batch 2); the sprite sheets, bindings and auto-tiling rules need what a game gives (batch 3); the stale mentions of `editor` as planned in [`../architecture/interfaces.md`](../architecture/interfaces.md) section 3 and [`../architecture/overview.md`](../architecture/overview.md), outside the files of the batch, are left to batch 2.

Batch 2 done on 2026-12-10 ([ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) decision 7, no new ADR): `public static Schema getSchema()` (`@since 11.0.0`) on `ObjectDefinition`, `ParticleLoader`, `SheetLoader`, `AutoTileRulesLoader`, `ItemCatalog`, `PanelLayout` and `Bindings`, each returning the schema its reader reads through, the same instance at every call, with no public constant and no change to the files read. `EngineExtension` registers `lionengine.object`, `lionengine.particles`, `lionengine.items` and `lionengine.panel` with their schema, so `schema` now writes one file per engine format before the trait files; `lionengine.strings` has no schema. Deviation from the request above: the schemas are shared with their reader and not closed (closing is package-private to `core`, done by a registry), so Javadoc forbids declaring a parameter on them; closing them needs a `core` change. Left to batch 3: the registration of the sheet, bindings and auto-tiling schemas, since `EditorRegistry` registers a schema only together with a reader and a schema-only registration would be a new public API; their `getSchema()` exist. The stale mentions of `editor` as planned in `interfaces.md`, `overview.md` and `editor.md` are fixed.

Batch 3 done on 2026-12-10 ([ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md), PROPOSED): `EditorRegistry` holds the game data (resource roots, actions, tile counts of the auto-tiling rules); `EngineExtension` registers `lionengine.sheet`, `lionengine.bindings` and `lionengine.autotile` with their schema, so `validate` checks every engine format; `addFormat(format, schema, reader)` closes the schema it registers, `Schema.close()` of `core` being public (`SchemaTest.testClosedByHolder`: a declaration on a closed schema or on its nested object throws `IllegalStateException`); `EditorLauncher.run` is the `main` of a game launcher. The per-game launcher example is `BombEditor` in the package `ecs` of `examples` (`BombEditorTest`). The launchers of the six showcase games live in the new desktop module `showcase-editor` (decision 6: the Android build compiles the sources of `showcase` and leaves `editor` out, so the extensions cannot be shared sources of `showcase`), each game giving its actions (`Game.getActions()`) and Bog and Bone the tile counts of its rules (`Game.getTileCounts`, the tiles of the sheet of each layer of its crossing map, and the fog of `Veil`), Grim Hollow the `tilecount` of its tileset; game behavior unchanged. `ShowcaseDataTest` validates each game folder with its launcher with no error, every data file validated but the provenance files: Neon Rally (`rally`) 15 files, 9 validated, 6 skipped; Pearl Puff (`reef`) 11, 6, 5; Fox Hop (`meadow`) 18, 11, 7; Star Moth (`nebula`) 21, 14, 7; Grim Hollow (`hollow`) 39, 30, 9; Bog and Bone (`bog`) 36, 29, 7; the folders `common` and `colonnade` with the engine launcher only, no data file outside a folder of the showcase left unchecked; the six `*.autotile` rules files named on the command line, validated. By hand, the engine launcher over `examples/src`, `showcase` `common` and `colonnade`: 36 checked, 10 validated, 26 skipped. Still skipped, with their reason: the provenance files (`lionengine.provenance`, no engine reader, out of scope); the two Aseprite exports of `examples` without a format (`slime.json`, and `slime-array.json` of its tests: another tool's format); not walked: the Tiled maps and tilesets (`*.tmj`, `*.tsj`, another tool's format) and the `*.autotile` rules files, checked only when named ([`OQ-275`](../open-questions.md)). Gaps: the readers of `graphics`, `tilemap`, `input-api`, `ecs`, `inventory` and `inventory-ui` still publish their schema open until an editor registry registers it (closing them at their declaration is a change of those modules, outside the files of the batch); one game per launcher run, so the CI step of batch 4 runs each game launcher over its folder, the engine launcher over the rest, and names the rules files.

## Open points

- Decided by batch 3 ([ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decision 6, PROPOSED): the editor extensions of the showcase games live in the desktop module `showcase-editor`, the only module that depends on `showcase`; the Android build is unchanged (the module is left out by its `jdk.version`, and `android/showcase` copies only the sources of `showcase`).
- [`OQ-275`](../open-questions.md) (open): which files `validate` walks in a folder; assumption: `*.json` only, the `*.autotile` rules files named on the command line.

## Acceptance criteria

- [x] Requirements covered by batch 1: `schema` (trait factories) and `validate` (five engine formats) of `REQ-EDIT-010`; `examples` clean (`REQ-EDIT-001`, by test).
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Batch 2: `getSchema()` on the seven format readers, `EngineExtension` registering four formats with their schema, `schema` writing one file per engine format (the object format with the trait ids in its `$defs`), their rows in the API index and the traceability.
- [x] Batch 3: the sheet, bindings and auto-tiling formats validated with the game data of the registry; a launcher per showcase game in `showcase-editor`; `validate` over `examples` and `showcase` with the game launchers, no error (`ExamplesDataTest`, `ShowcaseDataTest`); the schemas closed when registered.
- [x] Headless example (a per-game launcher, `BombEditor`, batch 3), its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling (`scripts/check-modules.py`).
- [x] Android/DEX compatibility verified: desktop only, left out of the Android build.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 420
phase: E1
modules: `editor`; batch 2 `ecs`, `graphics`, `tilemap`, `inventory`, `inventory-ui`, `input-api`; batch 3 `core`, `examples`, `showcase`, `showcase-editor`
requirements: REQ-EDIT-010, REQ-EDIT-001, REQ-EDIT-012
batches: 4
done: 1 (2026-12-10, ADR-0341), 2 (2026-12-10, ADR-0341), 3 (2026-12-10, ADR-0342)
remaining: 4; next: batch 4 (the CI step)
-->
