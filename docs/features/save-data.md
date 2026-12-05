# Feature: save data (settings, save slots and bindings kept between runs)

**Status: VALIDATED** (written on 2026-12-05 from rank 1 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; owner answers of 2026-12-05 to `OQ-207`, the recommended option of each point; [ADR-0189](../decisions/0189-save-data-writable-storage-json-writer-and-save-store.md))

- Owner: project owner
- Roadmap phase: before Phase 6 (the first game needs it; [`../roadmap.md`](../roadmap.md))
- Affected modules: `core` (JSON writer), `resources` (writable contract, save store), `resources-memory`, `resources-file` (writable storage provider), `resources-android` (its root on Android), `showcase`, `android/showcase`, `examples`, `android/verification`
- Requirements: `REQ-SAVE-001` to `REQ-SAVE-007`
- Applicable ADRs: [`ADR-0189`](../decisions/0189-save-data-writable-storage-json-writer-and-save-store.md) (ACCEPTED), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (decision 2: the JSON rules; decision 3: providers read-only by default, "application storage" writable, writing on the runtime thread), [`ADR-0007`](../decisions/0007-resource-convention-keys-release-and-errors.md) (keys, idempotent close, the one resource exception, decoding errors owned by the consumer), [`ADR-0163`](../decisions/0163-whole-file-reads-bindings-loader-and-review-dependency-answers.md) (bounded whole-file reads; `resources` without `core`), [`ADR-0025`](../decisions/0025-filter-implementation-shaders-and-display-settings.md) decision 3 and `REQ-DISPLAY-009` (display settings persistence stays the game's), [`ADR-0146`](../decisions/0146-composition-feature-page-lifecycle-listener-android-background-order-and-batches.md) and [`ADR-0147`](../decisions/0147-lifecycle-listener-android-background-wait-and-background-audio-pause.md) (the lifecycle listener, the 200 ms Android background wait), [`ADR-0045`](../decisions/0045-test-fixtures-with-their-contracts-and-test-support-kit.md) (contract suites in test JARs), [`ADR-0162`](../decisions/0162-android-minimum-api-26.md) (Android API 26 minimum)
- Open questions involved: none open; `OQ-207` (points 1 to 8) resolved on 2026-12-05, option A of each point

## Objective

Let a game keep what the player chose and what the player did between two runs: its settings (options, display, keys), its save slots and its bindings, on the desktop and on Android, behind one contract. Today the resources are read-only in practice (the only writable provider, `MemoryProvider`, forgets everything at exit), `core` reads JSON but cannot write it, and the five showcase games lose their settings at every start.

## Out of scope

Cloud save and synchronization between devices; encryption, signing or obfuscation of a save; migration between save formats beyond the `version` field a game reads (the engine converts nothing); serialization of an inventory, a world or the objects of a scene (the game writes the values it wants; the inventory content stays out of scope `OQ-207` point 8); a settings file defined by the engine for the display (`REQ-DISPLAY-009`, `OQ-207` point 7); writing a `lionengine.bindings` file (the counterpart of `BindingsLoader`: a game keeps its bindings in its own save file, a new question when a game needs the engine format); writing on a worker thread (`OQ-207` point 6); quotas, disk-space checks before a write, and a list of the save slots by date.

## Expected behavior

Every rule below is a point of ADR-0189 (number in brackets); accepted with the owner's answers to `OQ-207`. The point of `OQ-207` behind a rule is named after it.

### JSON writer [2] (`OQ-207` point 2)

- `JsonWriter` in `core`, the counterpart of `JsonReader`: a streaming writer that the game drives value by value (begin and end of an object or an array, a member name, a value), so that no tree of values is built and `JsonValue` keeps its package-private constructors.
- Values: `long` (an `int` is written as a `long`), `double`, `boolean`, string and `null`.
- What it writes is standard JSON (RFC 8259) that the strict reader reads back to equal values: a `long` is read back as `LONG`, a `double` as `DOUBLE` with the same value, members in the order written.
- Refused, nothing written, with `IllegalArgumentException`: a `double` that is `NaN` or infinite; a string or name with a lone surrogate; a string or name longer than `JsonReader.DEFAULT_MAX_STRING_LENGTH` (1 MiB, in characters); a `null` name. Refused with `IllegalStateException`: a name used twice in one object, a value without a name inside an object, a name outside an object, an end that does not match the open object or array, a second root value, a nesting deeper than `JsonReader.DEFAULT_MAX_DEPTH` (64), a document growing past `JsonReader.DEFAULT_MAX_DOCUMENT_SIZE` (16 MiB, in bytes), and asking for the bytes of an unfinished document.
- Output: UTF-8 without a byte-order mark. One layout (agent value, accepted with ADR-0189): two spaces of indentation per level, one member or element per line, `": "` after a member name, `\n` line ends and a final `\n`; an empty object is `{}` and an empty array `[]`.
- Strings: `"` and `\` escaped, `\b`, `\f`, `\n`, `\r` and `\t` for those controls, `\u00XX` with lower-case hexadecimal digits for the other characters below `U+0020`; `/` and every other character written as is, in UTF-8.
- Numbers: a `long` in decimal; a `double` as `Double.toString` gives it (it always has a `.` or an `E`, so the reader reads it back as a `double`; `-0.0` stays `-0.0`).
- The finished document is given as a new byte array owned by the caller; `reset()` empties the writer to write another document with the same buffer. One thread at a time (unlike the reader, the writer has state).

### Save file convention [3] (`OQ-207` point 2)

- A save file written with the engine helpers is one JSON object whose first two members are `"format"` (a text chosen by the game, for example `"showcase.rally.settings"`; the `lionengine.` prefix is kept for engine formats, ADR-0032) and `"version"` (an `int` from 1). Field names are lower camel case and values follow ADR-0032 decision 2 (colors `"#RRGGBB"`, durations in seconds); an enum value is written by its name, never by its ordinal.
- The game reads it with `JsonReader` and the typed configuration; a `version` above the one it supports is refused with a `DefinitionException`, as for a definition file. Converting an older version is the game's code; the engine converts nothing.

### Writable provider contract [4] (`OQ-207` points 1, 3 and 5)

- `ResourceProvider` keeps `isWritable()` and `openWrite(key)`, and gains `list(folder)` and `delete(key)`, as default methods that refuse with `IllegalStateException` (agent: the shape of `openWrite` on a read-only provider), so that the read-only providers (`ClassPathProvider`, `StreamProvider`, `FileProvider`, `AssetProvider`, the archive provider) do not change.
- `list(folder)`: the keys of the resources stored directly in a folder of the key space, `""` for the root (`saves` gives `saves/slot1.json`, never `saves/old/a.json`), sorted by path in ascending `String.compareTo` order, in a new list owned by the caller; a folder that does not exist gives an empty list. A folder follows the key rules (ADR-0007 decision 1). Thread-safe, like reading.
- `delete(key)`: removes the resource; `true` when it existed, `false` otherwise; `ResourceException` `INACCESSIBLE` when it cannot. An emptied folder may stay: folders are not resources. Runtime thread, like writing.
- `openWrite(key)`: the content becomes readable when the stream is first closed and replaces the previous content whole: a reader sees the previous content or the new one, never a mix, and a stream that is never closed changes nothing. A second close has no effect (ADR-0007 decision 4). The stream commits what was written at close, so a game encodes the whole content before it opens the stream (the save store writes whole byte arrays for this reason).
- `MemoryProvider` implements `list` and `delete` (it already replaces content whole at close).
- `Resources` gains the same two calls on its first writable provider, as `openWrite` does (`IllegalStateException` when no provider is writable).

### File storage provider [5] (`OQ-207` points 1, 3 and 4)

- `FileStorageProvider` in `resources-file` (name proposed): a writable provider of the files under a root folder, in `java.io` and `java.nio.file`, the same code on the desktop and on Android. The root is created with its parents when missing; a `null` root, or a root that is not a folder or cannot be created, is an `IllegalArgumentException`. Keys are case-sensitive and never leave the root, as for `FileProvider` (a file that resolves outside the root through a link is refused, `INACCESSIBLE`).
- Atomic replace (`OQ-207` point 3): `openWrite` creates the missing folders of the key and writes to a temporary file beside the target, named `<file name>.part` (agent value, accepted with ADR-0189); at the first close it flushes, forces the content to the device (`FileDescriptor.sync()`), closes, then moves the temporary file onto the target with `Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE)`, which replaces an existing target (a rename in one folder). Any failure (write, sync, move) deletes the temporary file, leaves the target unchanged and throws `ResourceException` `INACCESSIBLE` with the key, from the call that failed. The folder itself is not synchronized (no portable way in Java; agent): after a power loss right after a save, the previous content may come back, never a mix.
- A key whose last segment ends with `.part` is refused by every method with `IllegalArgumentException`; a leftover `.part` file (a stopped process) is never listed nor read, and is replaced by the next write of its key.
- On Windows, a replace fails while a stream of the same key is open for reading: the provider then throws `INACCESSIBLE` and the previous content stays. Readers close their stream before the game writes the same key (the save store does).
- Desktop location (`OQ-207` point 4): a factory gives the provider of the per-user data folder of a game id. The game id follows the namespace rule of ADR-0032 (`[a-z][a-z0-9_-]*`), at most 64 characters, else `IllegalArgumentException`. The folder is `<base>/<game id>`, the base being, by the `os.name` property: starting with `Windows`, the `APPDATA` environment variable, or `<user.home>/AppData/Roaming` when it is unset or empty; starting with `Mac`, `<user.home>/Library/Application Support`; any other system, `XDG_DATA_HOME` when it is set to an absolute path, else `<user.home>/.local/share`. The resolution takes the system name, the environment and the home folder as arguments of a package-private method, so that one test machine checks the three systems. A game may also give its own folder to the constructor.
- Android location (`OQ-207` point 4): `Context.getFilesDir()`, the private files folder of the application, given by a factory of `resources-android` that returns the same provider (the module then depends on `resources-file`); the folder is removed with the application and is not visible to other applications.

### Save store [6] (`OQ-207` points 1, 3 and 5)

- `SaveStore` in `resources` (name proposed): the small save API, built over one writable provider, which it reads and writes alone, so that a packaged file of the same key in another provider never shadows a save; the same provider may also be one of the providers of the game's `Resources`. It deals in bytes only: `resources` stays media-agnostic and without `core` (ADR-0005, ADR-0163); the game encodes with `JsonWriter` and decodes with `JsonReader`.
- `write(key, bytes)`: when the key exists, its current content is first copied to the backup key `<key>.bak` (a whole write through `openWrite`), then the new bytes are written to the key (a whole write). After a stop at any point, the key or its backup holds a complete earlier content. A key ending with `.bak` is refused with `IllegalArgumentException`.
- `read(key, decoder)`: reads the key (whole, at most the read limit), and hands the bytes to the game's decoder; when the key is missing, unreadable, longer than the limit, or its decoder throws a `RuntimeException`, the backup is tried the same way. The decoded value of the first copy that succeeds is returned, and the store tells whether it came from the backup (a query after the read; name reviewed in the batch); a read from the backup does not rewrite the key (the next write does). When neither copy exists: `ResourceException` `MISSING` with the key. When at least one exists and none succeeds: the failure of the key itself is thrown again: `ResourceException` `INACCESSIBLE` when it was unreadable or longer than the limit, the decoder's own exception otherwise (for a JSON save, the `DefinitionException` with the key, line, column and path: corrupt content is a decoding error of the consumer, ADR-0007 decision 5); when only the backup exists, its failure.
- Read limit: 1 MiB per copy by default (agent value, accepted with ADR-0189), set at construction from 1 byte to 16 MiB.
- `list(folder)`: the keys of the provider's list without the `.bak` keys, plus the key of a backup whose key is missing (it can be read), sorted as the provider sorts. `delete(key)`: deletes the key and its backup; `true` when one of them existed.
- Threads (`OQ-207` point 6): every call on the runtime thread, synchronously (ADR-0032 decision 3). A game saves at its own checkpoints (an options menu closed, a level ended, a slot chosen) and when the platform tells it the application goes to the background (`LifecycleListener`, ADR-0146): on Android the platform waits at most 200 ms for that delivery before it parks the loop (ADR-0147), which bounds the time a save may take there.

### Display settings [7] (`OQ-207` point 7)

The engine stores bytes for the game; it still defines no display settings file and no display settings location (ADR-0025 decision 3 and `REQ-DISPLAY-009` unchanged): a game that keeps its screen mode, size or filter writes them in its own save file, as the showcase games will. The per-user folder of point [5] is a place for the game's files, chosen by the game id, not a display settings location.

### The showcase games keep their settings [8]

- Desktop: the per-user folder of the game id `lionengine-showcase`; Android: the files folder of the showcase application. One key per game, `<package>/settings.json` (`rally`, `reef`, `meadow`, `nebula`, `hollow`), through one `SaveStore` with the default limit.
- Content: `"format": "showcase.<package>.settings"`, `"version": 1`, then every option its menus show: the game's own choices (`Settings`), the keys of its `KeySlots`, the display options (`DisplayOptions`: screen mode and size) and the CRT (`CrtOptions`: on or off and its four levels), each enum by its name; the exact members of each game are written in the batch's ADR.
- Read once at the start, before the first menu; saved when the player leaves an options page after a change, and on the background event when something changed since the last save. A missing, unreadable or newer file, or a value the game no longer offers (a size the display lacks, an unknown name), gives the default of that option and a logged warning; the game never stops on it.

### Errors (summary)

A `null` argument: `IllegalArgumentException`, nothing changed. A storage failure: `ResourceException` with the key and `MISSING` or `INACCESSIBLE` (ADR-0007 decision 5). Corrupt content: the decoding error of the game's decoder. A writer misuse: `IllegalStateException`.

## Envisaged APIs / contracts

Names proposed; signatures and Javadoc are written by each batch and reviewed in its pull request.

| Type | Module | Role | Batch |
|---|---|---|---|
| `JsonWriter` | `core` | streaming JSON writer, the counterpart of `JsonReader` | 1 |
| `ResourceProvider.list`, `ResourceProvider.delete` | `resources` | default methods refusing on a read-only provider | 2 |
| `Resources.list`, `Resources.delete` | `resources` | on the first writable provider | 2 |
| `SaveStore` | `resources` | whole writes with a backup, reads with a fallback, slots | 2 |
| `MemoryProvider` (`list`, `delete`) | `resources-memory` | writable in memory, the test double of a storage | 2 |
| `FileStorageProvider` | `resources-file` | writable files with atomic replace; the per-user folder of a game id | 2 |
| an Android factory (name in the batch) | `resources-android` | the provider over `Context.getFilesDir()` | 3 |
| `WritableProviderContract` | `resources` test JAR | contract suite of every writable provider | 2 |

## Batches (order)

`OQ-207` is answered and ADR-0189 is ACCEPTED (2026-12-05): batch 1 may start. Each batch reads this page (the sections named), ADR-0189 (the decisions named) and the files listed; its report ends with the prompt of the next one.

1. **The JSON writer** (`REQ-SAVE-001`). `JsonWriter` in `core`. Depends on: nothing. Read: "Expected behavior" (JSON writer, save file convention); ADR-0189 decisions 2 and 3; ADR-0032 decision 2; `JsonReader`, `JsonParser` (escapes, limits, error texts), `JsonValue`, `JsonNumber` and `JsonReaderTest`; `examples/core/DefinitionExample` and its test. Acceptance: `JsonWriterTest` writes then reads back every value kind (`Long.MIN_VALUE` and `MAX_VALUE`, `0.1`, `-0.0`, `1e300`, `Double.MIN_VALUE`, every escaped control, a supplementary character), checks the exact text of a small document, and each refusal; an allocation test (`AllocationMeasure.steadyState`) of a reset writer writing names, `long` values, booleans and strings reports zero; `JsonWriterExample` writes a settings document and reads it back with `JsonReader`; `api-index.md` entry. Model: Opus, effort `high` (a new public API of `core`).
2. **The writable contract, the save store and the desktop storage** (`REQ-SAVE-002`, `REQ-SAVE-003`, `REQ-SAVE-005`). `ResourceProvider.list` and `delete`, `Resources.list` and `delete`, `MemoryProvider` (`list`, `delete`), `SaveStore`, `FileStorageProvider` with the per-user folder, `WritableProviderContract` in the `resources` test JAR. Depends on: nothing (the example uses batch 1). Read: "Expected behavior" (writable provider contract, file storage provider, save store, errors); ADR-0189 decisions 1, 4 to 6; ADR-0032 decision 3; ADR-0007 decisions 1, 4, 5; `ResourceProvider`, `Resources`, `MemoryProvider`, `FileProvider` and their tests, `ResourceProviderContract`, `FakeResourceProvider`; `examples/resources/ResourcesExample` and its test. Acceptance: `WritableProviderContract` bound by `MemoryProvider` and `FileStorageProvider`; `ResourceProviderContract` checks the refusal of `list` and `delete` by a read-only provider; `FileStorageProviderTest` (atomic replace, leftover `.part`, failed write, per-user folder of the three systems); `SaveStoreTest` (the corrupt-file cases below); `SaveStoreExample` keeps two slots and settings in a folder given by its test; `api-index.md` entries; `contracts.md` and `interfaces.md` updated. Model: Opus, effort `xhigh` (public contract change across three modules, resource ownership, durability).
3. **Android storage** (`REQ-SAVE-004`). The `resources-android` factory over `Context.getFilesDir()` and its dependency on `resources-file`; probes of `Files.move` with `ATOMIC_MOVE` replacing a file and of `FileDescriptor.sync()` in `LibraryProbeTest`; the device test. Depends on: batch 2. Read: "Expected behavior" (file storage provider: Android location); ADR-0189 decision 5; `AssetProvider`, `android/verification` `AssetProviderTest`, `ResourcesTest` and `LibraryProbeTest`; [`../android-compatibility.md`](../android-compatibility.md) sections "Java features and APIs at API 26" and "Android verification job"; the skill's `pitfalls-android.md`. Acceptance: `StorageProviderTest` (name in the batch) binds `WritableProviderContract` over a folder under the files folder on the API 26 emulator, and measures the write of a 64 KiB save with its sync (the median of 10 writes is recorded in `android-compatibility.md`; the test fails above the 200 ms of ADR-0147); the probes pass; `modules.md` gains the `resources-android` → `resources-file` edge. Model: Opus, effort `high` (an Android/DEX check).
4. **The showcase games keep their settings** (`REQ-SAVE-006`, `REQ-SAVE-007`). The five games read and write `<package>/settings.json`; `DisplayOptions`, `CrtOptions` and `KeySlots` give and take their state; the desktop launchers and `ShowcaseActivity` build the storage; a compiled example. Depends on: batches 1 to 3. Read: "Expected behavior" (save file convention, save store, the showcase games keep their settings); ADR-0189 decisions 3, 6 to 8; the five `Settings` classes, `DisplayOptions`, `CrtOptions`, `KeySlots`, `DesktopLauncher`, `ShowcaseActivity`; `composition` `BackgroundAudioPause` (a lifecycle listener registered by a static factory). Acceptance: one headless test per game changes its options, starts the game again over the same `MemoryProvider` and finds them; a corrupt, a newer and a missing file give the defaults; a save happens on leaving an options page and on the background event, never during play (counted on the provider); `SaveOnBackgroundExample` saves a document when its test posts `BACKGROUND` on the headless platform; `engine-features.md` and the game development guide updated. Model: Sonnet, effort `high` (no new engine API, several games and the Android activity).

## Lifecycle and concurrency

A writer, a store and a provider are plain objects owned by the game; nothing is closed but the streams, which belong to the caller and close idempotently. Writing, deleting and every call of the store run on the runtime thread (ADR-0032 decision 3; not checked at run time, as for `MemoryProvider` today); `has`, `open` and `list` of a provider stay thread-safe. Saving on the background event runs in the delivery of that event on the runtime thread, before Android parks the loop (at most 200 ms, ADR-0147).

## Units and Android/DEX compatibility

Sizes in bytes (read limit, document limit) and characters (string limit); times in milliseconds for the device measure. Shared code at the Java 21 level: `java.io`, `java.nio.file` (`Path`, `Files.move`, `StandardCopyOption.ATOMIC_MOVE`, `File.toPath`, all API 26, the minimum since ADR-0162) and `FileDescriptor.sync()` (API 1). `java.nio.file` is native at API 26 and listed as verified (`Files.write`, `readAllBytes`, `delete`), but `Files.move` with `ATOMIC_MOVE` has no probe yet: batch 3 adds it before the Android factory ships. No new dependency.

## Dependencies

`core` for the writer (no new dependency); `resources` (no dependency, unchanged by ADR-0163); `resources-memory` and `resources-file` on `resources`; `resources-android` on `resources` and `resources-file` (new edge, ADR-0189 decision 5). Forbidden: `resources` on `core` (ADR-0163), any platform, frontend or Android type in `core`, `resources` or `resources-file`.

## Tests

- Unit tests: `JsonWriterTest` (round trips, exact layout, every refusal); `FileStorageProviderTest`: the content replaced only at the close, a stream never closed changing nothing, the temporary file beside the target, a leftover `.part` ignored by `has`, `open` and `list` and replaced by the next write, a key ending with `.part` refused, a failed write (a target that is a folder) leaving the target and no temporary file, the per-user folder of Windows, macOS and Linux with and without the variables; `SaveStoreTest` (corrupt-file cases): a truncated key read from its backup and reported, both copies corrupt giving the decoder's `DefinitionException` of the key, a missing key read from its backup, neither copy giving `MISSING`, a copy over the read limit, the backup made from the key at the next write, `delete` removing both, `list` hiding `.bak` and showing a backup whose key is missing.
- Contract tests: `WritableProviderContract` in the `resources` test JAR (write then read, replace whole at close, nothing visible before the close, a second close without effect, a stream never closed, `list` of the direct children sorted, `""` for the root, an absent folder empty, `delete` `true` then `false` then `MISSING` at `open`), bound by `MemoryProvider`, `FileStorageProvider` and on the Android device; `ResourceProviderContract` gains the `IllegalStateException` of `list` and `delete` on a read-only provider.
- Integration tests: the examples run by the build (`JsonWriterExampleTest`, `SaveStoreExampleTest`, `SaveOnBackgroundExampleTest`); the showcase game tests of batch 4.
- Platform/performance tests: the Android device test of batch 3 with its 64 KiB write time; allocation: a reset `JsonWriter` writing names, `long` values, booleans, `null` and strings allocates nothing once its buffer is large enough (a `double` allocates its text, `Double.toString`; the finished document allocates its array); providers and the store allocate per call (streams, arrays, lists) and are never called per frame, which the showcase tests check by counting the writes.

## State

Each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1, the JSON writer (2026-12-05, [ADR-0190](../decisions/0190-save-data-batch-1-json-writer.md)).** `JsonWriter` in `core`: chained calls `beginObject`, `endObject`, `beginArray`, `endArray`, `name`, `value(long | double | boolean | String)` and `nullValue`, then `toBytes()` (a new array) and `reset()` (the buffer kept). The layout, escapes, number forms and refusals of "JSON writer" above; a refused call writes nothing, so the document can go on; the end of an open object or array is not reserved ahead (a value that leaves no room for the ends is accepted, the end that does not fit is refused). A reset writer writing names, `long` values, booleans, `null` and strings allocates 0 bytes (`JsonWriterTest`, `AllocationMeasure.steadyState`). `JsonWriterExample` writes a settings document of the save file convention and reads it back with `JsonReader` and `Configuration`. Gaps: none; the writer is not run on the Android device by this batch (plain `String`, `Character`, `Arrays.copyOf` and `Double.toString`).

## Acceptance criteria

- [ ] Requirements covered.
- [ ] API reviewed in the pull request.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc.
- [ ] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified.
