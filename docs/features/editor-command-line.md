# Command line of the editor: registry, `schema` and `validate`

The headless module `editor`: the registry a game fills with its data, the launchers, and the commands that check the data files of a project with the engine's own readers and export their JSON Schemas.

- State: Available
- Modules: `editor`, `showcase-editor`, `examples`; the format readers of the engine modules publish their schema
- Requirements: `REQ-EDIT-010`, `REQ-EDIT-001`, `REQ-EDIT-012`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0331, ADR-0334, ADR-0337, ADR-0338, ADR-0339, ADR-0340, ADR-0341, ADR-0342, ADR-0346, ADR-0361, ADR-0457, ADR-0469, ADR-0480, ADR-0495

## What it does

- Checks every data file of a project without a window, with the rules the game applies when it loads them, and tells file, line, column, path and parameter.
- Writes a JSON Schema for each format and each trait, with which a text editor or an agent completes a file.
- Lets a game add its traits, formats, actions, resource roots and previews with a launcher of a few lines, without a plugin loader.
- The other commands: `apply` in [`edit-documents.md`](edit-documents.md), `pack` in [`texture-atlas.md`](texture-atlas.md), `import` in [`level-format.md`](level-format.md), `import-picture` in [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md), `render` and `serve` in [`editor-agents.md`](editor-agents.md), `playtest` in [`playtest-bots.md`](playtest-bots.md).

## Rules

### Launchers and extensions

- `EditorLauncher.run(args, extensions...)` is the `main` of a launcher: the standard streams in UTF-8, and the process ends with the exit code. `launch(args, out, err, extensions...)` returns the code. `EditorLauncher.main` is the launcher of the engine alone.
- The launcher registers the engine itself, then the extensions in order. An `EngineExtension` or a `null` given is an `IllegalArgumentException`. `createRegistry(extensions...)` gives the same registry to a test.
- An `EditorExtension` fills the `EditorRegistry` with the registration code of its game. There is no `ServiceLoader`, reflection nor class loading by name. One game per launcher.

### Registry

- `addFormat(format, reader)` and `addFormat(format, schema, reader)`: a name starts with a lower-case letter and holds only lower-case letters, digits, `.`, `_` and `-`. The schema is closed at the registration. A name given twice, an invalid one, a `null` reader or schema is an `IllegalArgumentException`.
- `getTraits()` and `getWorld()`: the trait factories, over a world in which no object is created.
- `addRoot(folder)` or `addRoot(gameClass)`, the package of the class as a path: the folders that serve the resources of the game. A root given twice is refused.
- `addAction(action)`, `addActions(list)`: the actions the bindings files name. A `null` or an action whose id or name is taken is refused.
- `addTileCount(rules, count)`: the tile count of an auto-tiling rules file that no tileset file names, at least `1`, once per key.
- `addPreview(format, factory)`: the view of a format of the game, drawn by the window and by `render`. An engine format, a `null` and a second one are refused.
- `getLevels()`: the data of the levels of the game, a `LevelData` ([`level-format.md`](level-format.md)). The inspectors, the logical frame, the pictures, the object sprites and the playtest are for the window, `render` and `playtest`.

### Formats and traits of the engine

- `EngineExtension` registers the standard traits of `StandardTraits` (`transformable`, `movable`, `gravity`, `jumpable`, `collidable`, `lifetime`, `steerer`, `depth`, `track-rider`, `hanger`, `projectile`) and `rigid-body`, all in the namespace `lionengine`.
- It registers `lionengine.object`, `particles`, `items`, `panel`, `strings`, `sheet`, `skeleton`, `background`, `water`, `theme`, `bindings`, `autotile`, `tileset`, `blocks`, `level`, `journal`, `atlas`, `packing` and `playtest`, each with the schema its reader publishes, but `lionengine.strings`, whose keys are data.
- Each reader publishes its closed schema with `getSchema()`, the same instance at every call: a declaration on it is an `IllegalStateException`.
- `lionengine.sheet` and `lionengine.tileset`: the image is decoded, by the engine for `png` and `gif` and by `ImageIoDecoder` for `jpg`, `jpeg` and `bmp`, and no texture is kept; a missing or broken one is an error at the member `image`.
- A file that a reader does not find through the resources is an error at the member that holds its key.
- `lionengine.bindings`: read against the actions of the registry.
- `lionengine.autotile`: read with the tile count of the registry, else that of the engine tileset or of the Tiled tileset (`*.tsj`) of the folder that names it, the smallest when several do; a tileset of more than `TileMap.MAX_FILE_TILES` (2^20) tiles gives none. Without one: `No tileset of the project names the rules file, and the game gives no tile count for it: <key>`, followed by the files that could not be read, `; files not read: <path>:<line>:<column>: <reason>`.
- `lionengine.level`: its exits too; an exit to a missing level or entry is an error at its member `level` or `entry`.

