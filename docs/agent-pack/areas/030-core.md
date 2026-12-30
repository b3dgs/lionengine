# Core

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Read a definition file and register a data-driven type

- Module: `core`
- Types: `JsonReader`, `JsonValue`, `JsonObject`, `JsonArray`, `Configuration`, `Registry<T>`, `RegistryFactory<T>`, `DefinitionException`
- Example: `DefinitionExample`
- Since: 11.0.0

Strict JSON from bytes or characters (the caller opens the file); `checkFormat` for `format` and `version` of a file without schema (`Schema.header` with one); ids `namespace:name`; every member read except `comment`; errors give file, line, column, JSON path, id and parameter

## Declare the parameters of a data-driven type once, for its factory, its checks and an editor

- Module: `core`
- Types: `Schema`, `Parameter<T>`, `ParameterBuilder<T>`, `Alternatives`, `Unit`, `FormatHeader`, `Registry<T>`
- Example: `SchemaExample`
- Since: 11.0.0

Declare each parameter once, as a constant: `static final Parameter<Double> REACH = SCHEMA.real("reach").description("Reach of a swing.").unit(Unit.METERS).min(0.0).max(3.0).defaultValue(1.0)`. Types: `integer`, `longInteger`, `real`, `bool`, `text`, `choice(name, values...)`, `resourceKey`, `registryId`, `color`, `object(name, schema)`, `value` (any JSON), `union(name, forms...)`; each then `list()` or `map(keys, choices...)`. A description is required; `defaultValue(v)`, `required()` or `optional()` ends the declaration. Checks: `min`, `max`, `minCount`, `maxCount`, `sameCount`, `notBelow`, `minLength`, `maxLength`, `opaque`, `orRange()`. For editors: `unit`, `step`, `basic()`, `playerEditable(labelKey)`. Members that exclude each other: `SCHEMA.alternatives("shape").alternative("circle", RADIUS).alternative("box", WIDTH, HEIGHT)`, `SHAPE.read(configuration)` giving the index present. `registry.register(id, schema, factory)` closes the schema (`close()` without a registry). The factory reads `REACH.readDouble(configuration)` (`read`, `readInt`, `readLong`, `readBoolean`): the default, or a `DefinitionException` at its place; a member nobody reads is an error. A file format of the game: `HEADER = SCHEMA.header("game.armory", 2)`, then `HEADER.read(file)` gives the version. For a file the game writes too: `LEVEL.write(writer, value)`, and `LEVEL.readOr(configuration, fallback, log)`, lenient, without `checkAllRead()`. Test a registry with `SchemaContract` of the `core` test JAR

## Write a JSON document, such as a save file, or change one member of a document read

- Module: `core`
- Types: `JsonWriter`, `JsonValue`, `JsonObject`
- Example: `JsonWriterExample`
- Since: 11.0.0

Streaming, without a tree: `beginObject()`, `name(n)` then a value for each member, `endObject()`; `beginArray()`, `endArray()`; `value(...)` of a `long`, a `double`, a `boolean`, a text or a `JsonValue`, `nullValue()`; `toBytes()` gives the document, `reset()` starts the next one with the same buffer. `JsonWriter.compact()` writes on one line, for a message. `writer.value(settings.with("musicVolume", JsonValue.of(0.5)))` writes a document read before with one member changed. It refuses what `JsonReader` refuses (`NaN`, infinities, duplicate names) and a misuse, writing nothing. Start a save file with `format` and `version` (`Configuration.FORMAT`, `Configuration.VERSION`), and read it back with `JsonReader` and `checkFormat`

## Log messages

- Module: `core`
- Types: `Log`, `LogLevel`, `LogSink`
- Example: `DefinitionExample`
- Since: 11.0.0

An instance, never static; level `WARNING` and `System.err` by default; constant messages with a primitive or a text argument; a disabled level allocates nothing; a platform installs its own sink

## Move a value over time along an easing curve (a slide, a fade, a pulse)

- Module: `core`
- Types: `Tween`, `Easing`
- Example: `TweenExample`
- Since: 11.0.0

