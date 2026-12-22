# ADR-0457 — The provider modules merged into `resources`

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-RES-002` (the origins are read by `resources`, the Android assets by `resources-android`), `REQ-SAVE-005` (a refused content never replaces its backup); kept: `REQ-RES-003`, `REQ-RES-005`, `REQ-RES-006`, `REQ-RES-007`, `REQ-SAVE-002`, `REQ-SAVE-003`, `REQ-SAVE-004`, `REQ-L10N-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 1 (the modules and packages of `resources-file`, `resources-archive` and `resources-memory`), [ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md) decision 1 (the module of `FileStorageProvider`), [ADR-0191](0191-save-data-batch-2-writable-contract-file-storage-and-save-store.md) decision 4 (a write after a read that refused the key), [ADR-0192](0192-save-data-batch-3-android-application-storage.md) decision 2 (the edge to `resources-file`) and [ADR-0212](0212-zip-archive-resource-provider.md) (its module only, the provider is unchanged)

## Context

The review of 2026-12-22 found that `resources-file`, `resources-memory` and `resources-archive` held six classes in three artifacts, with no third-party dependency, no platform boundary (each runs on Android API 26) and no second implementation, while `resources` already held two providers of its own (finding FOUND-5). A game that saves needed two artifacts, and the helpers on keys were copied in each. ADR-0140 had rejected a module of its own for `ClassPathProvider` for the same reasons (its option C).

The same reading found a data loss: `SaveStore.write` copied the current content to the backup even when that content was the damaged one that the last read had refused, so the only good copy was replaced by the bad one (FOUND-1). It also found that a read-only provider had to write the two methods of the writing half (FOUND-11), that opening a stream to parse a JSON file by key was written 28 times (FOUND-7), and that three classes compared keys with a comparator of their own (FOUND-23).

## Decision

1. **One module.** `FileProvider`, `FileStorageProvider`, `MemoryProvider` and `ArchiveProvider` are in the module `resources`, package `com.b3dgs.lionengine.resources`. The artifacts `lionengine-resources-file`, `lionengine-resources-memory` and `lionengine-resources-archive` and their packages are deleted. The rules on keys that the providers share are in the package-private `KeySpace`.
2. **`resources-android` stays a module**: it compiles against the Android SDK. It depends on `resources` alone, for `AssetProvider` and `ApplicationStorage`.
3. **Two methods are enough for a read-only provider.** `ResourceProvider.isWritable()` returns `false` and `openWrite(ResourceKey)` throws `IllegalStateException` by default, as `list` and `delete` already did (ADR-0191): a read-only provider writes `has` and `open`.
4. **A refused content never replaces its backup.** `SaveStore` keeps the keys whose last `read` refused the main copy: unreadable, longer than the read limit or refused by the decoder. The next `write` of such a key leaves the backup as it is and replaces the key. The refusal is forgotten by a successful write, by the start of the next read and by `delete`. A write without such a read keeps the rule of ADR-0191: a current content that cannot be copied stops it, with nothing written.
5. **Keys are ordered.** `ResourceKey` is `Comparable`, by path.
6. **One call for a JSON file.** `Resources.readJson(ResourceKey, JsonReader)` opens, parses and closes.
7. **One call for the strings of a language.** `StringTableLoader.load(folder, reference, language)` reads `<folder>/<reference>.json` and `<folder>/<language>.json`, the first as the fallback of the second; a language without file gives the reference table alone. The folder follows the rules of a key, so it has no trailing `/`. The languages of a folder are not listed: a read-only provider refuses `list`.
8. **The files beside a class.** `ClassPathProvider(Class<?> anchor)` is rooted at the folder of the package of the class, read by its class loader.

## Options considered

- **Merge the three modules (chosen).** One artifact for a desktop game that saves; the helpers shared without being public. Cost: every import of the four types changes.
- **Merge `resources-memory` and `resources-archive` only.** Rejected: `resources-file` has the same reasons to go, and every desktop game that saves needs it.
- **Keep the modules, share the helpers in public.** Rejected: public API with no user but the engine.
- **For the save store, refuse the write until the game deletes the key.** Rejected: `delete` removes the backup first, so the good copy would be lost by the call that protects it.
- **For the save store, decode the current content before each copy.** Rejected: the store does not have the decoder at a write.
- **`ClassPathProvider(Class<?>, String folder)`.** Not added: only one example would use it.

## Consequences

- **Positive consequences:** one dependency and one package for the providers that need no Android SDK; a damaged save no longer costs its backup.
- **Costs / constraints:** a game changes its imports (the segment `.file`, `.memory` or `.archive` goes) and its build files. The refused keys are known to one `SaveStore` instance only: a game that creates another store between the read and the write falls back on the rule of ADR-0191.
- **Impact on modules and APIs:** `resources` as above; `editor`, `examples` and `showcase` depend on `resources` in place of the deleted modules; no third-party dependency.
- **Impact on tests and documentation (including Android/DEX compatibility):** `SaveStoreTest` (`testRefusedKeyKeepsBackup`, `testTooLongKeyWritableAfterRead`, `testRefusalForgotten`), `ResourceProviderTest` (a provider of two methods bound to `ResourceProviderContract`), `ResourceKeyTest.testOrder`, `ResourcesTest.testReadJson`, `StringTableLoaderTest.testLoadLanguage`, `ClassPathProviderTest.testAnchor`; the provider suites moved with their classes. The files of the file providers stay in [`.github/full-build-paths.txt`](../../.github/full-build-paths.txt), one by one. No API is new on Android; `ClassPathProvider` cuts the package from the class name rather than calling `Class.getPackageName()`.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. Left to the owner: whether a root under the package of a class (`ClassPathProvider(Class<?>, String)`) is worth a constructor.
