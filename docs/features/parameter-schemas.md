# Parameter schemas

Each factory and reader of a definition file declares its parameters once, as data: the same declaration reads the value, gives the default, checks the range and documents the field. The inspectors, the checks and the JSON Schemas of the editor are built from it.

- State: Available
- Modules: `core`, with the schemas of `ecs`, `traits`, `dynamics`, `graphics`, `tilemap`, `scenery`, `level`, `inventory`, `inventory-ui`, `input-api`, `edit`
- Requirements: `REQ-EDIT-002`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-DEF-003`, `REQ-RT-007`
- Decision records (the reasons, opened by number): ADR-0020, ADR-0032, ADR-0331, ADR-0338, ADR-0339, ADR-0340, ADR-0346, ADR-0471, ADR-0481

## What it does

- A game declares the format of its own definition files as the engine does, and gets the same errors, located in the file, and the same tools of the editor.
- An editor reads the schema of a registered factory or of a format without reflection, class scanning, annotation processing or `ServiceLoader`, so it works under R8 and DEX.
- A test suite proves that a factory and its schema agree.
- A parameter writes the value it reads back, for a saved document.

## Rules

### Declaring

- A `Schema` holds the parameters of a factory or of a format, usually as constants. A method per type starts a declaration; `defaultValue(value)`, `required()` or `optional()` ends it and adds the parameter to the schema:

| Method | Type | Value read |
|---|---|---|
| `integer`, `longInteger`, `real` | a number | `int`, `long`, `double` |
| `bool` | a boolean | `boolean` |
| `text` | a text | `String` |
| `choice(name, values)` | one of the listed texts | `String` |
| `resourceKey` | a text; its rules are those of `resources` | `String` |
| `registryId` | `namespace:name` | `String` |
| `color` | `#RRGGBB` or `#AARRGGBB` | `int`, `0xAARRGGBB` |
| `object(name, schema)` | an object of another schema | `Configuration` |
| `registeredObject` | the parameter object of a registered id, value of a map of registry ids only | `Configuration` |
| `union(name, forms)` | one of several forms | the value of the form |
| `value` | any JSON value, `null` included, as written | `JsonValue` |

- `list()`, `map(keys, choices)` and `orRange()` turn a declaration into a list, a map or a number-or-range of that type.
- A parameter also has a description in English, which is required; a `Unit` (`NONE` by default); a minimum and a maximum, inclusive; a `step`, the increment an editor offers, which refuses nothing; and two flags: `basic()`, shown first, and `playerEditable(labelKey)`, a value a game may let its players change, with the key of its label in the strings files.
- Unit, range and step are for a number only. A unit is declared for the reader and never converts a value.
- A default is not checked against its constraints at the declaration: the completeness suite does it. A `null`, or a range that is not two ordered numbers, is refused there. An object has no default, nor has a free value; a list or a map of them has an empty default or none.
- A name declared twice is refused. A schema is closed when a registry registers it, with its nested schemas, or by `close()`; a later declaration is an `IllegalStateException`.

### Reading

- `parameter.read(configuration)` gives the value, else the default, else `null` for an optional member without default. `isPresent(configuration)` tells a written member from a missing one. `readInt`, `readLong`, `readDouble` and `readBoolean` avoid boxing; on a missing member without default they throw an `IllegalStateException`.
- A required member missing, a value of another type, outside its range or not in its list is a `DefinitionException` with the file, the line, the column, the JSON path and the parameter (`REQ-DEF-002`).
- A member that no parameter read stays an error of `Configuration.checkAllRead()`, except `comment`.
- `readOr(configuration, fallback, log)` gives the fallback and writes one warning where `read` throws. It is for a file of the player only: a definition file is read strictly.
- `write(writer, value)` writes the member that `read` reads back equal. It refuses first what `read` would refuse, but for `notBelow` and `sameCount`, which need another member. A `null` value of an optional parameter without default writes nothing.
- The header of a file, `format` and `version`, is declared by `Schema.header(format, maxVersion)` and read by the `FormatHeader` it returns, which gives the version. An unknown format and a version outside `1` to the maximum are refused.

### Constraints

