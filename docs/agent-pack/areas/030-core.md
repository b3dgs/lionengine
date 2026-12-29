# Core

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Read a definition file and register a data-driven type

- Module: `core`
- Types: `JsonReader`, `JsonValue`, `JsonObject`, `JsonArray`, `Configuration`, `Registry<T>`, `RegistryFactory<T>`, `DefinitionException`
- Example: `DefinitionExample`
- Since: 11.0.0

Strict JSON from bytes or characters (the caller opens the file); `checkFormat` for `format` and `version` of a file without schema (`Schema.header` with one); ids `namespace:name`; every member read except `comment`; errors give file, line, column, JSON path, id and parameter (REQ-DEF-001 to REQ-DEF-003, REQ-RT-007)

## Declare the parameters of a data-driven type once, for its factory, its checks and an editor

- Module: `core`
- Types: `Schema`, `Parameter<T>`, `ParameterBuilder<T>`, `Alternatives`, `Unit`, `FormatHeader`, `Registry<T>`
- Example: `SchemaExample`
- Since: 11.0.0

A factory declares each parameter once, as a constant: `static final Parameter<Double> REACH = SCHEMA.real("reach").description("Reach of a swing.").unit(Unit.METERS).min(0.0).max(3.0).defaultValue(1.0)`. Types: `integer`, `longInteger`, `real`, `bool`, `text`, `choice(name, values...)`, `resourceKey`, `registryId`, `color` (`#RRGGBB` or `#AARRGGBB`, read as `0xAARRGGBB`), `object(name, schema)`, each then `list()` for a list of that type, or `map(keys, choices...)` for a map whose keys are data (`Parameter.Type.TEXT`, `REGISTRY_ID` or `CHOICE` with the accepted keys; read as an unmodifiable `Map` in file order, `getKey()` describing the key; `registeredObject(name).map(Parameter.Type.REGISTRY_ID)` for the parameter objects of registered ids, ADR-0338); a description is required; `unit` (a `Unit`: `PIXELS_PER_SECOND` for a speed on the screen, ADR-0355), `min` and `max` (inclusive), `step` (the increment an editor offers, never a check), `basic()`, `playerEditable(labelKey)`; `defaultValue(v)` or `required()` ends the declaration. `registry.register(id, schema, factory)` closes the schema, and a holder that publishes a schema without a registry closes it with `close()` (idempotent, nested objects included; a later declaration throws `IllegalStateException`, ADR-0342); the factory reads `REACH.readDouble(configuration)` (`read`, `readInt`, `readLong`, `readBoolean`): the default of a missing member, a `DefinitionException` with file, line, path, id and parameter for a missing required member, a wrong type, a value out of range or not in the list; an unread member stays an error. Members that exclude each other form a group: `SCHEMA.alternatives("shape").description(...).alternative("circle", RADIUS).alternative("box", WIDTH, HEIGHT).required()` (or `optional()`); `SHAPE.read(configuration)` gives the index of the alternative present, refusing two or none, then the factory reads its members only (ADR-0338). The header of a file format of the game is declared once, first in the schema of its root: `static final FormatHeader HEADER = SCHEMA.header("game.armory", 2)`, then `HEADER.read(file)` checks `format` and `version`, with the messages of `Configuration.checkFormat`, and gives the version (ADR-0471). Constraints (ADR-0339): `minCount(n)`, `maxCount(n)` and `sameCount(OTHER_LIST)` on a list; `orRange()` for a number or `[min, max]`, read as a list of two numbers; `opaque()` for a `#RRGGBB` color; `notBelow(OTHER)` for a number not below another of the same object; `skipComment()` on a map, and `Parameter.Type.COLOR` as its key kind (keys given as `#AARRGGBB`); `dottedNames()` on a nested object (errors name `group.member`); `optional()` ends a declaration without default, `isPresent(configuration)` telling a written member from a missing one. Unions and text lengths (ADR-0340): `SCHEMA.union("value", SCHEMA.real("value").form(), SCHEMA.text("value").form())` declares a value of one of several forms told apart by the JSON kind of the value (a number, a string, a boolean, an object, an array), read by its form, `getForms()` and `formOf(value)` telling which; `minLength(n)` and `maxLength(n)` on a text, a resource key or a registry id (`minLength(1)`: not empty). A free JSON value (ADR-0346): `SCHEMA.value("payload").description(...).required()` (or `optional()`; no default) declares a member of any JSON value, read as the `JsonValue` written (`JsonNull` for a written `null`), type `Parameter.Type.VALUE`, its own members not reported as unread; it may be a list or the value of a map, not a form of a union. `getIds()` and `getSchema(id)` give an editor the fields of each id; the `SchemaContract` of the `core` test JAR checks that the factories of a registry read every declared parameter and nothing else, and that each range holds its default. For a file the game writes too, such as its settings (`SaveOnBackgroundExample`): `LEVEL.write(writer, value)` writes the member in the object open in a `JsonWriter`, refusing what the read would refuse before it writes, and `LEVEL.readOr(configuration, fallback, log)` gives the fallback with one warning for a member that is refused or missing though required, the rest of the file being kept; do not call `checkAllRead()` in a lenient read (REQ-EDIT-002, REQ-SAVE-006, ADR-0331, ADR-0481)

