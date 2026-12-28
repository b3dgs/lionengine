# Save data

What a game keeps between two runs (settings, progress, save slots), written whole with a backup, on the desktop and on Android behind one contract.

- State: Available
- Modules: `core` (JSON writer, parameters that write), `resources`, `resources-android`, `composition`, `showcase`
- Requirements: `REQ-SAVE-001` to `REQ-SAVE-008`
- Decision records (the reasons, opened by number): ADR-0007, ADR-0025, ADR-0032, ADR-0147, ADR-0163, ADR-0189, ADR-0190, ADR-0191, ADR-0192, ADR-0193, ADR-0457, ADR-0458, ADR-0480, ADR-0481, ADR-0487, ADR-0528, ADR-0532, ADR-0536

## What it does

- Holds a file as a value: read once at the start, saved when it changed, the defaults when it cannot be read.
- Tells the game what happened to the file, and keeps aside, when the game asks for it, a file it refuses.
- Keeps several slots, lists and deletes them, and falls back to the previous content when a file is damaged.
- Writes a file so that a stop at any moment leaves the previous content or the new one, never a mix.
- Finds the folder of the player's data on each system.
- Writes JSON, the counterpart of the reader.

## Rules

### A saved document

- `new SavedDocument<>(store, key, codec, defaults, log)` reads the file. When it is missing, as at the first start of a game, the value is the defaults and an information is logged (`No file, defaults used: <key>`), none when the store is off. When it is refused in both its copies, the value is the defaults and one warning is logged (`File not read, defaults used: <key>`). Read from its backup, it logs the warning `File read from its backup: <key>`. The game never stops on it.
- `get()` and `set(value)` hold the value; a value that the game changes in place is only saved. `save()` writes it when its bytes differ from those last read or written, and tells whether it is saved. The defaults count as read, so a file that is missing, refused or read from its backup is not written until the value changes. `save()` never throws: whatever fails, the storage, a content over the read limit of the store or the codec, it gives `false`, logs `File not saved: <key>` once until a save succeeds, and the next save tries again.
- `new SavedDocument<>(store, key, codec, defaults, log, refusedKey)` also keeps a content the codec refuses, such as that of a newer version of the game: the constructor writes it to `refusedKey` at the read. `null` keeps none, and a `refusedKey` equal to the key, or that of a backup, is an `IllegalArgumentException`.
  - The file itself is not written while the value does not change.
  - A last argument, `SavedDocument.Keep`, says which content stays when an earlier run kept another one. `FIRST`, the default, keeps the earlier one, and the different one is not copied, with the warning `Refused file not kept, an earlier one is there: <refusedKey>` at the read. `LATEST` replaces the earlier one without a warning; the store leaves it in the backup of `refusedKey`.
  - A copy that fails at the read logs the warning `Refused file not copied: <refusedKey>` and the game goes on. The save that replaces the file tries again before; while the content cannot be written, the save fails and the file is not replaced.
  - When the file and its backup are both refused, the content of the file is the one kept; it is kept too when the value comes from the backup. A file that cannot be read whole, or is over the read limit, has no content to keep.
- `getLoad()` tells what happened to the file at the read; a save does not change it (ADR-0532). When the file and its backup fail for different reasons, it is the state of the file; with a backup alone, that of the backup.

  | `SavedDocument.Load` | The file | The value |
  |---|---|---|
  | `READ` | read, or its backup | that of the file or of the backup |
  | `MISSING` | none, or a store that is off | the defaults |
  | `REFUSED` | refused by the codec, without a backup that gives a value | the defaults |
  | `UNREADABLE` | a failure of the storage or a content over the read limit, without a backup that gives a value; the file may be whole | the defaults |

- `isRefusedKept()` is `true` when the refused content of the file is under `refusedKey`, copied by this document or by an earlier run, also when the value comes from the backup. It is `false` when nothing was refused, no key was given, another content stays there, the copy failed, or the file is `UNREADABLE`. A save that makes a copy that failed turns it to `true`. A game asks its player before a new game replaces a file that is `UNREADABLE`, or `REFUSED` and not kept.
- `attach(platform)` also saves it when the application goes to the background; `detach()` ends it. On Android the platform waits at most 200 ms for it (ADR-0147). A second `attach` without `detach` is refused.
- The game saves at its checkpoints (a page of options left, a level ended, a slot chosen), never per frame.
- A codec writes each member with `Parameter.write(writer, value)` and reads it with `Parameter.readOr(configuration, fallback, log)`: a refused or missing member gives the fallback and one warning, and the others are kept.

