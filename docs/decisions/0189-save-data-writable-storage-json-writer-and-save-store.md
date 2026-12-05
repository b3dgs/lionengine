# ADR-0189 — Save data: a writable file storage behind the provider contract, a JSON writer in `core` and a save store

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: project owner (answers of 2026-12-05 to `OQ-207`, `1ok 2ok 3ok 4ok 5ok 6ok 7ok 8ok`: the recommended option A of each point); proposal written by the agent at the owner's request of 2026-12-05, rank 1 of the gap analysis
- Related requirements: `REQ-SAVE-001` to `REQ-SAVE-007` (VALIDATED on 2026-12-05); completes `REQ-RES-002` and `REQ-RES-006` without changing them; keeps `REQ-DISPLAY-009`
- Open questions resolved: `OQ-207` (points 1 to 8)
- Supersedes / superseded by: none; completes [ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md) decision 3 (the "application storage" it names as writable) and applies [ADR-0007](0007-resource-convention-keys-release-and-errors.md), [ADR-0146](0146-composition-feature-page-lifecycle-listener-android-background-order-and-batches.md) and [ADR-0147](0147-lifecycle-listener-android-background-wait-and-background-audio-pause.md), all unchanged

## Context

The gap analysis of the review of 2026-12-01 ([`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4) ranks save data first: every released game keeps settings, save slots and bindings between runs, and the engine cannot. What exists:

- The provider contract already has writing: `ResourceProvider.isWritable()` and `openWrite(key)`, `Resources.openWrite` on the first writable provider, writing on the runtime thread only (ADR-0032 decision 3, which names "temporary or memory storage, application storage" as the writable kinds). The only writable provider is `MemoryProvider`, which forgets at exit; `FileProvider` and `AssetProvider` refuse writing. The contract has no listing and no deletion, which save slots need.
- `core` reads JSON with a strict reader (`JsonReader`, ADR-0032 decision 2) whose values have package-private constructors; it has no writer.
- `resources` has no dependency since ADR-0163 (decision 2), and stays media-agnostic (ADR-0005).
- The five showcase games keep their options, keys, display and CRT choices in memory (`Settings` of each game, `KeySlots`, `DisplayOptions`, `CrtOptions`) and lose them at every start.
- The lifecycle listener (ADR-0146) tells the game on the runtime thread that the application goes to the background; on Android the platform waits at most 200 ms for that delivery before it parks the loop (ADR-0147), the moment a game must save before the process may be killed.
- ADR-0025 decision 3 and `REQ-DISPLAY-009` leave the persistence of display settings to the game: the engine defines no settings file and no storage location for them.
- The Android minimum is API 26 (ADR-0162): `java.nio.file` is native; `Files.write`, `readAllBytes` and `delete` are probed, `Files.move` with `ATOMIC_MOVE` is not.

Constraints: no platform type in `core`, `resources` or shared code (`AGENTS.md` section 2); no public API without a game need; nothing in the per-frame path allocates (ADR-0019).

## Decision

Accepted on 2026-12-05: the owner took option A of each point of `OQ-207`, so every numbered point below stands as written. The rules and values are restated in [`../features/save-data.md`](../features/save-data.md), "Expected behavior".

1. **Placement (`OQ-207` point 1).** No new module. The storage is a writable provider of the existing contract: `FileStorageProvider` in `resources-file` (java.io and java.nio.file, the same code on the desktop and on Android), with a factory of `resources-android` for its Android root; the small save API, `SaveStore`, is in `resources` and deals in bytes; the JSON writer is in `core`. A game uses the provider through its `Resources` like any other, and saves through the store.
2. **JSON writer (`OQ-207` point 2).** `JsonWriter` in `core`, a streaming writer driven value by value (no tree, so `JsonValue` keeps its constructors private to the package), writing standard JSON that the strict reader reads back to equal values and kinds. It refuses what the reader would refuse (`NaN`, infinities, lone surrogates, duplicate names, the reader's default limits of depth, string and document size) and the misuses of its structure. One layout: two-space indentation, one member per line, UTF-8 without a byte-order mark. A reset writer reuses its buffer; one thread at a time.
3. **Save file convention (`OQ-207` point 2).** A save file written with the engine helpers is a JSON object starting with `"format"` (the game's own text) and `"version"` (an `int` from 1), with the field rules of ADR-0032 decision 2 and enums written by name. The game reads it with `JsonReader` and refuses a newer version; the engine converts no version.
4. **Writable provider contract (`OQ-207` points 3 and 5).** `ResourceProvider` gains `list(folder)` (the keys stored directly in a folder, sorted, `""` for the root, empty for an absent folder, thread-safe) and `delete(key)` (`true` when it existed; runtime thread), as default methods refusing with `IllegalStateException`, so that the read-only providers do not change. `openWrite` is made precise: the content replaces the previous one whole at the first close, a reader never sees a mix, a stream never closed changes nothing, a second close has no effect. `MemoryProvider` implements both calls; `Resources` gains them on its first writable provider. A contract suite `WritableProviderContract` joins the `resources` test JAR (ADR-0045).
5. **File storage provider and its locations (`OQ-207` points 3 and 4).** `FileStorageProvider` writes to `<name>.part` beside the target, syncs it, then moves it onto the target with `Files.move(..., ATOMIC_MOVE)`; a failure leaves the target unchanged and throws `ResourceException` `INACCESSIBLE`; `.part` keys are refused and leftovers ignored. The folder is not synchronized (no portable Java call). A factory gives the per-user data folder of a game id (`[a-z][a-z0-9_-]*`, at most 64 characters): `APPDATA` (else `<user.home>/AppData/Roaming`) on Windows, `<user.home>/Library/Application Support` on macOS, `XDG_DATA_HOME` when absolute (else `<user.home>/.local/share`) elsewhere, then `/<game id>`; a game may give its own folder instead. On Android the root is `Context.getFilesDir()`, given by a factory of `resources-android`, which then depends on `resources-file`.
6. **Save store and threads (`OQ-207` points 3, 5 and 6).** `SaveStore` works over one writable provider, which it alone reads and writes. `write(key, bytes)` first copies the current content to `<key>.bak`, then writes the key, each a whole write; `read(key, decoder)` falls back to the backup when the key is missing, unreadable, over the read limit (1 MiB by default, 1 byte to 16 MiB) or refused by the game's decoder, and tells the game it did; with no copy it throws `MISSING`, with copies that all fail the failure of the key (`INACCESSIBLE`, or the decoder's own exception, such as the `DefinitionException` of a corrupt JSON file: decoding errors belong to the consumer, ADR-0007 decision 5). `list` hides the backups and shows a slot whose key is lost but whose backup is there; `delete` removes both. Everything runs synchronously on the runtime thread (ADR-0032 decision 3); a game saves at its checkpoints and on the background event, within the 200 ms of ADR-0147 on Android.
7. **Display settings (`OQ-207` point 7).** ADR-0025 decision 3 and `REQ-DISPLAY-009` are unchanged: the engine stores the game's bytes and defines no display settings file; the per-user folder is a place for the game's files, chosen by its game id.
8. **The showcase keeps its settings.** The five games read and write `<package>/settings.json` (format `showcase.<package>.settings`, version 1) through one `SaveStore` over the per-user folder of `lionengine-showcase` on the desktop and the files folder on Android: read at the start, written when an options page is left after a change and on the background event; a missing, unreadable or newer file, or a value no longer offered, gives the defaults and a warning.
9. **Inventory content (`OQ-207` point 8).** Stays out of scope: [ADR-0170](0170-inventory-model-in-a-headless-module.md) decision 15 waited for a JSON writer and a save-file decision; with this ADR both exist, so a game saves its inventories itself from the readable model, and an engine format waits for a game need and a new question.
10. **Not in this decision.** Cloud save, encryption, migration beyond the `version` field, a `lionengine.bindings` writer, writing on a worker, quotas and disk-space checks.
11. **Delivery.** The four batches of [`../features/save-data.md`](../features/save-data.md): the JSON writer; the writable contract, the store and the desktop storage with the contract suite; the Android storage with its probes and device test; the showcase games with a compiled example. Signatures and Javadoc are proposed by each batch and reviewed in its pull request.

## Options considered

### Placement (`OQ-207` point 1)

- **A — a writable storage provider per platform behind the provider contract, plus a small save API (recommended, taken).** ADR-0032 already names application storage as a writable provider, `Resources` and `openWrite` exist, and `java.io` works on both platforms, so one class serves both and only the Android root needs Android code. Costs: two default methods on a public interface, a new edge `resources-android` → `resources-file`.
- **B — a new module `save` with its own `SaveStore` contract and one implementation per platform.** An isolated contract shaped for saves (slots, atomicity) that leaves `ResourceProvider` as it is; but a second I/O abstraction beside the providers, two or three modules to declare and keep under the Android job, and file code duplicated from `resources-file`. Flow B of [`../change-process.md`](../change-process.md).
- **C — game responsibility, documentation only.** Nothing to maintain in the engine; but every game rewrites the atomic write and the per-user folder, and a shared game module cannot reach `Context.getFilesDir()` without an Android type, so each game needs code per platform; the showcase keeps losing its settings or carries that code itself.

### Content format (`OQ-207` point 2)

- **A — a JSON writer in `core`, the counterpart of `JsonReader`, with a `format` and `version` convention, the game choosing its fields (recommended, taken).** One text format for data and saves, readable and editable by a player, read back by the strict reader with its error positions.
- **B — raw bytes only.** The engine stores what the game encodes (a `DataOutputStream`, a format of its own); smallest engine change, but every game writes its own encoder and nothing ties a save to the definition-file rules.
- **C — a key-value preferences store beside it (typed get and put by name, one file per store).** Convenient for settings; a second API with its own typing and file format, while A already writes a flat settings object in a few lines.

### Durability (`OQ-207` point 3)

- **A — a temporary file then an atomic replace, the previous copy kept as a backup, a corrupt file reported with the ADR-0007 rules (recommended, taken).** A stop at any point (an Android process killed in the background, a crash, a power loss after the sync) leaves a complete earlier save; a corrupted key still loads from its backup.
- **B — plain overwrite.** Simplest; a stop during the write leaves a truncated file and the save is lost.

### Desktop location (`OQ-207` point 4)

- **A — the per-user data folder of each system plus a game id, a game's own folder still accepted; Android `Context.getFilesDir()` (recommended, taken).** The place players and backup tools expect, nothing written beside the game's installation (often read-only).
- **B — a folder given by the game only; Android `Context.getFilesDir()`.** No system rules in the engine; every game writes them again.

### Slots (`OQ-207` point 5)

- **A — `list` and `delete` added to the writable contract (recommended, taken).** A load menu lists the slots of a folder and a slot is deleted; read-only providers refuse both through default methods.
- **B — slots as fixed keys chosen by the game.** No contract change; a game probes each key with `has`, cannot remove a slot (it writes an empty one) and cannot offer named or unbounded slots.

### Threading (`OQ-207` point 6)

- **A — runtime thread only, synchronously (ADR-0032 decision 3) (recommended, taken).** No new threading rule; settings and slots of a few kilobytes are written in milliseconds, which the device test of batch 3 measures against the 200 ms of ADR-0147.
- **B — the write handed to a worker with a completion handle (as `AsyncLoading`).** Large saves without a frame drop; but a new ADR replacing part of ADR-0032 decision 3, a copy of the bytes per save, and on Android a worker still writing after the loop is parked, when the process may be killed.

### Consistency with `REQ-DISPLAY-009` (`OQ-207` point 7)

- **A — the engine stores bytes and still defines no display settings file; no ADR change (recommended, taken).** The game decides what to keep; the showcase shows how.
- **B — the engine offers a display settings helper (screen mode, size, filter in an engine file).** Less code per game; a new ADR replacing that part of ADR-0025 decision 3 and a changed `REQ-DISPLAY-009`.

### Inventory content (`OQ-207` point 8)

- **A — stays out of scope, now possible later (recommended, taken).** No game asks for an engine format yet; the model is readable and a game writes it with `JsonWriter`.
- **B — planned as a later batch.** A content file of an inventory read and written by `inventory` (a fifth batch of [`../features/inventory.md`](../features/inventory.md)), after batch 2 of this feature.

## Consequences

- Positive consequences: a game keeps settings, slots and bindings on the desktop and on Android with one API; a stop during a save never loses the previous one; the showcase keeps its settings; JSON is written and read by the same rules.
- Costs / constraints: two default methods on `ResourceProvider`; a new public class in each of `core`, `resources` and `resources-file`; the reserved suffixes `.part` (provider) and `.bak` (store); after a power loss right after a save, the previous content may come back (no folder sync).
- Impact on modules and APIs: `core` (`JsonWriter`), `resources` (`ResourceProvider.list` and `delete`, `Resources.list` and `delete`, `SaveStore`), `resources-memory` (`MemoryProvider`), `resources-file` (`FileStorageProvider`), `resources-android` (its factory, a dependency on `resources-file`), `showcase` and `android/showcase`, `examples`.
- Impact on tests and documentation (including Android/DEX compatibility): `WritableProviderContract` in the `resources` test JAR, unit tests of the writer, the provider and the store, an allocation test of the writer, probes of `Files.move` with `ATOMIC_MOVE` and `FileDescriptor.sync()` and a device test on the API 26 emulator; `requirements.md` and `traceability.md` (`REQ-SAVE-001` to `REQ-SAVE-007`), `features/README.md`, `roadmap.md`, `open-questions.md` now; `contracts.md`, `interfaces.md`, `modules.md`, `android-compatibility.md`, `api-index.md`, `engine-features.md` and the game development guide with the batches.

## Validation

ACCEPTED on 2026-12-05 with the owner's answers to `OQ-207` (`1ok 2ok 3ok 4ok 5ok 6ok 7ok 8ok`, option A of each point): no decision changed. `REQ-SAVE-001` to `REQ-SAVE-007` and [`../features/save-data.md`](../features/save-data.md) are VALIDATED; its batch 1 may start. Each batch proves its part of the decision with the tests and the example the feature page names.