### `validate`

- A file named on the command line is checked whatever its name. A folder is walked in name order for its `*.json` files, but the folders `target`, `node_modules` and those whose name starts with `.`. An `*.autotile` rules file is checked only when named.
- Every file is read from the disk, by the strict `JsonReader`. Its format is the text of the member `format` of its root object. A file without one, or of a format nobody registered, is skipped and counted by format.
- The reader of the format reads the file and stops at the first error: one error per file. A trait id that nobody registered is an error of the engine, so a game validates its object files with its own launcher.
- A reader that loads through the resources is given those of the nearest folder that ends with a root of the registry, and the path of the file below it as key; without a root, the folder of the file and its name.
- Each invalid file gives one line, `file:line:column: message (path P, id I, parameter N)`, without the parts the error does not have; the line and the column are `0` when unknown. Then `Checked N files: V validated, E with errors, S skipped (C1 format1, ..., Cn without a format).`
- `Validator.check(file)` is the same check as an API: a `ProjectFile` with its format and its `Problem`.

### `schema`

- `schema <folder>` writes `<format>.schema.json` for each format with a schema, and `traits/<namespace>.<name>.schema.json` for each trait whose factory has one, in registration order, over an existing file, creating the folders. It prints the path of each file written.
- The documents are JSON Schema draft 2020-12, their `title` the format or the trait id, written by the `JsonWriter` of `core`.

### Commands and exit codes

```text
editor schema <folder>
editor validate <path>...
editor help
```

- `editor` stands for `java -cp <class path>` and the class of the launcher. `help` prints every command. No command, an unknown one and a wrong number of arguments print the usage on the standard error.
- Exit codes: `0` success; `1` a data file is invalid; `2` a usage error, a path that does not exist, a file that cannot be read or written. With a missing path nothing is checked; an unreadable file is named on the standard error and the others are checked.

### JSON Schema mapping

What JSON Schema cannot state is an annotation of the prefix `x-lionengine-`, which a validator ignores.

