# ADR-0192 — Save data batch 3: the Android application storage, its probes and its device test

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: agent, under the delegation of save-data batch 3 (new signatures implementing the VALIDATED [`features/save-data.md`](../features/save-data.md) and ADR-0189 decision 5, `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-SAVE-004`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none; follows [ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md) decision 5 and [ADR-0191](0191-save-data-batch-2-writable-contract-file-storage-and-save-store.md) decisions 2, 3 and 6, and applies [ADR-0044](0044-java-21-shared-level-and-api-21-constraints.md), [ADR-0116](0116-android-asset-provider-and-bitmapfactory-decoder.md) decision 6 and [ADR-0147](0147-lifecycle-listener-android-background-wait-and-background-audio-pause.md)

## Context

ADR-0189 decision 5 places the Android root of the writable file storage in `Context.getFilesDir()`, given by a factory of `resources-android` that returns the `FileStorageProvider` of `resources-file`, the same code as on the desktop. Batch 2 shipped that provider with calls never run on the device: `Files.createDirectories`, `Files.move` with `ATOMIC_MOVE` replacing a file, `Files.deleteIfExists` and `FileDescriptor.sync()`. The page asks for probes of the move and the sync, the writable contract run on the API 26 emulator, and the time of a 64 KiB save with its sync bounded by the 200 ms of ADR-0147. The names of the factory and of the test are left to the batch.

## Decision

1. **Factory.** `ApplicationStorage` (final, no instance) in `com.b3dgs.lionengine.resources.android`, with `public static FileStorageProvider forFilesFolder(Context context)`: the provider of `context.getFilesDir()`, created by `new FileStorageProvider(File)`. A `null` context is an `IllegalArgumentException`; a files folder the system does not give, or that is not a folder and cannot be created, is the `IllegalArgumentException` of the provider's constructor. Each call gives a new provider of the same folder (the provider keeps no state but its root). The name comes from ADR-0032 decision 3 ("application storage", the writable provider); the method mirrors `FileStorageProvider.forUserData(gameId)` and returns the concrete type, as that factory does, so that a game reads `getRoot()`. No sub-folder argument: the page names the files folder, and a game that wants one uses keys under a folder or the provider's constructor.
2. **Dependency.** `resources-android` gains `api` on `resources-file` (the type returned by its public API), the new edge of ADR-0189 decision 5; `modules.md` allows it with `resources-android` also `resources-file`.
3. **Probes.** `LibraryProbeTest` gains `testAtomicMove` (`Files.move(source, target, ATOMIC_MOVE)` replacing an existing file of the cache folder: the target holds the moved content, the source is gone) and `testFileSync` (`FileOutputStream.getFD().sync()` after a write and a flush, the file holding the bytes written). `Files.createDirectories` and `Files.deleteIfExists` are run by the device test through the provider, which creates the folders of its root and of its keys and deletes keys.
4. **Device test.** `StorageProviderTest` (`android/verification`, JUnit 4) replicates the cases of `ResourceProviderContract` and `WritableProviderContract` with their content and values, as `AssetProviderTest` replicates the first one (ADR-0116 decision 6), each case on a new empty provider of a folder under `<files folder>/storage-provider-test`, deleted before and after each case; it adds the temporary file of the atomic replace (beside the target while the stream is open, gone after the close, a leftover neither listed nor read and replaced by the next write, a `.part` key refused) and the factory (its root is the canonical files folder; a key written, listed, read and deleted; a `null` context refused).
5. **Save time.** In `StorageProviderTest.testSaveTime`, a key of 64 KiB is written once, then replaced 10 times through `openWrite` and the close (the write, the flush, the sync and the atomic move), each write timed with `System.nanoTime`; the median, the mean of the two middle times of 10, must not exceed 200 ms (ADR-0147). The same save is then written 10 times through a `SaveStore` (a copy of the previous content to the backup, then the key: two provider writes), and its median is reported but not bounded: the page bounds the provider write. Both medians and their ranges are written to the log (tag `lionengine`, one line with `median`) and the medians are recorded in [`../android-compatibility.md`](../android-compatibility.md).
6. **The measures in the job log.** The `android` job of `build.yml` sets the log buffer of the emulator to 16 MiB before the device tests, runs `:verification:connectedDebugAndroidTest`, prints the lines of the tag `lionengine` holding `median` (`adb logcat -d -s lionengine:I`), then runs `:showcase:connectedDebugAndroidTest`: the measure is read in the job log, the logcat files of the `android-reports` artifact being stored on a host the agents' network does not reach. A failure of the device tests still stops the step before the showcase tests, as before.
7. **Example.** `SaveStoreAndroid` (`android/examples`) runs the documents of the desktop `SaveStoreExample`, whose source the examples application copies, over a `SaveStore` of `ApplicationStorage.forFilesFolder(this)`: it loads and shows the settings and the slots, then saves new ones, so that a second run reads back what the first saved (REQ-DOC-001). `SaveStoreExample.main` opens its folder with `Paths.get` instead of `Path.of`, which API 26 does not have.

## Options considered

- **A (taken): `ApplicationStorage.forFilesFolder(Context)`.** The term of ADR-0032; the factory shape of `forUserData`.
- B: a constructor of a provider class of `resources-android`. `FileStorageProvider` is final; a second class would duplicate it or wrap it for nothing.
- **A (taken): no sub-folder argument.** The page fixes the root; keys carry folders.
- B: `forFilesFolder(Context, String folder)`. A value the page does not state, and one more rule to check.
- **A (taken): the `SaveStore` time reported, not bounded.** The page bounds the save written with its sync; a store write is two of them, recorded for batch 4.
- B: the store time bounded by 200 ms too. A bound the page does not state.

## Consequences

- Positive consequences: an Android game keeps its settings and save slots in the private files folder of the application with the provider, the contract and the atomic replace of the desktop, run on the API 26 emulator, with a measured save time.
- Costs / constraints: a public type `ApplicationStorage` in `resources-android` (`@since 11.0.0`); `resources-android` now brings `resources-file` to a game.
- Impact on modules and APIs: `resources-android` (`ApplicationStorage`, the `resources-file` edge), `android/verification` (`LibraryProbeTest`, `StorageProviderTest`), `android/examples` (`SaveStoreAndroid`), `examples` (`SaveStoreExample.main`), the `android` job of `build.yml` (decision 6); no change to a shared module's API.
- Impact on tests and documentation (including Android/DEX compatibility): the probes and the device test of decisions 3 to 5; `modules.md`, `interfaces.md`, `android-compatibility.md`, `api-index.md`, `traceability.md`, `engine-features.md`, `features/save-data.md`, `features/README.md`, `roadmap.md`.

## Validation

Delegation of the batch prompt of 2026-12-05 (save-data batch 3), reviewed in the pull request. Tests: `StorageProviderTest` and the two probes in the `android` job (API 26 emulator); the logic of `StorageProviderTest` and of the probes was also run on the JVM with stubs of the Android classes before the push.
