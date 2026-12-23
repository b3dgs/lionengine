# Resources and providers

Any game data opened by a logical key, whatever its origin: a folder, a ZIP archive, the class path, the memory, the Android assets or a stream of the application. Every module that loads content follows the same rules of key, release and error.

- State: Available
- Modules: `resources`, `resources-android`, `examples`
- Requirements: `REQ-RES-001` to `REQ-RES-007`, `REQ-RT-003`, `REQ-RT-005`
- Decision records (the reasons, opened by number): ADR-0005, ADR-0007, ADR-0018, ADR-0019, ADR-0032, ADR-0045, ADR-0055, ADR-0116, ADR-0140, ADR-0163, ADR-0212, ADR-0457, ADR-0471

## What it does

- Finds a resource in an ordered list of providers: a mod folder can override the files of a data archive.
- Reads the files packaged with a game without listing them.
- Tells a missing resource from one that cannot be read.
- Gives the modules that decode content (images, sounds) one convention for their caches.

Writing the files of a game (settings, saves) is in [`save-data.md`](save-data.md).

## Rules

### Keys

- A `ResourceKey` is a path with `/` as separator, case-sensitive, not empty, without a leading `/`, a `\`, an empty segment nor a `.` or `..` segment. Anything else is an `IllegalArgumentException`, `Invalid resource key: <path>`; nothing is converted.
- Two keys are equal when their paths are; they are ordered by path. `getExtension()` is the end of the last segment after its last dot, case kept, empty without one.
- `ResourceKey.read(configuration, parameter)` reads a key from a definition file: a key refused is a `DefinitionException` at its place in the file, an absent optional member gives `null`.

### Lookup

- `new Resources(providers...)` keeps the order given. `exists(key)` never throws for a missing key; `open(key)` returns a new stream of the first provider that has the key, which the caller closes.
- When that provider cannot read the key, `open` fails: it never falls back to the next provider, so a broken override is not hidden.
- `readBytes(key, limit)` reads a whole resource, or its first `limit + 1` bytes when it is longer, so that the caller refuses it with the error of its format. Every whole-file reader of the engine uses it. `readJson(key, reader)` reads a JSON document within the limit of the reader.
- `openWrite`, `list` and `delete` go to the first writable provider, else an `IllegalStateException`.

### Errors

- A resource no provider has: `ResourceException` with the reason `MISSING`. One that a provider has and cannot read: `INACCESSIBLE`. Both carry the key; the cause is the I/O error, if any.
- Invalid content is the error of the module that decodes it, for example `ImageDecodingException`, or `DefinitionException` for a definition file.
- A `null` argument is an `IllegalArgumentException`.

### Providers

A folder is never a resource, and a key never leaves the root of its provider.

| Provider | Reads | Rules of its own |
|---|---|---|
| `FileProvider(root)` | the files under a folder | the folder must exist; the case of each segment is exact on every system; a file that resolves outside the root through a link is `INACCESSIBLE` |
| `ArchiveProvider(archive, root)` | the entries of a ZIP archive under a root folder, `""` for its root | names exact, in UTF-8; open until `close()`, which closes its streams, after which `has` and `open` throw an `IllegalStateException`; an absent archive is an `IllegalArgumentException`, one that cannot be opened an `UncheckedIOException`, a damaged entry fails when it is read |
| `ClassPathProvider(loader, root)` or `(anchor)` | the class path under a root folder, or under the package of a class | the case is that of the file system when the class path is a folder |
| `MemoryProvider()` | byte arrays in memory, writable | a stream already open keeps its content when the key is written again |
| `StreamProvider()` | the streams of `StreamSupplier`s registered by key | an `IOException` or a `null` stream is `INACCESSIBLE`; a new registration replaces the one of its key |
| `FileStorageProvider(root)` | the files a game writes, writable | [`save-data.md`](save-data.md) |
| `AssetProvider(assets, root)` of `resources-android` | the assets of an Android application | at the asset root, the assets of the Android framework show too: a game packages its files under a folder of its own |

A read-only provider implements `has` and `open`; its other calls refuse with an `IllegalStateException` by default.

### Caches of the modules that decode

A cache keys on the resource key and a discriminator of its module, counts its references, and removes a content at its last release. It evicts nothing by itself. A release is idempotent. A failed load caches nothing and leaves no stream open. A development reload of a cached key gives the new content to every handle; a failed one changes nothing. The thread of the first operation owns the cache: a call from another thread is an `IllegalStateException` (ADR-0055). The decoded content is immutable.

## API

Signatures: [`lionengine-resources.txt`](../agent-pack/api/lionengine-resources.txt).

| Type | Role | Example |
|---|---|---|
| `ResourceKey`, `Resources`, `ResourceException` | key, ordered lookup, error | `ResourcesExample` |
| `ResourceProvider` | an origin; a game may write its own | `ResourcesExample` |
| `ArchiveProvider` | a ZIP archive | `ArchiveExample` |
| `ClassPathProvider` | the files packaged with a game | `DesertRunDesktop` |
| `AssetProvider` (`resources-android`) | the Android assets | `DesertRunAndroid` |

## Lifecycle and threads

- `has` and `open` are thread-safe: the loading workers read through the providers. Writing, deleting and the operations of the caches run on the runtime thread.
- Only `ArchiveProvider` holds a resource: the application closes it once nothing reads through it.

## Platforms

`resources` is the same on the desktop and on Android; a game reads its assets with `AssetProvider` on Android, and usually with `ClassPathProvider` or `FileProvider` on the desktop.

## Editor impact

None: a provider has no data file and no parameter schema. A key of a definition file is a `resourceKey` parameter of its schema.

## Tests

- `ResourceProviderContract` and `WritableProviderContract`, in the test JAR, run by every provider; `CacheConventionContract`, in the same JAR, run by the image cache and the short sound cache.
- `ResourceKeyTest`, `ResourcesTest`, `ResourceProviderTest`, `ResourceExceptionTest` and one test per provider.
- `FakeResourceProvider`, in the test JAR: writable or not, unreadable keys, the streams opened and not closed.
- On an Android device or emulator: `ResourcesTest` and `AssetProviderTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- File watching and hot reload in the background: a cache reloads a key when the game asks (ADR-0019).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 60
-->