A plain object owned by the game, runtime thread only: `new Tween(from, to, seconds, Easing.QUAD_OUT)`, then `update(stepSeconds)` in each update step and `getValue()`; exactly `to` once `isFinished()`, the time beyond the end in `getOverflow()`, never carried; a zero duration finishes at the first update; `restart(...)` reuses the object without allocation; a negative or not finite argument, a `null` curve throw `IllegalArgumentException`; no callback, no clock. `Easing.apply(t)` for `t` in [0, 1]: 11 curves, `0` to `0` and `1` to `1`, `BACK_OUT` overshoots above `1`, `BOUNCE_OUT` bounces below `1`

## Chain moves of one or several values: a banner that comes, stays and goes, a pulse without end

- Module: `core`
- Types: `TweenSequence`, `TweenSequenceBuilder`
- Example: `TweenSequenceExample`
- Since: 11.0.0

`new TweenSequenceBuilder(start)` makes the track `0`, `track(start)` another one and returns its index; `to(value, seconds, easing)` or `to(track, value, seconds, easing)` adds a step, `with(track, value, seconds, easing)` a move in the same step, `hold(seconds)` a step that waits; `rounds(n)` or `loop()`; `build()`. Then `update(stepSeconds)` in each update step, which returns the number of steps that ended, and `getValue()` or `getValue(track)`; `getStep()` is the step that runs, the number of steps once `isFinished()`; `getRound()`; the time left by a step goes to the next one; `restart()` plays it again, from the values of `setStart(track, value)`; no callback, no clock, no allocation once built

## Follow a value smoothly, go around a period, draw between two steps, mix two colors: the small operations of a game

- Module: `core`, `graphics`
- Types: `Values`, `Argb`
- Example: `ValuesExample`
- Since: 11.0.0

`shown = Values.approach(shown, target, speed * seconds)` at each step: never past the target, which it reaches to the bit, so `shown == target` tells the end; `Values.wrap(x, period)` in `[0, period)`, a negative `x` included (`-1` in `10` is `9`), `0` when it cannot be computed; `Values.lerp(previous, shown, alpha)` in the frame, `from + (to - from) * part`, which may miss `to` by a rounding at `1`: compare the part with `1`; `Argb.OPAQUE | Argb.mix(from, to, weight)` for a color between two, the weight brought back into `[0, 1]`, the alphas ignored; no argument checked in `Values`, no allocation; for a move with a duration and a curve use `Tween`

## Compute a sine or a cosine that is the same on every platform and never allocates

- Module: `core`
- Types: `Angles`, `EighthTurn`
- Example: `RopeBridgeExample` (a point of a turned plank), `RasterEffectsExample` (the functions by eighth of a turn: the swings of its camera, tide and hero)
- Since: 11.0.0

`Angles.sin(degrees)`, `Angles.cos(degrees)` for any angle, `Angles.normalize(degrees)` in `[0, 360)`. Under them, `EighthTurn.sin(radians)` and `EighthTurn.cos(radians)` for a magnitude of at most a quarter of pi, a larger one being an `IllegalArgumentException`: they give the bits of `StrictMath`, which may allocate at each call on the JDK

## Wait, repeat or gate an ability in simulated time (a delay, a spawner, a cooldown)

- Module: `core`
- Types: `Timer`
- Example: `TimerExample`
- Since: 11.0.0

A plain object owned by the game, runtime thread only: `timer.start(seconds)` or `timer.startRepeating(periodSeconds)`, then `update(stepSeconds)` in each update step, which returns the number of fires of the step; a repeating timer fed 3.5 periods fires 3 times and keeps 0.5 (the catch-up rule of the loop), a one-shot timer fires once then stops (a cooldown is read with `isRunning()`); `getRemaining()`, `stop()`; a stopped or finished timer fires nothing; a zero, negative or not finite period, a negative or not finite step throw `IllegalArgumentException`; no callback, no clock, no allocation after construction

## Drive the behavior of an object by states (a guard that patrols, chases, attacks and gives up; a character's idle, run and jump)

- Module: `core`
- Types: `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack`
- Example: `StateMachineExample`
- Since: 11.0.0

One machine per kind of object, immutable, shared: `new StateMachineBuilder<Mode, Context>(Mode.class)`, `handler(state, handler)` (a `StateHandler` with `enter`, `update` returning the state to have, and `exit`), `allow(from, to)` or `allowAll()` (re-entry only by `allow(state, state)`), `build()`. One `StateTrack` per object, in the game's trait, `clear()` when it is recycled. `start(track, context, initial)`, then `update(track, context, stepSeconds)` once per step in a system between slots 1000 and 2000; `request(track, next)` from elsewhere. At most one change per update, a pending request first, `exit` before `enter`; `getTime()` in the state, `isEntered()`. A change not allowed throws `IllegalStateException` and changes nothing