### The save store

- `new SaveStore(provider)`, or with a read limit: `1` MiB per copy by default, from `1` byte to `16` MiB. It deals in bytes and is the only reader and writer of its provider.
- `write(key, bytes)` first copies the current content of the key to its backup `<key>.bak`, then writes the new one, each a whole write. When the last read of the key by this store refused its content, that content is not copied: the backup keeps the good one (ADR-0457). Otherwise, a content that cannot be copied stops the write.
- `read(key, decoder)` gives the first copy that is readable, within the limit and accepted by the decoder: the key, then its backup. `isLastReadFromBackup()` tells which. Without any copy: `ResourceException` with the reason `MISSING`. With copies that all fail: the failure of the key, that of the backup added as suppressed. A read never writes: the damaged key is replaced at the next write.
- `list(folder)` gives the keys stored directly in the folder, sorted, without the backups, but with the key of a backup whose key is missing. `delete(key)` deletes the backup, then the key, and tells whether one existed.
- A key that ends with `.bak` and a content longer than the limit are refused with an `IllegalArgumentException`.
- `SaveStore.createOff(readLimit)` gives a store that is off from the start, for a front-end that found by itself that nothing can be kept, as in a browser (ADR-0545).
- `SaveStore.openOrOff(gameId, log)` and `openOrOff(folder, log)`, each with a read limit as an optional last argument, give a store on every machine: when the folder cannot be created or written, one warning tells the cause, `isOff()` is `true` and the saves stay in memory until the game ends (ADR-0481). A folder that stops accepting files later does not turn the store off: `write` throws. The store has the read limit given, off or not; one outside 1 byte to 16 MiB is an `IllegalArgumentException`, before the folder is created and before anything is logged. A launcher opens the store of a game with the limit of `LaunchOptions.withStorage(name, limit)` ([`composition.md`](composition.md)).

### Writable providers

- `list(folder)` gives the keys stored directly in a folder, `""` for the root, sorted by path, in a new list; an absent folder gives an empty one. `delete(key)` tells whether the resource existed.
- `openWrite(key)` replaces the previous content whole when the stream is first closed. A second close does nothing. A stream never closed, or whose write or flush failed, changes nothing. The caller encodes the whole content before it opens the stream.

### The file storage

- `new FileStorageProvider(root)` creates the folder with its parents. The keys follow the rules of [`resources.md`](resources.md); a file that resolves outside the root through a link is `INACCESSIBLE` for every call.
- A write goes to `<file name>.part` beside the target; the first close forces it to the device, then moves it onto the target in one atomic rename. Any failure deletes the temporary file, leaves the target unchanged and throws a `ResourceException`, `INACCESSIBLE`, from the call that failed. A leftover `.part` file is neither listed nor read, and a key that ends with `.part` is refused.
- The folder itself is not forced to the device: after a power loss right after a save, the previous content may come back, never a mix.
- On Windows, a file being read cannot be replaced nor deleted: the call fails with `INACCESSIBLE`. A reader closes its stream first, as the store does.
- `FileStorageProvider.forUserData(gameId)` is the folder `<base>/<game id>` of the player. The game id is `[a-z][a-z0-9_-]*`, at most 64 characters.

| System | Base |
|---|---|
| Windows | the variable `APPDATA`, else `<home>/AppData/Roaming` |
| macOS | `<home>/Library/Application Support` |
| other | the variable `XDG_DATA_HOME` when it is an absolute path, else `<home>/.local/share` |
| Android | the private files folder of the application, removed with it: `ApplicationStorage.forFilesFolder(context)` |

The launchers open the store of a game by the name of its saves, and the game takes it from `GameContext.getSaves()` ([`composition.md`](composition.md)).

### The JSON writer