## Write a JSON document, such as a save file, or change one member of a document read

- Module: `core`
- Types: `JsonWriter`, `JsonValue`, `JsonObject`
- Example: `JsonWriterExample`
- Since: 11.0.0

Streaming, no tree: `beginObject()`, `name(n)` then a value for each member, `endObject()`; `beginArray()`, values, `endArray()`; `value(long)` (an `int` too), `value(double)`, `value(boolean)`, `value(String)`, `nullValue()`, `value(JsonValue)` for a value read before (ADR-0458), each returning the writer; `JsonValue.of(value)` makes one from a `long`, a `double`, a `boolean` or a text, so `writer.value(settings.with("musicVolume", JsonValue.of(0.5)))` writes a document with one member changed, the others kept (ADR-0471); `toBytes()` gives the finished document (UTF-8, two-space layout, final `\n`) as a new array; `JsonWriter.compact()` creates a writer that puts the document on one line without its final `\n`, for a message of a protocol (`JsonWriterExample.toMessage`, ADR-0480); `reset()` to write the next one with the same buffer. Refuses what `JsonReader` refuses (`NaN`, infinities, lone surrogates, duplicate names, the default depth, string and document limits) and misuse (`IllegalStateException`); a refused call writes nothing. Save files start with `format` and `version` (`Configuration.FORMAT`, `Configuration.VERSION`), enums by name; read them back with `JsonReader` and `checkFormat`. One thread at a time; a reset writer allocates nothing but for a `double` (REQ-SAVE-001, ADR-0190)

## Log messages

- Module: `core`
- Types: `Log`, `LogLevel`, `LogSink`
- Example: `DefinitionExample`
- Since: 11.0.0

An instance, never static; level `WARNING` and `System.err` by default; constant messages with a primitive or a text argument; a disabled level allocates nothing; a platform installs its own sink (REQ-CORE-006)

## Move a value over time along an easing curve (a slide, a fade, a pulse)

- Module: `core`
- Types: `Tween`, `Easing`
- Example: `TweenExample`
- Since: 11.0.0

A plain object owned by the game, runtime thread only: `new Tween(from, to, seconds, Easing.QUAD_OUT)`, then `update(stepSeconds)` in each update step and `getValue()`; exactly `to` once `isFinished()`, the time beyond the end in `getOverflow()`, never carried; a zero duration finishes at the first update; `restart(...)` reuses the object without allocation; a negative or not finite argument, a `null` curve throw `IllegalArgumentException`; no callback, no clock. `Easing.apply(t)` for `t` in [0, 1]: 11 curves, `0` to `0` and `1` to `1`, `BACK_OUT` overshoots above `1`, `BOUNCE_OUT` bounces below `1` (ADR-0194)

## Chain moves of one or several values: a banner that comes, stays and goes, a pulse without end

- Module: `core`
- Types: `TweenSequence`, `TweenSequenceBuilder`
- Example: `TweenSequenceExample`
- Since: 11.0.0

`new TweenSequenceBuilder(start)` makes the track `0`, `track(start)` another one and returns its index; `to(value, seconds, easing)` or `to(track, value, seconds, easing)` adds a step, `with(track, value, seconds, easing)` a move in the same step, `hold(seconds)` a step that waits; `rounds(n)` or `loop()`; `build()`. Then `update(stepSeconds)` in each update step, which returns the number of steps that ended, and `getValue()` or `getValue(track)`; `getStep()` is the step that runs, the number of steps once `isFinished()`; `getRound()`; the time left by a step goes to the next one; `restart()` plays it again, from the values of `setStart(track, value)`; no callback, no clock, no allocation once built (REQ-TWEEN-004, ADR-0586)