- **Lists**: `minCount`, `maxCount`, and `sameCount(list)`, as many elements as another list of the same object when both are present. The error is at the list.
- **Number or range**: `orRange()` accepts a number or `[min, max]`, read as a list of two numbers, a single number twice. Unit and bounds apply to both. An array of another size, or a minimum above the maximum, is refused at the array.
- **Not below another number**: `notBelow(number)`, of the same schema and type. The value is compared with the other as written, else with its default, and refused at its own place.
- `sameCount` and `notBelow` are for a member of a schema, not for the elements of a list or a map.
- **Lengths**: `minLength` and `maxLength` of a text, a resource key or a registry id, in Unicode code points; before a list or a map they apply to each element. The keys of a map have no length.
- **Opaque colors**: `opaque()` accepts `#RRGGBB` only.
- **Dotted names**: `dottedNames()` on an object makes the errors of its members name them with their path, such as `size.start`.
- A positive bound is `min(Double.MIN_VALUE)`, since bounds are inclusive; no limit is the default `Double.POSITIVE_INFINITY`.

### Maps

- A map is an object whose keys are data. The kind of its keys is `TEXT`, `REGISTRY_ID`, `CHOICE` with the accepted keys, or `COLOR`. Its values have one type. It is read as an unmodifiable map in the order of the file.
- Every member is an entry, `comment` included, unless the map declares `skipComment()`.
- A color key is read as `#AARRGGBB` in capitals; the same color written twice in two forms is refused at the second entry.
- An invalid key or value is refused at the value of the entry, the key named as the parameter; a color key is named as it is written.
- The values of a map of registry ids may be registered objects: the schema of each is the one its registry gives, as the `traits` of an object file.
- A map has no minimum nor maximum count.

### Unions

- The forms of a union have its name, end with `form()`, and are told apart by the JSON kind of the value. Two forms at least; two of the same JSON kind or of the same Java type (a color and an integer), a union, a free value or a registered object as a form are refused at the declaration.
- A value is read and checked by its form, and `formOf(value)` gives the index of the form. A value of no form is refused with the kinds of the forms in the message.
- A default is of a form other than an object. A union may be the element of a list or the value of a map.

### Alternatives

- `Schema.alternatives(name)` groups parameters that exclude each other, such as a radius, or a width and a height: a description and at least two named alternatives of at least one member, each member in one alternative only. It ends with `required()` or `optional()`.
- An alternative is present when one of its members is. `read(configuration)` gives the index of the alternative present, `-1` when there is none and the group is optional. Members of two alternatives are refused at the first member of the second one, named as the parameter; a required group without member is refused at the object, the group named.
- The factory reads the members of the alternative present only, so a required member is required in its alternative.

### Registries and formats

- `Registry.register(id, schema, factory)` gives the schema with the factory; `getSchema(id)` returns it, and `getIds()` the ids in the order of registration. A `TraitFactory` gives its schema by `getSchema()`, and `TraitFactoryRegistry.getSchema(id)` returns it.
- Every engine factory has a schema, and every reader of an engine format publishes the one of its file with `getSchema()`.
- A factory of a game may register without a schema: the editor shows it read only, without inspector.
- The check of a rule that no constraint states stays in the reader, with the same located errors. In the engine:
  - against the content of the file: an id or a name given twice, a reference that does not exist, an area outside its panel, a container too large or stackable;
  - against data out of the file: a tile beyond the tile count of the tileset, a frame outside the image, the actions a game declares and the kind of an input code;
  - across the values of one object: a dynamic body of zero density, a polygon that is not strictly convex in counter-clockwise order;
  - by version: an auto-tiling file of version `1` refuses the members of version `2` as unknown.

### Completeness suite

`SchemaContract`, in the test JAR of `core`, is bound by each module on its registry or its readers. It builds the parameters of each id from its schema and checks that:

1. the factory reads every declared parameter;
2. every value the factory reads is declared;
3. each default holds the constraints of its parameter.

- Checks 1 and 2 run once per variant: each alternative of a group, each form of a union, and a range written as an array then as a number.
- An optional parameter is written with its default; one without default, or whose default is not finite, and a required one get a value made from their type: a number its minimum, else its maximum, else `0`; a choice its first value; a list its minimum count, else one element; a map one entry, none for registered objects.
- A binding whose factory checks more than its schema gives the values in `getValues(id)`.
- An id registered without a schema fails the suite.
- The suite is bound to a trait registry by `TraitSchemaContract`, in the test JAR of `ecs`.

