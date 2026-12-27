# Core foundation

The building blocks without dependency that every module uses: the log, the strict JSON reader, the typed reading of definition files, the registry of types, the random source, the angles, the small operations on values and the argument checks.

- State: Available
- Modules: `core`
- Requirements: `REQ-CORE-006`, `REQ-CORE-007`, `REQ-DEF-001` to `REQ-DEF-003`, `REQ-RT-007`, `REQ-DET-003`
- Decision records (the reasons, opened by number): ADR-0020, ADR-0028, ADR-0031, ADR-0032, ADR-0037, ADR-0078, ADR-0292, ADR-0458, ADR-0471, ADR-0482, ADR-0485, ADR-0488, ADR-0528

## What it does

- Logs without allocating for a disabled level.
- Reads a JSON file and says each mistake with its file, line, column and path.
- Creates an object from an identifier and its parameters, without reflection.
- Gives the same random numbers and the same sines on every platform.
- Goes from a value to another, toward a target or around a period with the same bits everywhere.

Elsewhere in `core`: the threads and the loop ([`game-loop.md`](game-loop.md)), the parameter schemas ([`parameter-schemas.md`](parameter-schemas.md)), timers, tweens and easing ([`timing-and-tweens.md`](timing-and-tweens.md)), state machines ([`game-ai.md`](game-ai.md)), texts ([`localization.md`](localization.md)).

## Rules

### Log

- Levels `ERROR`, `WARNING`, `INFO`, `DEBUG`. `setLevel` gives the least severe enabled one, `WARNING` by default; `isEnabled(level)` tells whether one is.
- A message is a constant text, with one or two numbers, a text or an exception; the argument follows a space.
- A `LogSink` receives the enabled messages only, in a buffer the log uses again: a sink that keeps it copies it. The default one writes to `System.err`. The log is an object given to who needs it, never a singleton.

### JSON reader

- RFC 8259 only, UTF-8; a byte-order mark at the start is skipped.
- Refused: a key twice, a comment, a trailing comma, `NaN` and `Infinity`, a wrong escape, the escape of a lone surrogate, a raw control character, an unterminated value, content after the root, invalid UTF-8.
- An integer without fraction nor exponent that fits a `long` is a `long`; any other number is a `double`, refused when it is infinite.
- The members keep the order of the document.
- Limits, given to the constructor: 16 MiB per document, a depth of 64, 1,048,576 characters per string.
- An error is a `DefinitionException`: `Duplicate key (hero.json:3:5, $.animations.walk.frames[3])`. Lines and columns count from 1, in UTF-16 characters; a line ends with a line feed, a carriage return, or both. A key that is no ASCII identifier is written `['name']`.

### Definition files

- `"format"` names the format, `"version"` counts from 1: a loader refuses another format and a later version. A format with a schema declares both with `Schema.header(format, maxVersion)`. The two messages are the same for every format.
- `Configuration` reads the members of one object by name, with or without a default. A missing value, a wrong type or a number out of range is a `DefinitionException` that names the parameter, and the identifier when a registry creates.
- A member nobody read, but `"comment"`, is an error: `Unknown field`. `checkAllRead()` tells it, the child objects included.
- `createError(name, message)` makes the error of a check of the reader, at the place of the member.

### Registry

- An identifier is `namespace:name`, each part `[a-z][a-z0-9_-]*` (`RegistryIds`); that of the engine is `lionengine`.
- `register(id[, schema], factory)` at the start; an invalid or used identifier is a `DefinitionException`.
- `create(id, configuration)` refuses an unknown identifier at the place of the configuration, calls the factory, then checks that every member was read.
- Several registries may live together.

### Random source

- `RandomSource`: xoshiro256\*\*, its state filled from a `long` seed by SplitMix64; integer operations only, so the same numbers everywhere. `reseed(seed)` starts again. `RandomSource.mix64(value)`, the output function of SplitMix64, turns an index, a cell or a seed combined with them into a stable number, without a generator: a bijection of the 64-bit values, `0` giving `0`, whose numbers never change between versions or platforms. It allocates nothing, runs on any thread, and is not meant for security (ADR-0534).
- `nextInt(bound)` is in `[0, bound)` without bias (multiply and reject of Lemire); `nextInt(min, max)` includes both ends.
- `nextDouble()` is in `[0, 1)`, from the high 53 bits; `nextDouble(min, max)` in the range. `nextBoolean()` is the highest bit.

### Values

- `Values.lerp(from, to, part)` is `from + (to - from) * part`: exactly `from` at `0`. At `1` it may miss `to` by the rounding of the difference: compare the part with `1`, not the result with `to`. A part outside `[0, 1]` goes on along the same line.
- `Values.approach(value, target, step)` moves a value toward a target, on either side, by a step at most, and gives the target to the bit once the step reaches it.
- `Values.wrap(value, period)` brings a value back into `[0, period)`: `-1` in a period of `10` is `9`. A value whose rest is rounded to the period gives `0`, as one that cannot be computed: a value or a period that is not finite, or a period of `0`.
- They check no argument, because they run in loops: `lerp` and `approach` give `NaN` for a `NaN`. They allocate nothing, on any thread.

### Angles and checks

- `Angles.sin`, `cos` and `normalize` take degrees and give the bits of `StrictMath`, without allocation; `EighthTurn` does it for radians.
- `Checks` holds the argument checks of the engine, one form of message each: `<name> must not be null`, `must be finite: `, `must be positive: `, `must be finite and positive: `, `must not be negative: `, `must be finite and not negative: `, `must be in [0, 1]: `, then the value.

## API

Module `core`; signatures: [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt). Examples: `DefinitionExample` (a definition read, an object created by a registry), `RandomExample`, `ValuesExample` (a gauge that follows a life, a cloud around the sky).

| Type | Role |
|---|---|
| `Log`, `LogLevel`, `LogSink` | log |
| `JsonReader`, `JsonValue`, `JsonObject`, `JsonArray`, `JsonWriter` | JSON |
| `Configuration`, `FormatHeader`, `DefinitionException` | definition files |
| `Registry`, `RegistryFactory`, `RegistryIds` | registry |
| `RandomSource`, `Angles`, `EighthTurn`, `Values`, `Checks` | numbers and checks |

## Lifecycle and threads

A `JsonReader` and the parsed values are immutable, readable from any thread: a file may be read on a loading worker. The other types belong to one thread.

## Platforms

Pure Java, the same on Android.

## Editor impact

The schemas given to a registry and to a format are what the editor reads ([`parameter-schemas.md`](parameter-schemas.md)); a message of `Checks` is what it shows for a refused argument.

## Tests

In `core`: `LogTest`, `JsonReaderTest`, `JsonWriterTest`, `JsonValueTest`, `ConfigurationTest`, `FormatHeaderTest`, `RegistryTest`, `RegistryIdsTest`, `RandomSourceTest` (the published outputs of both algorithms, the pinned numbers of `mix64`), `AnglesTest` (the bits of `StrictMath`), `ValuesTest` (the bits of the formula, the target reached, both edges of a period), `ChecksTest`. `ValuesExampleTest` in `examples`.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 30
-->