## Follow a value smoothly, go around a period, draw between two steps, mix two colors: the small operations of a game

- Module: `core`, `graphics`
- Types: `Values`, `Argb`
- Example: `ValuesExample`
- Since: 11.0.0

`shown = Values.approach(shown, target, speed * seconds)` at each step: never past the target, which it reaches to the bit, so `shown == target` tells the end; `Values.wrap(x, period)` in `[0, period)`, a negative `x` included (`-1` in `10` is `9`), `0` when it cannot be computed; `Values.lerp(previous, shown, alpha)` in the frame, `from + (to - from) * part`, which may miss `to` by a rounding at `1`: compare the part with `1`; `Argb.OPAQUE | Argb.mix(from, to, weight)` for a color between two, the weight brought back into `[0, 1]`, the alphas ignored; no argument checked in `Values`, no allocation; for a move with a duration and a curve use `Tween` (REQ-CORE-007, ADR-0528)

## Compute a sine or a cosine that is the same on every platform and never allocates

- Module: `core`
- Types: `Angles`, `EighthTurn`
- Example: `RopeBridgeExample` (a point of a turned plank), `RasterEffectsExample` (the functions by eighth of a turn: the swings of its camera, tide and hero)
- Since: 11.0.0

`Angles.sin(degrees)` and `Angles.cos(degrees)` for any angle in degrees, `Angles.normalize(degrees)` in `[0, 360)` (ADR-0461), the sine and the cosine with the bits of `StrictMath` for the angle within an eighth of a turn (ADR-0471); under them, `EighthTurn.sin(radians)` and `EighthTurn.cos(radians)` for an angle of a magnitude of at most a quarter of pi (up to `0x1.921fbffffffffp-1`): the bits of `StrictMath.sin` and `cos`, without the array `StrictMath` may allocate at each call on the JDK (ADR-0292). Reduce a larger angle first by the symmetries of the circle, which is exact: a quarter turn swaps the sine and the cosine, a half turn changes their signs. A larger angle, an infinite one or a value that is not a number throws `IllegalArgumentException`. `Easing.SINE_IN_OUT` uses `EighthTurn`; the particles, the water, `LineScroll.wave`, the tracks and the wander of `Steering` use `Angles`

## Wait, repeat or gate an ability in simulated time (a delay, a spawner, a cooldown)

- Module: `core`
- Types: `Timer`
- Example: `TimerExample`
- Since: 11.0.0

A plain object owned by the game, runtime thread only: `timer.start(seconds)` or `timer.startRepeating(periodSeconds)`, then `update(stepSeconds)` in each update step, which returns the number of fires of the step; a repeating timer fed 3.5 periods fires 3 times and keeps 0.5 (the catch-up rule of the loop, ADR-0017), a one-shot timer fires once then stops (a cooldown is read with `isRunning()`); `getRemaining()`, `stop()`; a stopped or finished timer fires nothing; a zero, negative or not finite period, a negative or not finite step throw `IllegalArgumentException`; no callback, no clock, no allocation after construction (ADR-0194)

## Drive the behavior of an object by states (a guard that patrols, chases, attacks and gives up; a character's idle, run and jump)

- Module: `core`
- Types: `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack`
- Example: `StateMachineExample`
- Since: 11.0.0

One machine per kind of object, immutable, shared: `new StateMachineBuilder<Mode, Context>(Mode.class)`, `handler(state, handler)` (a `StateHandler` with `enter`, `update` returning the state to have, and `exit`, each a no-op by default), `allow(from, to)` or `allowAll()` (re-entry only by `allow(state, state)`), `build()`; one `StateTrack` per object, in the game's trait, `clear()` when it is recycled; `start(track, context, initial)`, then `update(track, context, stepSeconds)` once per step in a system of the decision band, `request(track, next)` from a listener or another system; at most one change per update, a pending request first, `exit` before `enter`, the time in the state with `getTime()`, the entry of the last call with `isEntered()`; a change not allowed throws `IllegalStateException` and changes nothing; runtime thread only, `start`, `update` and `request` allocate nothing (ADR-0230, ADR-0235).

## Share a behavior between several states: ground states that all jump, air states that all fall

- Module: `core`
- Types: `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack`
- Example: `NestedStatesExample`
- Since: 11.0.0

