# Resources

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Load a resource

- Module: `resources`
- Types: `Resources`, `ResourceKey`, `ResourceProvider`, `ResourceException`, `FileProvider`, `MemoryProvider`, `StreamProvider`, `StreamSupplier`, `ClassPathProvider`
- Example: `ResourcesExample`, `DesertRunDesktop`
- Since: 11.0.0

Providers in lookup order: the first that has a key wins; writing goes to the first writable one. The caller closes every stream; a `ResourceException` tells `MISSING` or `INACCESSIBLE` with the key. `new ClassPathProvider(Game.class)` reads the files packaged in the folder of a class, `new ClassPathProvider(loader, "assets")` a root of the class path (read-only, exact case inside a JAR); `FileProvider` a folder, desktop only. `readBytes(key, limit)` reads a whole resource (up to `limit + 1` bytes, so that the caller refuses a longer one), `readJson(key, reader)` a JSON file; `list(folder)` and `delete(key)` act on the writable provider. A provider of your own writes `has` and `open` only. Reading is thread-safe

## Keep settings and save slots between runs: whole writes with a backup, slots listed and deleted

- Module: `resources`
- Types: `SaveStore`, `SaveDecoder`, `FileStorageProvider`, `MemoryProvider`, `ResourceProvider`
- Example: `SaveStoreExample`
- Since: 11.0.0

A launcher gives the store, `context.getSaves()`, under the name of `LaunchOptions.withStorage`. Without one, `SaveStore.openOrOff("my-game", log)` uses the data folder of the user; when it cannot be written, the saves stay in memory and `isOff()` is `true`, for the menu of the game. `new SaveStore(FileStorageProvider.forUserData("my-game"))` fails instead. Bytes only: encode with `JsonWriter`. `write(key, bytes)` keeps the previous content as a backup and replaces the file at once; `read(key, (k, data) -> decode)` takes the backup when the key is missing, unreadable, over the read limit (1 MiB by default) or refused by the decoder, then `isLastReadFromBackup()` is `true`. `list(folder)` gives the slots, `delete(key)` removes both copies. Save at checkpoints and in the background, never per frame. `MemoryProvider` is the storage of the tests

## Read the game files from a ZIP archive

- Module: `resources`
- Types: `ArchiveProvider`, `ResourceProvider`, `Resources`
- Example: `ArchiveExample`
- Since: 11.0.0

`try (ArchiveProvider data = new ArchiveProvider(file, "data"))` (`""` for the archive root), placed in `new Resources(...)` like any provider; the key `a/b.png` is the entry `data/a/b.png`; read-only, case-sensitive, UTF-8 entry names, directory entries are not resources; the archive stays open until `close()`, which the game calls once nothing reads through it and which closes the streams still open (`IllegalStateException` after it); `IllegalArgumentException` for an absent file, `UncheckedIOException` for one that is not a ZIP archive; `MISSING` for an absent entry, a damaged entry fails at read; thread-safe; desktop and Android (a file of the application folders)

## Read the game files from the Android assets

- Module: `resources-android` (contract in `resources`)
- Types: `AssetProvider`, `ResourceProvider`, `Resources`
- Example: `DesertRunAndroid`
- Since: 11.0.0

`new AssetProvider(context.getAssets(), "folder")` (`""` for the asset root, where the framework assets such as `images/` are visible too), placed in `new Resources(...)` like any provider; the key `a/b.png` is the asset `folder/a/b.png`, never outside the folder; read-only, case-sensitive, folders are not resources, `has` opens and closes the asset; `MISSING` for an absent asset, `INACCESSIBLE` otherwise; the caller closes each stream; thread-safe; Android only, the desktop uses `FileProvider`

## Save a game when the application goes to the background, and keep a game's settings between runs

- Module: `composition`, `resources`, `core`, `platform-api`
- Types: `SavedDocument`, `SaveCodec`, `SaveStore`, `Parameter`, `JsonWriter`, `LifecycleListener`
- Example: `SaveOnBackgroundExample`
- Since: 11.0.0

Write a `SaveCodec<T>` for a value `T` of the game (a record): `encode(value)` with a `JsonWriter` (the header, then `PARAMETER.write(writer, value)` per member), `decode(key, data)` with `JsonReader`, the header, then `PARAMETER.readOr(file, fallback, log)`. `new SavedDocument<>(store, key, codec, defaults, log)` reads the file at once: a missing or unreadable one gives the defaults, one bad member its fallback; `getLoad()` tells which. An argument `refusedKey` keeps the content of a refused file there, before a save replaces it (`isRefusedKept()`). Then `get()`, `set(value)`, `save()` at each checkpoint (it writes only when the bytes changed; `false` for a failure, never an exception), and `attach(platform)` to save in the background, until `detach()`

## Keep settings and save slots between runs on Android

- Module: `resources-android` (provider and store in `resources`)
- Types: `ApplicationStorage`, `FileStorageProvider`, `SaveStore`
- Example: `SaveStoreAndroid`, `SaveStoreExample`
- Since: 11.0.0

`GameActivity` gives the store, `context.getSaves()`. In an activity of the game, `new SaveStore(ApplicationStorage.forFilesFolder(context))`, or `SaveStore.openOrOff(context.getFilesDir(), log)`: the private files folder of the application, removed with it. The rest is as on the desktop. Save at checkpoints and on the background event, which the platform waits for at most 200 ms
