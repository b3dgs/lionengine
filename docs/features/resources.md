# Feature: resources and providers

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 1 (`resources` and its providers), then the ZIP archives; `resources-android` in Phase 4
- Affected modules: `resources`, `resources-android`, `examples` (suites in the `resources` test JAR, ADR-0045)
- Requirements: `REQ-RES-001` to `REQ-RES-007`, `REQ-RT-003`, `REQ-RT-005`
- Applicable ADRs: [`ADR-0005`](../decisions/0005-common-convention-for-modules-handling-resources.md), [`ADR-0007`](../decisions/0007-resource-convention-keys-release-and-errors.md), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0019`](../decisions/0019-loading-resource-policy-and-memory.md), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md), [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md)
- Open questions involved: none

## Objective

Open any game data by a logical key, whatever its origin, with explicit ownership, and give every consuming module the same key, release and error rules.

## Out of scope

Decoding and decoded caches (they belong to `graphics`, audio, `tilemap`); file watching and hot reload (ADR-0019).

## Expected behavior

- **`ResourceKey`:** created from a string and normalized: `/` separator (a `\` is rejected, not converted), case-sensitive, no leading `/`, no empty segment, no `.` or `..` segment, not empty. Invalid input throws `IllegalArgumentException`. Two keys are equal when their normalized strings are equal.
- **`Resources`:** the application builds it with an ordered list of `ResourceProvider`s. `open(key)` asks each provider in order and returns an `InputStream` from the first that has the key; the caller owns and closes the stream. `exists(key)` never throws for a missing key. `readBytes(key, limit)` reads a whole resource and closes its stream: the resource whole when it has at most `limit` bytes, otherwise its first `limit + 1` bytes, so that the caller refuses it with the error of its format (ADR-0163); every whole-file reader of the engine uses it. `ResourceKey.getExtension()` is the end of the last segment after its last dot, case kept, empty without one (ADR-0163).
- **Writing:** `openWrite(key)` is allowed only on a provider declared writable (`MemoryProvider`, `FileStorageProvider`, [`save-data.md`](save-data.md)); otherwise it throws `IllegalStateException`. Writing happens on the runtime thread only.
- **Application streams:** the application can register a stream supplier under a key in `resources` (for example downloaded content); it behaves like a provider placed where the application inserts it.
- **Errors:** missing everywhere → `ResourceException` with reason `MISSING`; present but unreadable (I/O error, permission) → reason `INACCESSIBLE`; both carry the key and the cause. Decoding errors are the consuming module's exceptions (`ImageDecodingException`, `AudioDecodingException`); invalid definition files, tile maps included, raise the `core` `DefinitionException` (ADR-0088).
- **Providers:** in `resources` (ADR-0457), `FileProvider` maps keys under a configured root directory and never escapes it, `ArchiveProvider` reads a ZIP archive through `java.util.zip`, `MemoryProvider` stores byte arrays (writable), `FileStorageProvider` holds the files a game writes (writable, [`save-data.md`](save-data.md)), `ClassPathProvider` reads the class path and `StreamProvider` the application streams; in `resources-android`, `AssetProvider` reads Android assets. A read-only provider writes `has` and `open`: every other method refuses by default.
- **Consuming modules' caches** (the cache convention suite of the `resources` test JAR, ADR-0045): key = (resource key, module discriminator); reference counted; `release` idempotent; no automatic eviction; development reload of a cached key; operations on the runtime thread only, checked: the thread of the first operation owns the cache (ADR-0055); decoded data immutable.

## Envisaged APIs / contracts

Canonical names (ADR-0037): `ResourceKey`, `ResourceProvider`, `Resources`, `ResourceException` with `Reason`; signatures written by the batch. `ResourceKey`, `ResourceProvider` and `ResourceException` are declared by the contract skeleton (ADR-0049, [`contract-skeleton.md`](contract-skeleton.md)); the batches below write `Resources`, the providers and the suites.

## Batches (order)

1. `ResourceKey`, `ResourceException`, `ResourceProvider`, `Resources` with ordered lookup; `MemoryProvider`; provider contract suite (`REQ-RES-001`, `REQ-RES-003`, `REQ-RES-005`, `REQ-RES-006`).
2. `FileProvider`; application streams (`REQ-RES-002`).
3. Cache convention contract suite for consuming modules (`REQ-RES-004`, `REQ-RT-003`, `REQ-RT-005`).
4. ZIP archives (done, 2026-12-06, [ADR-0212](../decisions/0212-zip-archive-resource-provider.md): `ArchiveProvider`, example `ArchiveExample`); `resources-android` with [`android-frontend.md`](android-frontend.md) batch 2 (done, 2026-12-01, ADR-0116: `AssetProvider`).
5. `ClassPathProvider` in `resources` ([ADR-0140](../decisions/0140-class-path-resource-provider.md), `REQ-RES-007`), done 2026-12-01; the showcase games and `DesertRunDesktop` read their packaged files through it.

## Lifecycle and concurrency

Providers are thread-safe for reading (loading workers read through them); writing and cache operations run on the runtime thread.

## Units and Android/DEX compatibility

No units. `java.io` streams and `java.util.zip`; `java.nio.file` in the file storage provider (API 26, the minimum); `FileProvider` is used on desktop, Android reads its assets with `resources-android`.

## Dependencies

`resources` on `core`; `resources-android` on `resources`.

## Tests

- Unit tests: key normalization and every rejection; provider order and override; read-only refusal; error reasons; directory escape refused.
- Contract suites (`resources` test JAR, ADR-0045): provider suite run by every provider; cache convention suite run by every consuming module.
- Concurrency test: parallel reads from two threads on each provider.

## State (2026-12-06)

All batches are implemented. Batch 4 for the ZIP archives (2026-12-06, [ADR-0212](../decisions/0212-zip-archive-resource-provider.md), done by a cloud agent at the owner's request although it was reserved for a local agent): `ArchiveProvider(archive, root)`, read-only and `AutoCloseable`, opens the ZIP file with `java.util.zip.ZipFile` and keeps it open until the application closes it, which also closes the streams still open; the key `k` reads the entry `root/k` (`""` for the archive root, the root validated like a key); entry names exact and UTF-8, directory entries and implied folders not resources (a name that is also a directory entry `name/` is a folder, since `ZipFile.getEntry` of Android 8 gives a directory entry the name without its `/`); a `null` or absent archive `IllegalArgumentException`, an unreadable archive or one `ZipFile` refuses `UncheckedIOException`; after the close `has` and `open` throw `IllegalStateException`; a damaged entry fails at read with an `IOException`. Tests: `ArchiveProviderTest` binds the provider suite under a root with directory entries and entries of the same names outside it; the device test `ResourcesTest.testArchiveProvider` runs it on API 26; example `ArchiveExample`, a mod folder overriding the files of a data archive. Batches 1 to 3 are implemented, with the example `ResourcesExample` (memory provider overriding a file provider) and its API-index row; of batch 4, `resources-android` is done with [`android-frontend.md`](android-frontend.md) batch 2 ([ADR-0116](../decisions/0116-android-asset-provider-and-bitmapfactory-decoder.md): `AssetProvider(assets, root)`, read-only, keys under a root folder of the assets, `has` by opening and closing, the cases of the provider suite replicated in the device test `AssetProviderTest`, example `DesertRunAndroid`), and `resources-archive` by batch 4 above. Batch 3 (2026-11-25, with [`sprite-sheet.md`](sprite-sheet.md) batch 2): the abstract `CacheConventionContract<H>` of the `resources` test JAR, where `H` is the handle type of the cache. A consuming module binds it by creating its cache over the `Resources` the suite gives (a `FakeResourceProvider` inside), naming keys it can decode, giving two valid contents and an invalid one with its decoding exception, and acquiring, releasing and comparing handles. It checks that equal keys share content decoded once, different keys do not, the content stays until its last release and is decoded again after, a second release of a handle has no effect, nothing is evicted (64 keys), missing and unreadable keys raise the `ResourceException` of the key, invalid content raises the decoding exception, and none of these errors leaves anything cached or a stream open. Since ADR-0055 it also checks the development reload (every handle sees the new content; a failed reload and a key not cached change nothing) and the runtime-thread check (an acquisition, a release, a reload or a count on another thread than the first user throws an `IllegalStateException` and changes nothing), through two more hooks: reload a key, and tell whether a handle gives a given content. Keys with a discriminator and the immutability of the decoded content are checked by each module with its own types. First binding: `ImageCacheConventionTest` (`graphics`). Names and details chosen by the batches, within this page, ADR-0007 and ADR-0032:
- `Resources` takes its providers as constructor arguments, in lookup order (copied). `exists` and `open` look the key up in each provider in turn; when the provider that has the key cannot read it, `open` reports `INACCESSIBLE` and does not fall back to the next provider, so a broken override is never hidden. `openWrite` writes to the first writable provider, `IllegalStateException` when there is none; `isWritable()` tells whether one exists. A `null` key or provider is an `IllegalArgumentException`, as in every provider.
- `ResourceProvider.openWrite` now states that the written content is readable once the stream is closed.
- Application streams: `StreamProvider` (read-only, thread-safe) holds `StreamSupplier` callbacks registered by key (`register` replaces a previous one); an `IOException` or a `null` stream from the supplier is `INACCESSIBLE`. The application places the provider in the list where its content must win.
- `ClassPathProvider` (`resources`, read-only, thread-safe, ADR-0140): built from a `ClassLoader` and a root folder (a key-like path or the empty string; null and malformed roots are `IllegalArgumentException`), it reads the class-path resource `root/key`. A folder is not a resource (`has` is `false`, `open` is `MISSING`): a directory of a folder class path, or a directory entry of a JAR. The case is exact in a JAR and the file system's on a folder class path. `isWritable()` is `false`, `openWrite` throws `IllegalStateException`. Tests: `ClassPathProviderTest` binds the provider suite over a JAR and tests a folder, roots, refusals and read-only. The showcase `PackagedResources` no longer lists any file (one call building the provider rooted at the package of a class, kept because a game class creating the provider itself exceeds the checkstyle coupling limit) and `DesertFiles` of the example `DesertRunDesktop` no longer lists its files.
- `MemoryProvider` (writable): content stored at the first close of the write stream, never modified afterwards, so a stream already opened keeps its content; bytes written after the close are ignored.
- `FileProvider` (read-only, desktop): the root must be an existing directory and is kept canonical (`getRoot()`). A key matches a file only when every segment has the exact case of the name listed by its directory, so keys stay case-sensitive on case-insensitive filesystems; directories are not resources. A file that resolves outside the root through a symbolic link is present (`has` is `true`) but `open` refuses it as `INACCESSIBLE`; an unreadable file is `INACCESSIBLE` too. Writable file storage (save games) is not part of these batches.
- Test fixtures (ADR-0045) in the `resources` test JAR: the abstract `ResourceProviderContract` suite (content, missing keys, directories, case, new stream per open, double close, writing according to `isWritable()`, two threads reading in parallel), bound by `StreamProvider`, `MemoryProvider`, `FileProvider` and the fixture itself; and `FakeResourceProvider` (writable or not, unreadable keys, counts of opened and unclosed streams) for the tests of `Resources` and of the modules that read resources.

2026-12-22, review ([ADR-0457](../decisions/0457-provider-modules-merged-into-resources.md)): the modules `resources-file`, `resources-memory` and `resources-archive` are merged into `resources`, one package; `isWritable()` and `openWrite(key)` refuse by default; `ResourceKey` is ordered by its path; `Resources.readJson(key, reader)`; `ClassPathProvider(Class)`, rooted at the package of a class; `ResourceKey.read(configuration, parameter)`, the key a member of a file gives, its error located ([ADR-0471](../decisions/0471-shared-helpers-adopted-and-the-file-header-declared-once.md)). Tests: `ResourceProviderTest`, `ResourceKeyTest.testOrder` and `testRead`, `ResourcesTest.testReadJson`, `ClassPathProviderTest.testAnchor`.

## Acceptance criteria

- [x] Requirements covered; complete Javadoc; headless example (memory provider overriding a file provider; `ArchiveExample` for the archive); API-index entry.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 60
phase: 1
modules: `resources`, `resources-android`
requirements: REQ-RES-*
batches: 5
done: 1 and 2 (2026-11-24), 3 (2026-11-25), 4 (2026-12-01, ADR-0116: `resources-android`; 2026-12-06, ADR-0212: `ArchiveProvider`), 5 (2026-12-01, ADR-0140)
remaining: none
-->