## Share a behavior between several states: ground states that all jump, air states that all fall

- Module: `core`
- Types: `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack`
- Example: `NestedStatesExample`
- Since: 11.0.0

`builder.nest(Move.GROUND, Move.IDLE).nest(Move.GROUND, Move.RUN)`: `GROUND` holds the two others, the first one nested is entered by a start, a change or a request that names `GROUND`; `track.getState()` is always a state that holds no other, `machine.isIn(track, Move.GROUND)` tells whether it is in a holder and `machine.getTime(track, Move.GROUND)` since when; the handler of a holder is updated before those of the states in it and a state it returns wins, `track.getState()` or itself to stay; `allow(Move.GROUND, Move.AIR)` allows it from every state in `GROUND`; a change exits from the innermost and enters from the outermost, the holders kept are not called; there are no behavior trees

## Show the texts of the game in the player's language, with plural forms and placeholders

- Module: `core`, `resources`
- Types: `StringTable`, `StringTableBuilder`, `PluralRule`, `PluralCategory`, `StringTableLoader`
- Example: `LocalizationExample`
- Since: 11.0.0

One file per language (`strings/fr.json`): `"format": "lionengine.strings"`, `"version": 1`, `"language": "fr"`, `"strings": {"menu.start": "Commencer", "hud.score": "Score : {0}", "hud.lives": {"one": "{n} vie", "other": "{n} vies"}}`. `new StringTableLoader(resources).load("strings", "en", language)` gives the table of the language over the reference one, for the keys it lacks, the reference alone when the language has no file; `load(key, rule)` with a `PluralRule` for a language the engine does not know. Each frame `table.append(builder, "hud.score", score)` and `table.appendPlural(builder, "hud.lives", lives)` into a kept `StringBuilder`; `get(key)` returns the stored text. `{0}` to `{9}` are arguments, `{n}` the count, `{{` and `}}` braces; an unknown key throws. In a test, `fr.findProblems(en)` lists the keys and placeholders that differ. The game chooses the language (`Locale.getDefault().getLanguage()` or its settings)

## Draw reproducible random numbers

- Module: `core`
- Types: `RandomSource`
- Example: `RandomExample`
- Since: 11.0.0

Same seed, same values on every platform; `nextInt(bound)` without bias, `nextInt(min, max)` both bounds included, `nextDouble(min, max)`; `reseed(seed)` restarts in place; `RandomSource.mix64(value)` turns an index or a cell into a stable number without a generator, the same in every version and on every platform; simulation code uses the world's generator only (`World.getRandomSource()`)

## Check a registry id or a name given by a player, a file or a network peer

- Module: `core`
- Types: `RegistryIds`
- Example: *(no example: the engine checks the ids it is given)*
- Since: 11.0.0

`RegistryIds.isValid(id)` for `namespace:name`, each part a lower-case letter then lower-case letters, digits, `_` or `-`; `RegistryIds.isValidName(name)` for one part, such as a game id of a storage; both answer `false` for `null` and allocate nothing; a limit of length is the caller's

## Sort the targets, the objects or the identifiers of a step without allocating

- Module: `core`
- Types: `Sorts`
- Example: `SortsExample`
- Since: 11.0.0

`Sorts.sort(values, count)` sorts the first `count` values of a `long[]` the game keeps, ascending, in place; to order something else than numbers, put the key in the high bits of each value and the index in the low ones (`Math.round(distance * 1000.0) << 32 | index`), so equal keys keep the order of their indices; outside the path of a step, `Arrays.sort` is faster

## Check the arguments of a method: not `null`, finite, positive, not negative, in `[0, 1]`

- Module: `core`
- Types: `Checks`
- Example: *(no example yet: the engine checks its own arguments with it)*
- Since: 11.0.0

`Checks.notNull(value, "Camera")`, `finite(value, name)`, `positive(value, name)` and `notNegative(value, name)` for an `int` or a `double`, `unit(value, name)` for `[0, 1]`; each returns the value, or throws an `IllegalArgumentException` such as `Camera must not be null` or `Capacity must be positive: 0`; `finite(x, y, name)` and `positive(width, height, name)` check a pair. The name is a constant: a check that passes then allocates nothing, at each step or frame too