## API

Module `core`, root package; signatures: [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt). Example: `SchemaExample`; writing and `readOr`: `SaveOnBackgroundExample`.

| Type | Role |
|---|---|
| `Schema`, `ParameterBuilder` | the declarations |
| `Parameter`, `Parameter.Type` | reading, writing, and the constraints an editor reads |
| `Alternatives` | the members that exclude each other |
| `FormatHeader` | the format and the version of a file |
| `Unit` | `NONE`, `METERS`, `SECONDS`, `METERS_PER_SECOND`, `METERS_PER_SECOND_SQUARED`, `DEGREES`, `PIXELS`, `PIXELS_PER_SECOND`, `TILES`, of section 10 of [`../how-the-engine-works.md`](../how-the-engine-works.md) |
| `Registry`, `TraitFactoryRegistry` (`ecs`) | the schema of an id |

The JSON Schemas (draft 2020-12) made from the schemas are in [`editor-command-line.md`](editor-command-line.md).

## Files and formats

The members of a format are in the page of its feature, and in its schema. Those of two traits of an object file, whose rules are in [`rigid-bodies.md`](rigid-bodies.md) and [`collision.md`](collision.md):

| Trait | Member | Accepted, default |
|---|---|---|
| `lionengine:rigid-body` | `type` | `static`, `kinematic` or `dynamic`; `dynamic` |
| | `radius`, or `halfWidth` and `halfHeight`, or `vertices`, or `outline`, or `parts` | optional group `shape`: meters, positive; `vertices` holds the coordinates of 3 to 8 vertices, `x0, y0, x1, y1`, convex and counter-clockwise; `outline` those of 3 vertices or more, concave or not, counter-clockwise; `parts` an array of 1 object or more, each with a shape among the first three and its place `x`, `y` (meters, `0`) and `angle` (degrees, `0`) |
| | `density` | kg/m², `0` or more, positive for a dynamic body; `1` |
| | `friction`, `restitution` | `0` or more; `0.6`, `0` |
| | `linearDamping`, `angularDamping` | per second, `0` or more; `0` |
| | `gravityScale` | a factor; `1` |
| | `fixedRotation`, `trigger`, `swept`, `sleeping` | `false` |
| | `layer`, `mask` | bits; `1`, every layer |
| | `angle`, `angularVelocity` | degrees, degrees per second, counter-clockwise; `0` |
| | `velocityX`, `velocityY` | meters per second; `0` |
| `lionengine:track-rider` | `gravity`, `gripSpeed` | meters per second squared, meters per second from `0`; `0` |

## Lifecycle and threads

- A schema is built at startup and does not change once closed: any thread reads it, a loading worker included.
- `read` runs on the thread that reads the definition and keeps no reference to the configuration. Nothing is read per frame.

## Platforms

Shared code, the same on Android; no reflection.

## Editor impact

This page is what the editor reads: a new parameter of a factory or of a format is seen by the inspectors, the checks and the JSON Schemas with no code in the editor.

## Tests

- `SchemaTest`, `RegistrySchemaTest`, `FormatHeaderTest`, `ParameterTest`, `ParameterMapTest`, `ParameterConstraintTest`, `ParameterUnionTest`, `ParameterLengthTest`, `ParameterValueTest`, `ParameterWriteTest`, `AlternativesTest`: each declaration and each refusal with its line, column, path and parameter.
- `SchemaContractTest`: the suite fails on a parameter not read, a value not declared and a default outside its range.
- One binding of the suite per module that reads a definition file (`TraitsSchemaContractTest`, `SheetSchemaContractTest`, `LevelSchemaContractTest` and the others), and `SchemaExampleTest`.

## Not done

- The strings files (`lionengine.strings`) have no schema: their keys are data.
- The files of other tools (Tiled, LDtk, Aseprite) have none: their importers read them.
- The suite writes a list of equal numbers, so a factory that checks its elements together, such as the polygon of a rigid body, binds a wrapper that accepts that refusal.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 410
-->