`builder.nest(Move.GROUND, Move.IDLE).nest(Move.GROUND, Move.RUN)`: `GROUND` holds the two others, the first one nested is entered by a start, a change or a request that names `GROUND`; `track.getState()` is always a state that holds no other, `machine.isIn(track, Move.GROUND)` tells whether it is in a holder and `machine.getTime(track, Move.GROUND)` since when; the handler of a holder is updated before those of the states in it and a state it returns wins, `track.getState()` or itself to stay; `allow(Move.GROUND, Move.AIR)` allows it from every state in `GROUND`; a change exits from the innermost and enters from the outermost, the holders kept are not called; there are no behavior trees (REQ-FSM-002, ADR-0588)

## Show the texts of the game in the player's language, with plural forms and placeholders

- Module: `core`, `resources`
- Types: `StringTable`, `StringTableBuilder`, `PluralRule`, `PluralCategory`, `StringTableLoader`
- Example: `LocalizationExample`
- Since: 11.0.0

One file per language, keys of the game's choice (`strings/fr.json`): `"format": "lionengine.strings"`, `"version": 1`, `"language": "fr"`, `"strings": {"menu.start": "Commencer", "hud.score": "Score : {0}", "hud.lives": {"one": "{n} vie", "other": "{n} vies"}}`; load with `new StringTableLoader(resources).load(key)` (the built-in rule of the language, `PluralRule.forLanguage`) or `load(key, rule)` for a language the engine has no rule for; `fr.withFallback(en)` reads the keys French lacks from English; in one call, `load("strings", "en", language)` gives the table of the language over the reference one, the reference alone when the language has no file (ADR-0457). Each frame: `table.append(builder, "hud.score", score)` and `table.appendPlural(builder, "hud.lives", lives)` into a `StringBuilder` the game keeps (no allocation with an argument array kept), drawn by `BitmapFont`; `get(key)` and `getPlural(key, count)` return the stored text. `{0}` to `{9}` arguments, `{n}` the count, `{{` and `}}` braces; an unknown key throws `IllegalArgumentException`; `fr.findProblems(en)` in a game test lists what a translation has wrong, empty when nothing: a key it lacks, the other kind of entry, placeholders that differ (ADR-0458). The game chooses the language (`Locale.getDefault().getLanguage()` or its settings). Any thread may read a table (REQ-L10N-001 to REQ-L10N-003, ADR-0200)

## Draw reproducible random numbers

- Module: `core`
- Types: `RandomSource`
- Example: `RandomExample`
- Since: 11.0.0

Same seed, same values on every platform; `nextInt(bound)` without bias, `nextInt(min, max)` both bounds included, `nextDouble(min, max)`; `reseed(seed)` restarts in place; `RandomSource.mix64(value)` turns an index or a cell into a stable number without a generator, the same in every version and on every platform (ADR-0534); simulation code uses the world's generator only (`World.getRandomSource()`, REQ-DET-003)

## Check a registry id or a name given by a player, a file or a network peer

- Module: `core`
- Types: `RegistryIds`
- Example: *(no example: the engine checks the ids it is given)*
- Since: 11.0.0

`RegistryIds.isValid(id)` for `namespace:name`, each part a lower-case letter then lower-case letters, digits, `_` or `-`; `RegistryIds.isValidName(name)` for one part, such as a game id of a storage; both answer `false` for `null` and allocate nothing; a limit of length is the caller's (REQ-DEF-003, ADR-0458, ADR-0471)

## Sort the targets, the objects or the identifiers of a step without allocating

- Module: `core`
- Types: `Sorts`
- Example: `SortsExample`
- Since: 11.0.0

`Sorts.sort(values, count)` sorts the first `count` values of a `long[]` the game keeps, ascending, in place; to order something else than numbers, put the key in the high bits of each value and the index in the low ones (`Math.round(distance * 1000.0) << 32 | index`), so equal keys keep the order of their indices; outside the path of a step, `Arrays.sort` is faster (REQ-PERF-001, ADR-0463)

## Check the arguments of a method: not `null`, finite, positive, not negative, in `[0, 1]`

- Module: `core`
- Types: `Checks`
- Example: *(no example yet: the engine checks its own arguments with it)*
- Since: 11.0.0

`Checks.notNull(value, "Camera")`, `finite(value, name)`, `positive(value, name)` and `notNegative(value, name)` for an `int` or a `double`, `unit(value, name)` for `[0, 1]`; each returns the value, or throws an `IllegalArgumentException` such as `Camera must not be null` or `Capacity must be positive: 0`; `finite(x, y, name)` and `positive(width, height, name)` check a pair. The name is a constant: a check that passes then allocates nothing, at each step or frame too (REQ-PERF-001, ADR-0482)