| Declaration | JSON Schema |
|---|---|
| A schema (the root, a nested object) | `"type": "object"`, `properties` (one per parameter, in declaration order, and `comment` with any value, unless a parameter is named so), `required` (the required parameters that are no member of a group of alternatives), `"additionalProperties": false` |
| Every parameter | `description`; `x-lionengine-type` (the type in lower case, words joined by `-`); `default` when it has one that JSON can write |
| integer, long | `"type": "integer"`, `minimum` and `maximum`: the declared bounds, else those of `int` or `long` |
| real | `"type": "number"`, the declared finite `minimum` and `maximum` |
| unit, step | `x-lionengine-unit` (in lower case, words joined by `-`; none for `NONE`), `x-lionengine-step` |
| boolean | `"type": "boolean"` |
| text, resource key | `"type": "string"`, `minLength` and `maxLength` when declared, in code points |
| choice | `"type": "string"`, `enum` of the values |
| registry id | `"type": "string"`, `"pattern": "^[a-z][a-z0-9_-]*:[a-z][a-z0-9_-]*$"`, the lengths |
| color | `"type": "string"`, `"pattern": "^#([0-9A-Fa-f]{6}\|[0-9A-Fa-f]{8})$"`, opaque `"^#[0-9A-Fa-f]{6}$"`; the default written `#AARRGGBB`, opaque `#RRGGBB`, in capitals |
| nested object | the keywords of its schema; a registered object outside a map, `"type": "object"` |
| list | `"type": "array"`, `items` (the element), `minItems` and `maxItems` when declared; as many as another list: `x-lionengine-same-count` (its name) |
| map | `"type": "object"`, `propertyNames` (a registry id or a color: its pattern; one of a list: `enum`; free text: none), `additionalProperties` (the value); a skipped comment: `properties` holds `comment` |
| map of registered objects | `propertyNames` (the registry id pattern), `properties`: one `$ref` per id of the trait registry to `#/$defs/<id>`, `"additionalProperties": false`; `$defs` at the root holds the schema of each id (`"type": "object"` for a factory without schema) |
| number or range | `anyOf`: the number, or `"type": "array"` of two numbers (`minItems` and `maxItems` `2`), the bounds on each |
| union | `anyOf` of its forms, each mapped by its type |
| free JSON value | no `type`, no other constraint and no `default` |
| not below another member | `x-lionengine-not-below` (its name) |
| flags | `x-lionengine-basic: true`; a player-editable parameter: `x-lionengine-label-key` (its key) |
| group of alternatives | an entry of `allOf` titled by the group, with its description, holding `anyOf` one entry per alternative, titled by it: one of its members present (`anyOf` of `required`), its required members `required`, the members of the other alternatives absent (`not` `anyOf` of `required`); an optional group adds an entry `none`: no member of the group present |
| dotted names | nothing: they change the names in the errors only |

Left to `validate`: an integer written with a fraction (`1.0`); the order of a range; a number not below another; a list as long as another; a color written in two forms as keys of a map; the checks in the code of a reader (an id given twice, a convex polygon). A default that JSON cannot write, an infinite number or a nested object, is left out.

## API

Module `editor`; signatures: [`lionengine-editor.txt`](../agent-pack/api/lionengine-editor.txt).

| Type | Role | Example |
|---|---|---|
| `EditorLauncher`, `EditorExtension`, `EngineExtension` | launcher of a game | `BombEditor` |
| `EditorRegistry`, `LevelData` | what the game gives | `BombEditor`, the launchers of `showcase-editor` |
| `FormatReader`, `DataFile` | reader of a format | |
| `Validator`, `ProjectFile`, `Problem` | check of a file | |

`showcase-editor` holds one launcher per showcase game (`FoxHopEditor` and the others). It is the only module that depends on `showcase`.

## Lifecycle and threads

One command per process, on the thread that launches it. The registry is filled by the launcher and is not thread-safe. The files are read whole, one at a time, and nothing is kept.

## Platforms

Desktop only: the property `desktop.only` of the POM leaves `editor` and `showcase-editor` out of the Android build. `editor` uses the public APIs of the engine modules only; no engine module depends on it, and it holds no user interface toolkit.

## Editor impact

This is the editor. A new format of the engine publishes its schema with `getSchema()` and is registered by `EngineExtension`; a new standard trait by `StandardTraits`.

## Tests

- `EditorRegistryTest`, `EditorRegistryLevelsTest`, `DataFileTest`, `DiagnosticsTest`, `ProblemTest`, `ValidatorTest`, `RulesTilesetsTest`: the registry, the keys and the report lines.
- `JsonSchemaMappingTest`: each type and constraint of the table.
- `EditorLauncherTest`, `ValidateCommandTest`, `SchemaCommandTest`: the commands over fake standard streams.
- `ExamplesDataTest`, `GameFormatsTest`, `LevelFormatsTest`; `BombEditorTest` of `examples`; `ShowcaseDataTest` of `showcase-editor`: every data file of `examples` and `showcase` is valid.
- The `linux` job of `build.yml` runs `validate` on `examples` and `showcase`, each game with its launcher, the rules files named; the commands are in [`testing.md`](../testing.md).

## Not done

- The files of other tools (Tiled, LDtk, Aseprite) and the provenance files have no reader here and are skipped.
- `validate` does not run the exported JSON Schemas, and there is no JSON Schema validator in the engine.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 420
-->
