# Resources

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Load a resource

- Module: `resources`
- Types: `Resources`, `ResourceKey`, `ResourceProvider`, `ResourceException`, `FileProvider`, `MemoryProvider`, `StreamProvider`, `StreamSupplier`, `ClassPathProvider`
- Example: `ResourcesExample`, `DesertRunDesktop`
- Since: 11.0.0

Providers in lookup order, the first that has a key wins (no fallback when it cannot read it); the caller closes every stream; errors `MISSING` and `INACCESSIBLE` with the key; writing goes to the first writable provider and replaces the content whole once the stream is first closed, `list(folder)` (`""` for the root, sorted) and `delete(key)` act on it too (`IllegalStateException` without a writable provider); `FileProvider` is desktop only, case-sensitive and never leaves its root; `new ClassPathProvider(loader, "assets")` reads the files packaged with the classes, and `new ClassPathProvider(Game.class)` those in the folder of the package of a class (read-only, a folder is not a resource, exact case inside a JAR); reading is thread-safe; `readBytes(key, limit)` reads a whole resource and closes it, the first `limit + 1` bytes of a longer one so that the caller refuses it; `readJson(key, reader)` parses a JSON file; your own read-only provider writes `has` and `open` only; `key.getExtension()` gives `png` for `sprites/hero.png`, empty without a dot (REQ-RES-001 to REQ-RES-003, REQ-RES-006, ADR-0007, ADR-0032, ADR-0163, ADR-0457)

## Keep settings and save slots between runs: whole writes with a backup, slots listed and deleted

- Module: `resources`
- Types: `SaveStore`, `SaveDecoder`, `FileStorageProvider`, `MemoryProvider`, `ResourceProvider`
- Example: `SaveStoreExample`
- Since: 11.0.0

`new SaveStore(FileStorageProvider.forUserData("my-game"))` (the per-user data folder: `APPDATA` on Windows, `~/Library/Application Support` on macOS, `XDG_DATA_HOME` or `~/.local/share` elsewhere, then the game id `[a-z][a-z0-9_-]*`, at most 64 characters) or `new FileStorageProvider(folder)`; the store alone reads and writes its provider. Bytes only: encode with `JsonWriter` (`format`, `version` first), `write(key, bytes)` copies the current content to `<key>.bak` then replaces the key, each through a temporary `<name>.part` synced and moved atomically; `read(key, (k, data) -> decode)` falls back to the backup when the key is missing, unreadable, over the read limit (1 MiB by default, up to 16 MiB) or refused by the decoder, then `isLastReadFromBackup()` is `true`, and the next write leaves that backup as it is (ADR-0457); with no copy `MISSING`, else the key's own failure (`INACCESSIBLE` or the decoder's `DefinitionException`). `list(folder)` hides the backups and shows a slot whose key is lost; `delete(key)` removes both. A write longer than the read limit is refused. Runtime thread only, at checkpoints and on the background event, never per frame; `MemoryProvider` is the storage of the tests; contract suite `WritableProviderContract` in the `resources` test JAR (REQ-SAVE-002, REQ-SAVE-003, REQ-SAVE-005, ADR-0189, ADR-0191)

## Read the game files from a ZIP archive

- Module: `resources`
- Types: `ArchiveProvider`, `ResourceProvider`, `Resources`
- Example: `ArchiveExample`
- Since: 11.0.0

`try (ArchiveProvider data = new ArchiveProvider(file, "data"))` (`""` for the archive root), placed in `new Resources(...)` like any provider; the key `a/b.png` is the entry `data/a/b.png`; read-only, case-sensitive, UTF-8 entry names, directory entries are not resources; the archive stays open until `close()`, which the game calls once nothing reads through it and which closes the streams still open (`IllegalStateException` after it); `IllegalArgumentException` for an absent file, `UncheckedIOException` for one that is not a ZIP archive; `MISSING` for an absent entry, a damaged entry fails at read; thread-safe; desktop and Android (a file of the application folders) (ADR-0212, REQ-RES-002)

## Read the game files from the Android assets

- Module: `resources-android` (contract in `resources`)
- Types: `AssetProvider`, `ResourceProvider`, `Resources`
- Example: `DesertRunAndroid`
- Since: 11.0.0

`new AssetProvider(context.getAssets(), "folder")` (`""` for the asset root, where the framework assets such as `images/` are visible too), placed in `new Resources(...)` like any provider; the key `a/b.png` is the asset `folder/a/b.png`, never outside the folder; read-only, case-sensitive, folders are not resources, `has` opens and closes the asset; `MISSING` for an absent asset, `INACCESSIBLE` otherwise; the caller closes each stream; thread-safe; Android only, the desktop uses `FileProvider` (ADR-0116, REQ-RES-002)

## Save a game when the application goes to the background, and keep a game's settings between runs

- Module: `platform-api` (`LifecycleListener`), `resources` (`SaveStore`), `core` (`JsonWriter`, `Configuration`)
- Types: `LifecycleListener`, `SaveStore`, `JsonWriter`
- Example: `SaveOnBackgroundExample`
- Since: 11.0.0

register the listener from a static factory (`platform.addLifecycleListener`), read the document once at the start (a missing, unreadable or newer file gives the defaults and a logged warning), and in `onForegroundChanged(false)` write it when it differs from the last one saved; nothing is written during play. A failed write is logged and tried again at the next background. Runtime thread only; on Android the platform waits at most 200 ms for the delivery (ADR-0147). The showcase games do the same for their settings (REQ-SAVE-006, REQ-SAVE-007, ADR-0193)

## Keep settings and save slots between runs on Android

- Module: `resources-android` (provider and store in `resources`)
- Types: `ApplicationStorage`, `FileStorageProvider`, `SaveStore`
- Example: `SaveStoreAndroid`, `SaveStoreExample`
- Since: 11.0.0

`new SaveStore(ApplicationStorage.forFilesFolder(context))`: the `FileStorageProvider` of `Context.getFilesDir()`, the private files folder of the application, removed with it and invisible to other applications; the same provider, contract and atomic replace as on the desktop (`<name>.part` synced then moved), the same documents and store; `IllegalArgumentException` for a `null` context. Runtime thread only, at checkpoints and on the background event, which the platform waits for at most 200 ms (ADR-0147): a 64 KiB save is measured on the emulator in `android-compatibility.md` (REQ-SAVE-004, ADR-0189, ADR-0192)