- `new JsonWriter()` writes value by value: `beginObject`, `endObject`, `beginArray`, `endArray`, `name`, `value` (`long`, `double`, `boolean`, text, or a parsed `JsonValue` whole) and `nullValue`; then `toBytes()` gives a new array and `reset()` starts another document in the same buffer.
- The strict reader reads the document back to equal values and kinds, members in the order written.
- Refused with an `IllegalArgumentException`: a `NaN` or infinite number, a `null` name or text, a lone surrogate, a text above 1 MiB. Refused with an `IllegalStateException`: a name used twice in an object, a value without its name or a name outside an object, an end that does not match, a second root value, a nesting deeper than 64, a document above 16 MiB, `toBytes()` of an unfinished document. A refused call writes nothing.
- Layout: UTF-8 without a mark, two spaces per level, one member or element per line, `": "` after a name, `\n` line ends and a final one; `{}` and `[]` when empty. `JsonWriter.compact()` writes the document on one line, for a message.
- Escaped: `"`, `\`, and the characters below `U+0020` (`\b`, `\f`, `\n`, `\r`, `\t`, else `\u00XX` in lower case). Everything else is written as it is. A `double` is written as `Double.toString` does.

### Display settings

The engine defines no display settings file (`REQ-DISPLAY-009`): a game writes its screen mode in its own file.

### The showcase games

Each game keeps its options, language, keys, display and CRT choices in `<package>/settings.json`, format `showcase.<package>.settings`, version `1`, an enum by its name, under the game id `lionengine-showcase`. The file is saved when the player opens or leaves a page of the menu or exits, and on the background event, never during play. A missing file gives the defaults; a damaged or newer one, or a value the game does not offer, gives the default with a warning.

## API

| Type | Module | Role | Example |
|---|---|---|---|
| `SavedDocument` | `composition` | a file held as a value | `SaveOnBackgroundExample` |
| `SaveCodec`, `SaveDecoder` | `resources` | the encoder and the decoder of a save | `SaveOnBackgroundExample` |
| `SaveStore` | `resources` | whole writes with a backup, slots | `SaveStoreExample` |
| `FileStorageProvider` | `resources` | the files of a game | `SaveStoreExample` |
| `ApplicationStorage` | `resources-android` | the same over the files folder of an application | `SaveStoreAndroid` |
| `JsonWriter` | `core` | JSON | `JsonWriterExample` |
| `Parameter.write`, `Parameter.readOr` | `core` | a member written by its declaration, or read without losing the file | `SaveOnBackgroundExample` |

Signatures: [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt), [`lionengine-resources.txt`](../agent-pack/api/lionengine-resources.txt), [`lionengine-composition.txt`](../agent-pack/api/lionengine-composition.txt).

## Files and formats

A save written with these helpers is one JSON object whose first two members are `format`, a text the game chooses (`lionengine.` is kept for the engine), and `version`, a whole number from `1`. The game checks both when it reads (`Configuration.checkFormat`); a newer version is refused with a `DefinitionException`. The engine converts no older version. The bindings and the inventory have a writer of their own ([`input.md`](input.md), [`inventory.md`](inventory.md)).

## Lifecycle and threads

- Writing, deleting and every call of the store and of the document run on the runtime thread, synchronously; the document may also be created on the thread that creates the platform, before the loop. `has`, `open` and `list` of a provider are thread-safe.
- Nothing is closed but the streams. The store and the providers allocate per call and are never called per frame. A reset writer allocates nothing for names, `long` values, booleans, `null` and texts once its buffer is large enough; a `double` allocates its text.

## Platforms

The same code on the desktop and on Android from API 26, probed there: the atomic move and the sync. A test on the emulator refuses a median above 200 ms for the write of a 64 KiB save; the measures are in [`../android-compatibility.md`](../android-compatibility.md).

## Editor impact

None: a save is a file of the game, not of its project. The editor writes its own files with `JsonWriter`.

## Tests

- `JsonWriterTest`, `ParameterWriteTest` (`core`): the round trips, the exact layout, the refusals, no allocation.
- `WritableProviderContract`, run by `MemoryProvider` and `FileStorageProvider`; `FileStorageProviderTest`: the atomic replace, a failed write, the folder of the three systems.
- `SaveStoreTest`, `SaveStoreFolderTest` (`resources`), `SavedDocumentTest` (`composition`): the damaged files, the backup, the store that is off; the missing file told without a warning, the saves that fail without stopping the game, each state of the file at the read, the refused content kept, the first or the latest, the read limit of a store opened.
- `JsonWriterExampleTest`, `SaveStoreExampleTest`, `SaveOnBackgroundExampleTest` (`examples`); one settings test per showcase game: the options found again, a corrupt, a newer and a missing file.
- On an Android device or emulator: `StorageProviderTest` and `LibraryProbeTest` of `android/verification`, commands in [`../android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- Saves in the cloud, encryption or signature, a write on a worker thread, a check of the free space, a list of the slots by date.
- The serialization of a world: the game writes the values it wants.
- No showcase game tells its player that saving is off, and no device test runs the saved document nor the JSON writer.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 270
-->
